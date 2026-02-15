package com.yiread.biz.note.web;

import com.alibaba.fastjson.JSONObject;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "UpdateReq", description = "更新笔记请求")
public class UpdateReq {
    @NotEmpty
    @Schema(description = "笔记ID（混淆后）")
    private String noteId;
    @Schema(description = "笔记内容")
    private String content;
    @Schema(description = "锚点信息JSON")
    private JSONObject anchor;
    @Schema(description = "颜色标识")
    private String color;
}
