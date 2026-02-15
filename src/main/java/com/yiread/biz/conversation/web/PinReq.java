package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
@Schema(name = "PinReq", description = "置顶/取消置顶请求")
public class PinReq {
    @NotBlank
    @Schema(description = "消息ID（混淆后）")
    private String messageId;
}

