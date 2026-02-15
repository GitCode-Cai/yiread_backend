package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "TitleUpdateReq", description = "更新标题请求")
public class TitleUpdateReq {
    @NotEmpty
    @Schema(description = "对话ID（混淆后）")
    private String cid;

    @NotEmpty
    @Schema(description = "新标题")
    private String title;
}
