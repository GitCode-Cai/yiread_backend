package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "CidReq", description = "对话ID请求")
public class CidReq {
    @NotEmpty
    @Schema(description = "对话ID（混淆后）")
    private String cid;
}

