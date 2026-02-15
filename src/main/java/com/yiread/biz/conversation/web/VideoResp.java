package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(name = "VideoResp", description = "创建视频响应")
public class VideoResp {
    @Schema(description = "视频id")
    private String videoId;
    @Schema(description = "向用户展示的“生成中”文案")
    private String text;
}
