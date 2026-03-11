package com.yiread.biz.annotation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "AnnotationCreateResp", description = "创建标注响应")
public class AnnotationCreateResp {
    @Schema(description = "标注ID（混淆后）")
    private String annotationId;
}
