package com.yiread.biz.video.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "CancelReq", description = "取消视频请求")
public class CancelReq {
    @NotEmpty
    @Schema(description = "视频ID（混淆后）")
    private String videoId;
}
