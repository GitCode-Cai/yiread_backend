package com.yiread.biz.video.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

@Data
@Schema(name = "StatusReq", description = "视频状态请求")
public class StatusReq {
    @NotEmpty
    @Schema(description = "视频ID列表（混淆后）")
    private List<String> videoIds;
}
