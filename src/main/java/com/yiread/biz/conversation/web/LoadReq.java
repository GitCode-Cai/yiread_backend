package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "LoadReq", description = "加载对话请求")
public class LoadReq {
    @NotEmpty
    @Schema(description = "文档ID（混淆后）")
    private String docId;
}
