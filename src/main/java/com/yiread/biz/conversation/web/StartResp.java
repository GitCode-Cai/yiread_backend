package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "StartResp", description = "创建对话响应")
public class StartResp {
    @Schema(description = "对话ID（混淆后）")
    private final String cid;
}
