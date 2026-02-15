package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "StartReq", description = "创建对话请求")
public class StartReq {
    @NotEmpty
    @Schema(description = "文档ID（混淆后）")
    private String id;
}
