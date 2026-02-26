package com.yiread.biz.friend.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "InvitePreviewResp", description = "邀请预览响应")
public class InvitePreviewResp {
    @Schema(description = "邀请人昵称")
    private String inviterNick;
    @Schema(description = "邀请人头像")
    private String inviterAvatar;
    @Schema(description = "是否可发送申请")
    private boolean canApply;
    @Schema(description = "不可发送原因")
    private String reason;
}
