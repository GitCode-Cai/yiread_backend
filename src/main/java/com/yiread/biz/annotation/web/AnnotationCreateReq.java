package com.yiread.biz.annotation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Map;

@Data
@Schema(name = "AnnotationCreateReq", description = "创建标注请求")
public class AnnotationCreateReq {
    @NotEmpty
    @Schema(description = "文档ID（混淆后）")
    private String docId;
    @NotEmpty
    @Schema(description = "标注类型：HIGHLIGHT/UNDERLINE/LINE/RECTANGLE")
    private String type;
    @NotNull
    @Schema(description = "页码（从0开始）")
    private Integer pageIndex;
    @Schema(description = "颜色")
    private String color;
    @Schema(description = "选中文本")
    private String selectedText;
    @Schema(description = "下划线标注数据", type = "object")
    private Map<String, Object> underlineData;
    @Schema(description = "高亮标注数据", type = "object")
    private Map<String, Object> highlightData;
    @Schema(description = "线段标注数据", type = "object")
    private Map<String, Object> lineData;
    @Schema(description = "矩形标注数据", type = "object")
    private Map<String, Object> rectangleData;
}
