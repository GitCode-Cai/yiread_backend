package com.yiread.biz.notification.web;

import com.yiread.base.web.RequestInfo;
import com.yiread.infra.notify.SseEmitterRegistry;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/notification")
@Tag(name = "notification", description = "实时通知接口")
public class NotificationController {

    private final SseEmitterRegistry sseEmitterRegistry;

    public NotificationController(SseEmitterRegistry sseEmitterRegistry) {
        this.sseEmitterRegistry = sseEmitterRegistry;
    }

    @PostMapping(value = "/subscribe", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "订阅实时通知", description = "建立 SSE 长连接，接收好友申请等服务端推送事件")
    public SseEmitter subscribe() {
        String userId = RequestInfo.getUserIdOrThrow();
        return this.sseEmitterRegistry.register(userId);
    }
}
