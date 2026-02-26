package com.yiread.biz.friend.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "InvitePreviewReq", description = "邀请预览请求")
public class InvitePreviewReq {
    @NotEmpty
    @Schema(description = "邀请token")
    private String inviteToken;
}
