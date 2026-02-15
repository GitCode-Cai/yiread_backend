package com.yiread.biz.conversation.biz;

import com.yiread.biz.conversation.dao.ConversationDAO;
import com.yiread.biz.conversation.domain.ConversationDO;
import com.yiread.biz.conversation.domain.PromptType;
import com.yiread.infra.ai.AiOutput;
import com.yiread.infra.ai.AiProxy;
import com.yiread.infra.ai.LlmType;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class LongMemoryCompactionWorker {
    // 触发会话记忆压缩轮次阈值
    private static final int LONG_MEMORY_TRIGGER_ROUNDS = 20;
    // 每次尝试压缩的轮次数
    private static final int LONG_MEMORY_COMPRESS_ROUNDS = 10;
    // 会话记忆压缩最大输入字符数
    private static final int LONG_MEMORY_COMPRESS_MAX_INPUT_CHARS = 12_000;

    private final ConversationDAO conversationDAO;
    private final JdbcChatMemoryRepository chatMemoryRepository;
    private final AiProxy aiProxy;
    private final ConcurrentHashMap<Long, CompletableFuture<Void>> inFlightCompactions = new ConcurrentHashMap<>();

    public LongMemoryCompactionWorker(ConversationDAO conversationDAO,
                                      JdbcChatMemoryRepository chatMemoryRepository,
                                      AiProxy aiProxy) {
        this.conversationDAO = conversationDAO;
        this.chatMemoryRepository = chatMemoryRepository;
        this.aiProxy = aiProxy;
    }

    public String getChatHistorySummary(long cId) {
        ConversationDO conversation = this.conversationDAO.findById(cId).orElse(null);
        if (conversation == null) {
            return null;
        }
        return StringUtils.trimToNull(conversation.getChatHistorySummary());
    }

    public void shouldTriggerLongMemoryCompaction(long cId) {
        String conversationId = String.valueOf(cId);
        try {
            List<Message> memoryMessages = this.chatMemoryRepository.findByConversationId(conversationId);
            if (memoryMessages.isEmpty()) {
                return;
            }
            if (this.countCompleteRounds(memoryMessages) < LONG_MEMORY_TRIGGER_ROUNDS) {
                return;
            }
            this.inFlightCompactions.compute(cId, (id, existing) -> {
                if (existing != null && !existing.isDone()) {
                    return existing;
                }
                CompletableFuture<Void> task = CompletableFuture.runAsync(() -> this.compact(cId));
                task.whenComplete((ignored, ex) -> this.inFlightCompactions.remove(id, task));
                return task;
            });
        } catch (Exception ex) {
            log.error("Check long-term memory compaction trigger failed for conversation {}", cId, ex);
        }
    }

    private void compact(long cId) {
        String conversationId = String.valueOf(cId);
        try {
            ConversationDO conversation = this.conversationDAO.findById(cId).orElse(null);
            if (conversation == null) {
                return;
            }
            String previousSummary = StringUtils.trimToNull(conversation.getChatHistorySummary());
            List<Message> memorySnapshot = this.chatMemoryRepository.findByConversationId(conversationId);
            if (memorySnapshot.isEmpty()) {
                return;
            }

            List<ConversationRound> rounds = this.collectConversationRounds(memorySnapshot);
            if (rounds.size() < LONG_MEMORY_TRIGGER_ROUNDS) {
                return;
            }

            List<ConversationRound> oldestRounds = rounds.subList(0, LONG_MEMORY_COMPRESS_ROUNDS);
            SummaryBuildResult buildResult = this.buildSummaryInput(previousSummary, oldestRounds);
            if (buildResult.includedRounds().isEmpty()) {
                return;
            }

            String systemPrompt = PromptUtils.getPrompt(PromptType.CHAT_HISTORY_SUMMARY);
            AiOutput output = this.aiProxy.callAiAndWait(LlmType.GEMINI_25_PRO,
                    List.of(new SystemMessage(systemPrompt), new UserMessage(buildResult.summaryInput())));
            String newSummary = output == null ? null : StringUtils.trimToNull(output.text());
            if (newSummary == null) {
                return;
            }

            List<Message> latestMemoryMessages = this.chatMemoryRepository.findByConversationId(conversationId);
            if (latestMemoryMessages.size() < memorySnapshot.size()) {
                log.warn("Skip long-memory apply due to memory shrink race, cid={}", cId);
                return;
            }
            if (!this.isSamePrefix(memorySnapshot, latestMemoryMessages)) {
                log.warn("Skip long-memory apply due to memory changed race, cid={}", cId);
                return;
            }

            Set<Integer> removedMessageIndexes = new HashSet<>();
            for (ConversationRound round : buildResult.includedRounds()) {
                removedMessageIndexes.add(round.userIndex());
                removedMessageIndexes.add(round.assistantIndex());
            }

            List<Message> retainedMessages = new ArrayList<>(latestMemoryMessages.size() - removedMessageIndexes.size());
            for (int i = 0; i < latestMemoryMessages.size(); i++) {
                if (!removedMessageIndexes.contains(i)) {
                    retainedMessages.add(latestMemoryMessages.get(i));
                }
            }

            conversation.setChatHistorySummary(newSummary);
            this.conversationDAO.save(conversation);
            this.chatMemoryRepository.deleteByConversationId(conversationId);
            if (!retainedMessages.isEmpty()) {
                this.chatMemoryRepository.saveAll(conversationId, retainedMessages);
            }
        } catch (Exception ex) {
            log.error("Async compact long-term memory failed for conversation {}", cId, ex);
        }
    }

    private boolean isSamePrefix(List<Message> snapshot, List<Message> latest) {
        for (int i = 0; i < snapshot.size(); i++) {
            Message a = snapshot.get(i);
            Message b = latest.get(i);
            if (a == null && b == null) {
                continue;
            }
            if (a == null || b == null) {
                return false;
            }
            if (a.getMessageType() != b.getMessageType()) {
                return false;
            }
            if (!StringUtils.equals(a.getText(), b.getText())) {
                return false;
            }
        }
        return true;
    }

    /**
     * 统计消息列表中完整的对话轮次数
     */
    private int countCompleteRounds(List<Message> messages) {
        if (messages == null || messages.isEmpty()) {
            return 0;
        }
        int rounds = 0;
        boolean hasPendingUser = false;
        for (Message message : messages) {
            if (message == null) {
                continue;
            } else {
                message.getMessageType();
            }
            String role = message.getMessageType().name();
            if ("USER".equals(role)) {
                hasPendingUser = true;
                continue;
            }
            if (!"ASSISTANT".equals(role) || !hasPendingUser) {
                continue;
            }
            rounds++;
            hasPendingUser = false;
        }
        return rounds;
    }

    /**
     * 该方法会遍历消息列表，将用户消息和助手消息配对，形成对话轮次(一个轮次中的多条USER会被覆盖)
     */
    private List<ConversationRound> collectConversationRounds(List<Message> messages) {
        if (messages == null || messages.isEmpty()) {
            return List.of();
        }
        List<ConversationRound> rounds = new ArrayList<>();
        int pendingUserIndex = -1;
        String pendingUserText = null;
        for (int i = 0; i < messages.size(); i++) {
            Message message = messages.get(i);
            if (message == null) {
                continue;
            } else {
                message.getMessageType();
            }
            String role = message.getMessageType().name();
            if ("USER".equals(role)) {
                // 记录用户消息的索引和内容
                pendingUserIndex = i;
                pendingUserText = StringUtils.defaultString(message.getText()).trim();
                continue;
            }
            // 如果不是助手消息或前面没有用户消息，则跳过
            if (!"ASSISTANT".equals(role) || pendingUserIndex < 0) {
                continue;
            }
            // 创建新的对话轮次并添加到列表中
            rounds.add(new ConversationRound(
                    pendingUserIndex,
                    i,
                    pendingUserText,
                    StringUtils.defaultString(message.getText()).trim()));
            // 重置用户消息索引和内容
            pendingUserIndex = -1;
            pendingUserText = null;
        }
        return rounds;
    }

    private SummaryBuildResult buildSummaryInput(String previousSummary, List<ConversationRound> oldestRounds) {
        StringBuilder sb = new StringBuilder();
        sb.append("【已有对话记忆摘要】").append(System.lineSeparator())
                .append(StringUtils.defaultIfBlank(previousSummary, "（无）"))
                .append(System.lineSeparator())
                .append(System.lineSeparator())
                .append("【待压缩历史对话】")
                .append(System.lineSeparator());

        List<ConversationRound> includedRounds = new ArrayList<>();
        int roundNo = 1;
        for (ConversationRound round : oldestRounds) {
            String block = "【第" + roundNo + "轮】" + System.lineSeparator()
                    + "用户：" + round.userText() + System.lineSeparator()
                    + "助手：" + round.assistantText() + System.lineSeparator()
                    + System.lineSeparator();
            if (sb.length() + block.length() > LONG_MEMORY_COMPRESS_MAX_INPUT_CHARS) {
                break;
            }
            sb.append(block);
            includedRounds.add(round);
            roundNo++;
        }
        return new SummaryBuildResult(sb.toString(), includedRounds);
    }

    private record ConversationRound(
            int userIndex,
            int assistantIndex,
            String userText,
            String assistantText
    ) {
    }

    private record SummaryBuildResult(
            String summaryInput,
            List<ConversationRound> includedRounds
    ) {
    }
}
