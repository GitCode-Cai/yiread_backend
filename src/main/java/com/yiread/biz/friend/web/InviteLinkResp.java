package com.yiread.biz.friend.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "InviteLinkResp", description = "邀请链接响应")
public class InviteLinkResp {
    @Schema(description = "完整邀请链接")
    private String inviteLink;
    @Schema(description = "邀请token")
    private String inviteToken;
    @Schema(description = "过期时间（epoch毫秒）")
    private long expireAt;
}
