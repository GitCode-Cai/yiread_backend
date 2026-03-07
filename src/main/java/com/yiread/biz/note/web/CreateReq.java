package com.yiread.biz.note.web;

import com.alibaba.fastjson.JSONObject;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;


@Data
@Schema(name = "CreateReq", description = "创建笔记请求")
public class CreateReq {
    @NotEmpty
    @Schema(description = "文档ID（混淆后）")
    private String docId;
    @NotEmpty
    @Schema(description = "锚点ID")
    private String anchorId;
    @NotEmpty
    @Schema(description = "锚点信息JSON")
    private JSONObject anchor;
    @Schema(description = "笔记内容")
    private String content;
    @Schema(description = "颜色标识")
    private String color;
    @Schema(description = "关联的视频ID列表（混淆后，可选）")
    private List<String> videoIds;
}
