package com.yiread.biz.annotation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "AnnotationListReq", description = "获取标注列表请求")
public class AnnotationListReq {
    @NotEmpty
    @Schema(description = "文档ID（混淆后）")
    private String docId;
}
