package com.yiread.biz.note.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
@Schema(name = "CreateReq", description = "创建便签请求")
public class CreateReq {
    @NotEmpty
    @Schema(description = "标注ID（混淆后）")
    private String annotationId;
    @Schema(description = "便签内容")
    private String content;
    @Schema(description = "关联的视频ID列表（混淆后，可选）")
    private List<String> videoIds;
}
