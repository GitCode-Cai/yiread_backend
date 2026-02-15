package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "RagRefDTO", description = "RAG 引用片段")
public class RagRefDTO {
    /**
     * 页码（从1开始）
     */
    @Schema(description = "页码（从1开始）")
    private final int page;
    /**
     * 引用的原文片段
     */
    @Schema(description = "引用的原文片段")
    private final String text;
}
