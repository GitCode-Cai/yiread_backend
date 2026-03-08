package com.yiread.biz.notification.web;

import com.yiread.base.result.Result;
import com.yiread.base.web.RequestInfo;
import com.yiread.biz.notification.biz.NotificationManager;
import com.yiread.infra.notify.SseEmitterRegistry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

@RestController
@RequestMapping("/notification")
@Tag(name = "notification", description = "实时通知接口")
public class NotificationController {

    private final SseEmitterRegistry sseEmitterRegistry;
    private final NotificationManager notificationManager;

    public NotificationController(SseEmitterRegistry sseEmitterRegistry, NotificationManager notificationManager) {
        this.sseEmitterRegistry = sseEmitterRegistry;
        this.notificationManager = notificationManager;
    }

    @PostMapping(value = "/subscribe", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "订阅实时通知", description = "建立 SSE 长连接，接收好友申请等服务端推送事件")
    public SseEmitter subscribe() {
        String userId = RequestInfo.getUserIdOrThrow();
        return this.sseEmitterRegistry.register(userId);
    }

    @PostMapping(value = "/mark_read", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "单条标记已读")
    public Result<Void> markRead(@Valid @RequestBody MarkReadReq req) {
        this.notificationManager.markAsRead(RequestInfo.getUserIdOrThrow(), req.getNotificationId());
        return Result.success(null);
    }

    @PostMapping("/mark_all_read")
    @Operation(summary = "全部标记已读")
    public Result<Void> markAllRead() {
        this.notificationManager.markAllAsRead(RequestInfo.getUserIdOrThrow());
        return Result.success(null);
    }

    @PostMapping("/unread_count")
    @Operation(summary = "未读通知数量")
    public Result<Map<String, Long>> unreadCount() {
        long count = this.notificationManager.countUnread(RequestInfo.getUserIdOrThrow());
        return Result.success(Map.of("count", count));
    }

    @PostMapping("/inbox")
    @Operation(summary = "通知收件箱", description = "查询统一通知收件箱（好友申请 + 学了么提醒）")
    public Result<NotificationInboxResp> inbox() {
        String userId = RequestInfo.getUserIdOrThrow();
        NotificationManager.InboxResult result = this.notificationManager.getInbox(userId);
        return Result.success(new NotificationInboxResp(
                result.items().stream()
                        .map(item -> new NotificationInboxResp.Item(
                                item.notificationId(),
                                item.type(),
                                item.fromUserId(),
                                item.fromUserNick(),
                                item.fromUserAvatar(),
                                item.isRead(),
                                item.timeCreated(),
                                item.applyId(),
                                item.applyStatus()
                        ))
                        .toList()
        ));
    }
}
