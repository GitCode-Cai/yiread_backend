package com.yiread.biz.annotation.web;

import com.alibaba.fastjson.JSONObject;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "AnnotationUpdateReq", description = "更新标注请求")
public class AnnotationUpdateReq {
    @NotEmpty
    @Schema(description = "标注ID（混淆后）")
    private String annotationId;
    @Schema(description = "标注类型：HIGHLIGHT/UNDERLINE/LINE/RECTANGLE")
    private String type;
    @Schema(description = "页码（从0开始）")
    private Integer pageIndex;
    @Schema(description = "颜色")
    private String color;
    @Schema(description = "选中文本")
    private String selectedText;
    @Schema(description = "下划线标注数据")
    private JSONObject underlineData;
    @Schema(description = "高亮标注数据")
    private JSONObject highlightData;
    @Schema(description = "线段标注数据")
    private JSONObject lineData;
    @Schema(description = "矩形标注数据")
    private JSONObject rectangleData;
}
