package com.yiread.biz.video.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(name = "StatusResp", description = "视频状态响应")
public class StatusResp {
    @Schema(description = "视频状态列表")
    private final List<VideoStatusDTO> videos;

    @Data
    @AllArgsConstructor
    @Schema(name = "VideoStatusDTO", description = "视频状态信息")
    public static class VideoStatusDTO {
        @Schema(description = "视频ID（混淆后）")
        private final String videoId;
        @Schema(description = "状态")
        private final String status;
        @Schema(description = "进度")
        private final String progress;
        @Schema(description = "视频URL")
        private final String url;
    }
}
