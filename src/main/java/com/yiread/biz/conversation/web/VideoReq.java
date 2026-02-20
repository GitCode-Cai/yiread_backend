package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Data
@Schema(name = "VideoReq", description = "创建视频请求")
public class VideoReq {
    @NotEmpty
    @Schema(description = "对话ID（混淆后）")
    private String cid;
    @NotEmpty
    @Schema(description = "用户问题")
    private String question;
    @Schema(description = "用户引用片段（可选）")
    private String quoteTexts;
//    @Schema(description = "图片URL列表（可选）")
//    private List<String> images;
}
