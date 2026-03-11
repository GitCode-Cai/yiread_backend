package com.yiread.biz.annotation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "AnnotationDeleteReq", description = "删除标注请求")
public class AnnotationDeleteReq {
    @NotEmpty
    @Schema(description = "标注ID（混淆后）")
    private String annotationId;
}
