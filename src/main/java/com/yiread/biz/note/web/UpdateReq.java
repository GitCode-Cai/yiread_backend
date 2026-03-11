package com.yiread.biz.note.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
@Schema(name = "UpdateReq", description = "更新便签请求")
public class UpdateReq {
    @NotEmpty
    @Schema(description = "便签ID（混淆后）")
    private String noteId;
    @Schema(description = "便签内容")
    private String content;
    @Schema(description = "关联的视频ID列表（混淆后，若非null则替换所有关联）")
    private List<String> videoIds;
}
