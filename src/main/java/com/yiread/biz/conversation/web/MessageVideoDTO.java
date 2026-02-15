package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class MessageVideoDTO {
    @Schema(description = "视频ID（混淆后）")
    private final String videoId;
    @Schema(description = "状态")
    private final String status;
    @Schema(description = "进度")
    private final String progress;
    @Schema(description = "视频URL")
    private final String url;
}
