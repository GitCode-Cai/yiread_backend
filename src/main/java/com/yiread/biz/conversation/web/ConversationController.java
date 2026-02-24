package com.yiread.biz.conversation.web;

import com.yiread.base.result.IdObfuscateUtils;
import com.yiread.base.result.Result;
import com.yiread.base.web.RequestInfo;
import com.yiread.biz.conversation.biz.ChatManager;
import com.yiread.biz.conversation.biz.ConversationManager;
import com.yiread.biz.conversation.biz.MessageManager;
import com.yiread.biz.conversation.domain.*;
import com.yiread.biz.document.biz.DocumentManager;
import com.yiread.biz.document.domain.GlobalDocumentDO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.publisher.Flux;

import java.time.format.DateTimeFormatter;
import java.util.List;

@Slf4j
@RestController
@RequestMapping(value = "/conversation", consumes = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "conversation", description = "对话与聊天相关接口")
public class ConversationController {
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final ConversationManager conversationManager;
    private final ChatManager chatManager;
    private final MessageManager messageManager;
    private final DocumentManager documentManager;

    public ConversationController(ConversationManager conversationManager, ChatManager chatManager, MessageManager messageManager, DocumentManager documentManager) {
        this.conversationManager = conversationManager;
        this.chatManager = chatManager;
        this.messageManager = messageManager;
        this.documentManager = documentManager;
    }

    @PostMapping("/load")
    @Operation(summary = "加载对话列表", description = "获取文档下的活跃对话列表与文档信息")
    public Result<LoadResp> load(@Valid @RequestBody LoadReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long userDocId = IdObfuscateUtils.parseUserDocId(req.getDocId());
        GlobalDocumentDO gDoc = this.documentManager.getGlobalDocumentOrThrow(userId, userDocId);

        List<ConversationBO> conversations = this.conversationManager.listConversationsAndCleanup(userId, userDocId, ConversationStatus.ACTIVE, "active");

        return Result.success(new LoadResp(
                gDoc.getHash(),
                gDoc.getDocUrl(),
                conversations.stream()
                        .map(this::toConversationDTO)
                        .toList()));
    }

    @PostMapping("/history")
    @Operation(summary = "加载历史对话", description = "获取文档下已归档的对话列表与文档信息")
    public Result<LoadResp> history(@Valid @RequestBody LoadReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long userDocId = IdObfuscateUtils.parseUserDocId(req.getDocId());
        GlobalDocumentDO gDoc = this.documentManager.getGlobalDocumentOrThrow(userId, userDocId);

        List<ConversationBO> conversations = this.conversationManager.listConversationsAndCleanup(userId, userDocId, ConversationStatus.ARCHIVED, "archived");
        return Result.success(new LoadResp(
                gDoc.getHash(),
                gDoc.getDocUrl(),
                conversations.stream()
                        .map(this::toConversationDTO)
                        .toList()));
    }

    private ConversationDTO toConversationDTO(ConversationBO c) {
        return new ConversationDTO(
                IdObfuscateUtils.obfuscateCid(c.getId()),
                c.getTitle(),
                c.getMessages().stream()
                        .map(this::toMessageDTO)
                        .toList());
    }

    private MessageDTO toMessageDTO(MessageBO m) {
        return new MessageDTO(
                IdObfuscateUtils.obfuscateMessageId(m.getId()),
                m.getRole(),
                m.getText(),
                m.getQuoteList(),
                m.getAttachment().getImageUrls(),
                m.getAttachment().getVideoId() == null ? null : new MessageVideoDTO(
                        IdObfuscateUtils.obfuscateVideoId(m.getAttachment().getVideoId()),
                        m.getAttachment().getVideoStatus().name(),
                        m.getAttachment().getVideoProgress(),
                        m.getAttachment().getVideoUrl()),
                m.getCitations().stream()
                        .map(this::toRagRefDTO)
                        .toList(),
                m.getPinStatus() == MessagePinStatus.PINNED,
                m.getTimePinned() == null ? null : FORMATTER.format(m.getTimePinned()));
    }

    private RagRefDTO toRagRefDTO(MessageCitationRefDO c) {
        return new RagRefDTO(
                c.getPage(),
                c.getText());
    }

    @PostMapping("/start")
    @Operation(summary = "创建对话", description = "为指定文档创建一个新的对话")
    public Result<StartResp> start(@Valid @RequestBody StartReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long userDocId = IdObfuscateUtils.parseUserDocId(req.getId());
        long cId = this.conversationManager.createConversation(userId, userDocId);
        return Result.success(new StartResp(IdObfuscateUtils.obfuscateCid(cId)));
    }

    @PostMapping("/delete")
    @Operation(summary = "删除对话", description = "删除指定对话")
    public Result<Void> delete(@Valid @RequestBody CidReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long cId = IdObfuscateUtils.parseCid(req.getCid());
        this.conversationManager.deleteConversation(userId, cId);
        return Result.success();
    }

    @PostMapping("/archive")
    @Operation(summary = "归档对话", description = "将指定对话归档")
    public Result<Void> archive(@Valid @RequestBody CidReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long cId = IdObfuscateUtils.parseCid(req.getCid());
        this.conversationManager.archiveConversation(userId, cId);
        return Result.success();
    }

    @PostMapping("/restore")
    @Operation(summary = "恢复对话", description = "将已归档对话恢复为活跃状态")
    public Result<Void> restore(@Valid @RequestBody CidReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long cId = IdObfuscateUtils.parseCid(req.getCid());
        this.conversationManager.restoreConversation(userId, cId);
        return Result.success();
    }

    @PostMapping("/title/update")
    @Operation(summary = "更新对话标题", description = "更新指定对话的标题")
    public Result<Void> updateTitle(@Valid @RequestBody TitleUpdateReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long cId = IdObfuscateUtils.parseCid(req.getCid());
        this.conversationManager.updateTitle(userId, cId, req.getTitle());
        return Result.success();
    }

    @PostMapping(value = "/translate", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "翻译文本（SSE）", description = "以 SSE 流式返回翻译结果")
    @ApiResponse(
            responseCode = "200",
            description = "SSE 流式返回，event.data 为 Result<ChatResp>",
            content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE, schema = @Schema(implementation = ChatSseResult.class)))
    public SseEmitter translate(@Valid @RequestBody TranslateReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long cId = IdObfuscateUtils.parseCid(req.getCid());
        Flux<ChatResp> respFlux = this.chatManager.translate(userId, cId, req.getText(), req.getImages());
        return this.buildSseResponse(respFlux);
    }

    @PostMapping(value = "/explain", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "解释文本（SSE）", description = "以 SSE 流式返回解释结果")
    @ApiResponse(
            responseCode = "200",
            description = "SSE 流式返回，event.data 为 Result<ChatResp>",
            content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE, schema = @Schema(implementation = ChatSseResult.class)))
    public SseEmitter explain(@Valid @RequestBody ExplainReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long cId = IdObfuscateUtils.parseCid(req.getCid());
        ChatMode chatMode = ChatMode.fromNullable(req.getChatMode());
        ExplainMode mode = switch (req.getMode()) {
            case 0 -> ExplainMode.STANDARD;
            case 1 -> ExplainMode.BEGINNER;
            case 2 -> ExplainMode.EXPERT;
            default -> throw new IllegalArgumentException("Invalid mode");
        };

        Flux<ChatResp> respFlux = this.chatManager.explain(userId, cId, req.getText(), req.getImages(), mode, chatMode);
        return this.buildSseResponse(respFlux);
    }

    @PostMapping(value = "/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "对话问答（SSE）", description = "以 SSE 流式返回对话结果")
    @ApiResponse(
            responseCode = "200",
            description = "SSE 流式返回，event.data 为 Result<ChatResp>",
            content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE, schema = @Schema(implementation = ChatSseResult.class))
    )
    public SseEmitter chat(@Valid @RequestBody ChatReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long cId = IdObfuscateUtils.parseCid(req.getCid());
        ChatMode chatMode = ChatMode.fromNullable(req.getChatMode());

        Flux<ChatResp> respFlux = this.chatManager.chat(userId, cId, req.getQuestion(), req.getQuoteTexts(), req.getImages(), chatMode);
        return this.buildSseResponse(respFlux);
    }

    private SseEmitter buildSseResponse(Flux<ChatResp> responseFlux) {
        SseEmitter emitter = new SseEmitter();

        responseFlux.subscribe(
                data -> {
                    try {
                        emitter.send(SseEmitter.event()
                                .name("message")
                                .data(Result.success(data)));
                    } catch (Exception ex) {
                        emitter.completeWithError(ex);
                    }
                },
                emitter::completeWithError,
                emitter::complete);

        return emitter;
    }

    @PostMapping("/video")
    @Operation(summary = "生成视频", description = "生成视频")
    public Result<VideoResp> video(@Valid @RequestBody VideoReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long cId = IdObfuscateUtils.parseCid(req.getCid());

        VideoResp resp = this.chatManager.video(userId, cId, req.getQuestion(), req.getQuoteTexts());
        return Result.success(resp);
    }

    /**
     * 获取某对话下的所有置顶消息
     */
    @PostMapping("/pin/list")
    @Operation(summary = "获取置顶消息", description = "获取对话下所有置顶消息")
    public Result<PinListResp> listPinnedMessages(@Valid @RequestBody CidReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long conversationId = IdObfuscateUtils.parseCid(req.getCid());

        List<MessageBO> pinnedMessages = this.messageManager.listPinnedMessages(userId, conversationId);

        return Result.success(new PinListResp(pinnedMessages.stream()
                .map(this::toMessageDTO)
                .toList()));
    }

    /**
     * 置顶消息
     */
    @PostMapping("/pin/add")
    @Operation(summary = "置顶消息", description = "将指定消息置顶")
    public Result<Void> pinMessage(@Valid @RequestBody PinReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long messageId = IdObfuscateUtils.parseMessageId(req.getMessageId());

        this.messageManager.pinMessage(userId, messageId);

        return Result.success();
    }

    /**
     * 取消置顶
     */
    @PostMapping("/pin/remove")
    @Operation(summary = "取消置顶", description = "取消指定消息的置顶状态")
    public Result<Void> unpinMessage(@Valid @RequestBody PinReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long messageId = IdObfuscateUtils.parseMessageId(req.getMessageId());

        this.messageManager.unpinMessage(userId, messageId);

        return Result.success();
    }
}
