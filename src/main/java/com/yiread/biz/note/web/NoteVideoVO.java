package com.yiread.biz.note.web;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "NoteVideoVO", description = "便签视频信息")
public record NoteVideoVO(
        @Schema(description = "视频ID（混淆后）") String videoId,
        @Schema(description = "视频状态") String status,
        @Schema(description = "视频生成进度") String progress,
        @Schema(description = "视频播放地址") String url
) {}
