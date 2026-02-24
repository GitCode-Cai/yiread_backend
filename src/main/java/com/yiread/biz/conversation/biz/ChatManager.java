package com.yiread.biz.conversation.biz;

import com.yiread.base.result.IdObfuscateUtils;
import com.yiread.biz.conversation.domain.*;
import com.yiread.biz.conversation.web.ChatResp;
import com.yiread.biz.conversation.web.RagRefDTO;
import com.yiread.biz.conversation.web.VideoResp;
import com.yiread.biz.document.biz.DocumentManager;
import com.yiread.biz.document.domain.Chunk;
import com.yiread.biz.document.domain.GlobalDocumentDO;
import com.yiread.biz.user.biz.UserManager;
import com.yiread.biz.video.biz.VideoManager;
import com.yiread.biz.video.domain.VideoDO;
import com.yiread.infra.ai.AiOutput;
import com.yiread.infra.ai.LlmType;
import com.yiread.infra.ai.OpenRouterStreamingChatModel;
import com.yiread.infra.ai.YiReadChatOptions;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.content.Media;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

@Slf4j
@Component
public class ChatManager {
    private final ConversationManager conversationManager;
    private final LongMemoryCompactionWorker longMemoryCompactionWorker;
    private final MessageManager messageManager;
    private final UserManager userManager;
    private final DocumentManager documentManager;
    private final VideoManager videoManager;
    private final VectorStore vectorStore;
    private final ChatClient chatClient;

    @Value("${rag.search.top-k:5}")
    private int ragSearchTopK;
    @Value("${rag.context.max-chunks:3}")
    private int ragContextMaxChunks;
    @Value("${rag.context.max-chars:1800}")
    private int ragContextMaxChars;
    @Value("${rag.context.max-chars-per-chunk:600}")
    private int ragContextMaxCharsPerChunk;

    public ChatManager(ConversationManager conversationManager,
                       LongMemoryCompactionWorker longMemoryCompactionWorker,
                       MessageManager messageManager,
                       UserManager userManager,
                       DocumentManager documentManager,
                       VideoManager videoManager,
                       VectorStore vectorStore,
                       ChatClient chatClient) {
        this.conversationManager = conversationManager;
        this.longMemoryCompactionWorker = longMemoryCompactionWorker;
        this.messageManager = messageManager;
        this.userManager = userManager;
        this.documentManager = documentManager;
        this.videoManager = videoManager;
        this.vectorStore = vectorStore;
        this.chatClient = chatClient;
    }

    /**
     * 翻译
     */
    public Flux<ChatResp> translate(String userId, long cId, String userQuote, List<String> images) {
        return this.callAi(LlmType.GEMINI_25_FLASH, PromptType.TRANSLATE, userId, cId,
                UserMessage.builder()
                        .text(StringUtils.defaultIfEmpty(userQuote, "请翻译图中文字"))
                        .media(this.buildMediaList(images))
                        .build());
    }

    /**
     * 解释
     */
    public Flux<ChatResp> explain(String userId, long cId, String userQuote, List<String> images, ExplainMode mode, ChatMode chatMode) {
        PromptType promptType = switch (mode) {
            case STANDARD -> PromptType.EXPLAIN_STANDARD;
            case BEGINNER -> PromptType.EXPLAIN_BEGINNER;
            case EXPERT -> PromptType.EXPLAIN_EXPERT;
        };
        LlmType llmType = chatMode.toLlmType();
        return this.callAiWithRAG(llmType, promptType, userId, cId,
                UserMessage.builder()
                        .text(StringUtils.defaultIfEmpty(userQuote, "请解释这张图"))
                        .media(this.buildMediaList(images))
                        .build(),
                Collections.emptyList());
    }

    /**
     * 引用或直接对话
     */
    public Flux<ChatResp> chat(String userId, long cId, String userInput, List<String> userQuoteList, List<String> images, ChatMode chatMode) {
        LlmType llmType = chatMode.toLlmType();
        return this.callAiWithRAG(llmType, PromptType.CHAT, userId, cId,
                UserMessage.builder()
                        .text(userInput)
                        .media(this.buildMediaList(images))
                        .build(),
                userQuoteList);
    }

    private Flux<ChatResp> callAi(LlmType llmType, PromptType promptType, String userId, long cId, UserMessage userMessage) {
        ConversationBO conversation = this.conversationManager.getConversationAndMessagesOrThrow(userId, cId);
        String chatHistorySummary = this.longMemoryCompactionWorker.getChatHistorySummary(cId);
        this.longMemoryCompactionWorker.shouldTriggerLongMemoryCompaction(cId);
        List<Message> promptMessages = this.buildBaseMessages(promptType, userId, null, chatHistorySummary);
        promptMessages.add(userMessage);

        Flux<AiOutput> aiRespStream = this.callChatClientStream(llmType, cId, promptMessages);
        return this.attachPostActions(aiRespStream, userId, cId, conversation.getUserDocId(), userMessage, null, Collections.emptyList(), promptType);
    }

    private Flux<ChatResp> callAiWithRAG(LlmType llmType, PromptType promptType, String userId, long cId, UserMessage userMessage, List<String> userQuoteList) {
        ConversationBO conversation = this.conversationManager.getConversationAndMessagesOrThrow(userId, cId);
        Long globalDocId = null;
        String bookSummary = null;
        try {
            GlobalDocumentDO globalDoc = this.documentManager.getGlobalDocumentOrThrow(userId, conversation.getUserDocId());
            globalDocId = globalDoc.getId();
            bookSummary = globalDoc.getSummary();
        } catch (Exception ex) {
            log.warn("Load global document failed for conversation {}", cId, ex);
        }

        String chatHistorySummary = this.longMemoryCompactionWorker.getChatHistorySummary(cId);
        this.longMemoryCompactionWorker.shouldTriggerLongMemoryCompaction(cId);
        List<Message> promptMessages = this.buildBaseMessages(promptType, userId, bookSummary, chatHistorySummary);
        String userInput = userMessage.getText();
        String ragQueryText = this.buildRagQueryText(userInput, userQuoteList);
        String userInputForModel = promptType == PromptType.CHAT
                ? this.buildUserInputForModel(userInput, userQuoteList)
                : userInput;
        List<Chunk> ragContext = Collections.emptyList();
        try {
            if (globalDocId != null && StringUtils.isNotBlank(ragQueryText)) {
                // RAG检索,gDocId过滤
                int topK = Math.max(1, this.ragSearchTopK);
                String filterExpression = "gdoc_id == " + globalDocId;
                List<Document> ragDocs = this.vectorStore.similaritySearch(
                        SearchRequest.builder()
                                .query(ragQueryText)
                                .topK(topK)
                                .filterExpression(filterExpression)
                                .build());

                // 插入页码并做上下文预算裁剪
                ragContext = this.trimChunks(ragDocs.stream()
                        .map(doc -> new Chunk(doc.getText(), this.extractPageNumber(doc.getMetadata())))
                        .toList());
            }
        } catch (Exception ex) {
            log.error("RAG retrieval failed for conversation {}", cId, ex);
        }
        if (!ragContext.isEmpty()) {
            this.appendRagContextToSystemPrompt(promptMessages, ragContext);
        }
        promptMessages.add(UserMessage.builder()
                // 在这里加入【用户输入】和【用户引用】,落库没有【用户输入】和【用户引用】
                .text(userInputForModel)
                .media(userMessage.getMedia())
                .build());

        Flux<AiOutput> aiRespStream = this.callChatClientStream(llmType, conversation.getId(), promptMessages);
        return this.attachPostActions(aiRespStream, userId, conversation.getId(), conversation.getUserDocId(), userMessage, ragContext, userQuoteList, promptType);
    }

    private List<Message> buildBaseMessages(PromptType promptType, String userId, String bookSummary, String chatHistorySummary) {
        // check user token quota
        this.userManager.checkUserTokenQuota(userId);

        // build messages
        List<Message> promptMessages = new ArrayList<>();

        // system prompt
        String systemPrompt = PromptUtils.getPrompt(promptType);
        StringBuilder systemPromptBuilder = new StringBuilder("【系统规则】")
                .append(System.lineSeparator())
                .append(systemPrompt);
        if (StringUtils.isNotBlank(bookSummary)) {
            systemPromptBuilder.append(System.lineSeparator())
                    .append("【全书摘要】")
                    .append(System.lineSeparator())
                    .append(bookSummary);
        }
        if (StringUtils.isNotBlank(chatHistorySummary)) {
            systemPromptBuilder.append(System.lineSeparator())
                    .append("【对话记忆摘要】")
                    .append(System.lineSeparator())
                    .append(chatHistorySummary);
        }
        String systemPromptAndSummary = systemPromptBuilder.toString();
        promptMessages.add(new SystemMessage(systemPromptAndSummary));

        return promptMessages;
    }

    private void appendRagContextToSystemPrompt(List<Message> promptMessages, List<Chunk> ragContext) {
        if (promptMessages == null || promptMessages.isEmpty() || ragContext == null || ragContext.isEmpty()) {
            return;
        }
        Message firstMessage = promptMessages.getFirst();
        if (!(firstMessage instanceof SystemMessage systemMessage)) {
            return;
        }
        List<String> ragChunks = new ArrayList<>(ragContext.size());
        for (int i = 0; i < ragContext.size(); i++) {
            Chunk c = ragContext.get(i);
            ragChunks.add("⟦" + (i + 1) + "⟧ " + c.text());
        }
        String ragChunkText = String.join(System.lineSeparator(), ragChunks);
        String systemPromptWithRag = systemMessage.getText()
                + System.lineSeparator()
                + "【RAG检索内容】"
                + System.lineSeparator()
                + ragChunkText;
        promptMessages.set(0, new SystemMessage(systemPromptWithRag));
    }

    private List<Chunk> trimChunks(List<Chunk> rawChunks) {
        if (rawChunks == null || rawChunks.isEmpty()) {
            return Collections.emptyList();
        }
        int maxChunks = Math.max(1, this.ragContextMaxChunks);
        int maxChars = Math.max(1, this.ragContextMaxChars);
        int maxCharsPerChunk = Math.max(1, this.ragContextMaxCharsPerChunk);

        List<Chunk> trimmed = new ArrayList<>(Math.min(rawChunks.size(), maxChunks));
        int usedChars = 0;
        for (Chunk chunk : rawChunks) {
            if (trimmed.size() >= maxChunks || usedChars >= maxChars) {
                break;
            }
            String text = StringUtils.defaultString(chunk.text()).trim();
            if (text.isEmpty()) {
                continue;
            }
            if (text.length() > maxCharsPerChunk) {
                text = text.substring(0, maxCharsPerChunk);
            }
            int remainChars = maxChars - usedChars;
            if (remainChars <= 0) {
                break;
            }
            if (text.length() > remainChars) {
                text = text.substring(0, remainChars);
            }
            trimmed.add(new Chunk(text, chunk.page()));
            usedChars += text.length();
        }
        return trimmed;
    }

    private Flux<ChatResp> attachPostActions(Flux<AiOutput> aiResponseStream, String userId, long cId, long userDocId, UserMessage userMessage, List<Chunk> ragContext, List<String> userQuoteList, PromptType promptType) {
        StringBuilder reasoningSb = new StringBuilder();
        StringBuilder answerSb = new StringBuilder();
        int[] tokenUsed = {0};

        AtomicLong assistantMessageIdContainer = new AtomicLong();
        AtomicReference<String> assistantMessageTextContainer = new AtomicReference<>();
        AtomicReference<List<ChatResp.ReasoningBlock>> assistantReasoningContainer = new AtomicReference<>();
        AtomicReference<Map<String, RagRefDTO>> ragRefsContainer = new AtomicReference<>();
        AtomicReference<String> titleContainer = new AtomicReference<>();
        return aiResponseStream
                .doOnNext(aiOutput -> {
                    reasoningSb.append(aiOutput.reasoning());
                    answerSb.append(aiOutput.text());
                    tokenUsed[0] += aiOutput.tokenCount();
                })
                .map(aiOutput -> new ChatResp(
                        false,
                        aiOutput.text(),
                        this.buildReasoningBlocks(aiOutput.reasoning()),
                        aiOutput.tokenCount(),

                        null,
                        null,
                        null,
                        null,
                        null))
                .concatWith(Mono.fromCallable(() -> {
                    String assistantMessageText = answerSb.toString();
                    this.messageManager.appendUserMessage(userId, cId, userDocId, userMessage, userQuoteList);
                    ConversationMessageDO assistantMessageDO = this.messageManager.appendAssisantMessage(cId, assistantMessageText, ragContext, null);
                    List<MessageCitationRefDO> ragRefs = assistantMessageDO.getCitations();
                    long assistantMessageId = assistantMessageDO.getId();

                    assistantMessageIdContainer.set(assistantMessageId);
                    assistantReasoningContainer.set(this.buildReasoningBlocks(reasoningSb.toString()));
                    assistantMessageTextContainer.set(assistantMessageText);
                    ragRefsContainer.set(ragRefs.stream()
                            .collect(Collectors.toMap(
                                    c -> "⟦" + c.getTagId() + "⟧",
                                    c -> new RagRefDTO(c.getPage(), c.getText()))));

                    log.info("CHAT_LOG_BEGIN cid={} userId={}", cId, userId);
                    log.info("CHAT_LOG_SYSTEM promptType={}", promptType);
                    log.info("CHAT_LOG_USER cid={} images={}  text=\n{}", cId, userMessage.getMedia().size(), userMessage.getText());
                    //log.info("CHAT_LOG_REASONING cid={} text=\n{}", cId, reasoningSb);
                    log.info("CHAT_LOG_ASSISTANT cid={} amid={} text=\n{}", cId, assistantMessageId, assistantMessageText);
                    //log.info("CHAT_LOG_CITATIONS refs=\n{}", ragRefs);
                    log.info("CHAT_LOG_END cid={}", cId);


                    // 生成标题
                    String title = this.conversationManager.generateTitle(userId, cId, userMessage.getText(), assistantMessageText);
                    titleContainer.set(title);

                    // 扣减 token 额度
                    this.userManager.decreaseUserToken(userId, tokenUsed[0]);
                    // 记录会话累计 token
                    this.conversationManager.increaseConversationTokenUsed(cId, tokenUsed[0]);

                    return new ChatResp(
                            true,
                            "",
                            null,
                            tokenUsed[0],

                            IdObfuscateUtils.obfuscateMessageId(assistantMessageIdContainer.get()),
                            assistantMessageTextContainer.get(),
                            assistantReasoningContainer.get(),
                            titleContainer.get(),
                            ragRefsContainer.get()
                    );
                }).subscribeOn(Schedulers.boundedElastic()));
    }

    private Flux<AiOutput> callChatClientStream(LlmType llmType, long cId, List<Message> messages) {
        Prompt prompt = new Prompt(messages, new YiReadChatOptions(llmType));
        return this.chatClient.prompt(prompt)
                .advisors(advisor -> advisor.param(ChatMemory.CONVERSATION_ID, String.valueOf(cId)))
                .stream()
                .chatResponse()
                .map(this::toAiOutput);
    }

    /**
     * 将ChatResponse对象转换为AiOutput对象
     */
    private AiOutput toAiOutput(ChatResponse response) {
        // 如果响应为空或结果列表为空，返回空的AiOutput对象
        if (response == null || response.getResults().isEmpty()) {
            return new AiOutput("", 0, "");
        }

        // 获取第一个生成结果
        Generation generation = response.getResults().getFirst();
        // 获取助手消息
        AssistantMessage assistantMessage = generation.getOutput();
        // 获取文本内容，如果消息为空则使用空字符串
        String text = assistantMessage.getText();
        // 如果主文本为空且有多个结果，尝试合并所有结果的文本
        if ((text == null || text.isBlank()) && response.getResults().size() > 1) {
            // 获取每个生成结果的输出
            text = response.getResults().stream()
                    .map(Generation::getOutput)     // 过滤掉null值
                    .map(AssistantMessage::getText) // 获取每个消息的文本
                    .filter(Objects::nonNull)     // 再次过滤掉null值
                    .collect(Collectors.joining()); // 合并所有文本
        }

        int tokenUsed = 0;     // 初始化使用的token数量为0
        // 从元数据中获取推理过程
        Object reasoningObj = assistantMessage.getMetadata().get(OpenRouterStreamingChatModel.META_REASONING);
        // 从元数据中获取token使用情况
        Object tokenObj = assistantMessage.getMetadata().get(OpenRouterStreamingChatModel.META_TOKEN_USED);
        // 处理推理过程，如果为null则使用空字符串
        String reasoning = reasoningObj == null ? "" : reasoningObj.toString();
        // 处理token使用情况，支持数字和字符串类型
        if (tokenObj instanceof Number number) {
            tokenUsed = number.intValue();
        } else if (tokenObj instanceof String tokenText) {
            tokenUsed = Integer.parseInt(tokenText);
        }
        // 返回包含文本、token使用量和推理过程的AiOutput对象
        return new AiOutput(text, tokenUsed, reasoning);
    }

    /**
     * 从文档的元数据中提取页码
     */
    private int extractPageNumber(Map<String, Object> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return 1;
        }
        Object value = metadata.get("page_start");
        if (value == null) {
            value = metadata.get("page_end");
        }
        if (value instanceof Number number) {
            return Math.max(1, number.intValue());
        }
        if (value instanceof String text) {
            try {
                return Math.max(1, Integer.parseInt(text));
            } catch (NumberFormatException ignored) {
                return 1;
            }
        }
        return 1;
    }

    /**
     * 将图片路径列表转换为 Media 列表
     */
    private List<Media> buildMediaList(List<String> images) {
        if (images == null || images.isEmpty()) {
            return List.of();
        }

        List<Media> mediaList = new ArrayList<>();
        for (String imageData : images) {
            if (StringUtils.isEmpty(imageData)) {
                continue;
            }
            if (!imageData.startsWith("data:image")) {
                log.error("Unsupported image: {}", imageData);
                continue;
            }
            try {
                MediaType mediaType = this.probeMediaTypeFromBase64(imageData);
                String imageDataStr = imageData.substring(imageData.indexOf(",") + 1);
                byte[] imageBytes = Base64.getDecoder().decode(imageDataStr);
                mediaList.add(new Media(mediaType, new ByteArrayResource(imageBytes)));
            } catch (Exception ex) {
                log.error("Failed to process image: {}", imageData, ex);
            }
        }
        return mediaList;
    }

    private String buildUserInputForModel(String userInput, List<String> userQuoteList) {
        String normalizedUserInput = StringUtils.defaultString(userInput);
        if (userQuoteList == null || userQuoteList.isEmpty()) {
            return "【用户输入】" + System.lineSeparator() + normalizedUserInput;
        }
        List<String> nonEmptyQuotes = userQuoteList.stream()
                .filter(StringUtils::isNotBlank)
                .map(String::trim)
                .toList();
        if (nonEmptyQuotes.isEmpty()) {
            return "【用户输入】" + System.lineSeparator() + normalizedUserInput;
        }
        String quotedText = String.join(System.lineSeparator(), nonEmptyQuotes);
        return "【用户引用】" + System.lineSeparator() + quotedText + System.lineSeparator() + "【用户输入】" + System.lineSeparator() + normalizedUserInput;
    }

    private String buildRagQueryText(String userInput, List<String> userQuoteList) {
        String normalizedUserInput = StringUtils.defaultString(userInput).trim();
        if (userQuoteList == null || userQuoteList.isEmpty()) {
            return normalizedUserInput;
        }
        String normalizedQuoteText = userQuoteList.stream()
                .filter(StringUtils::isNotBlank)
                .map(String::trim)
                .collect(Collectors.joining(System.lineSeparator()));
        if (StringUtils.isBlank(normalizedQuoteText)) {
            return normalizedUserInput;
        }
        if (StringUtils.isBlank(normalizedUserInput)) {
            return normalizedQuoteText;
        }
        return normalizedQuoteText + System.lineSeparator() + normalizedUserInput;
    }

    private MediaType probeMediaTypeFromBase64(String base64String) {
        if (base64String == null || base64String.isEmpty()) {
            throw new IllegalArgumentException("Image path is null or empty");
        }
        if (base64String.startsWith("data:image/png;base64,")) {
            return MediaType.IMAGE_PNG;
        } else if (base64String.startsWith("data:image/jpeg;base64,")) {
            return MediaType.IMAGE_JPEG;
        } else if (base64String.startsWith("data:image/jpg;base64,")) {
            return MediaType.IMAGE_JPEG;
        } else if (base64String.startsWith("data:image/gif;base64,")) {
            return MediaType.IMAGE_GIF;
        } else {
            throw new IllegalArgumentException("Unsupported image format " + base64String);
        }
    }

    /**
     * 生成视频
     */
    public VideoResp video(String userId, long cId, String question, String quoteText) {
        ConversationBO conversation = this.conversationManager.getConversationOrThrow(userId, cId);
        UserMessage userMessage = UserMessage.builder()
                .text(question)
                .build();

        GlobalDocumentDO userDoc = this.documentManager.getGlobalDocumentOrThrow(userId, conversation.getUserDocId());

        String text = StringUtils.defaultString(question) + System.lineSeparator()
                + StringUtils.defaultString(quoteText) + System.lineSeparator()
                + StringUtils.defaultString(userDoc.getSummary());

        // 启动生成
        this.messageManager.appendUserMessage(userId, cId, conversation.getUserDocId(), userMessage, null);
        ConversationMessageDO videoStartMessage = this.messageManager.appendAssisantMessage(cId, "正在生成讲解视频...", null, null);
        VideoDO video = this.videoManager.create(userId, cId, text, videoStartMessage);

        return new VideoResp(
                IdObfuscateUtils.obfuscateVideoId(video.getId()),
                video.getProgress()
        );
    }

    private List<ChatResp.ReasoningBlock> buildReasoningBlocks(String reasoning) {
        if (reasoning == null || reasoning.isBlank()) {
            return Collections.emptyList();
        }
        return List.of(new ChatResp.ReasoningBlock("", reasoning));
    }
}
