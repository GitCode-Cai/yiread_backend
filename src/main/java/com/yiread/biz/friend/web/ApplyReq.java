package com.yiread.biz.friend.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(name = "ApplyReq", description = "发送好友申请请求")
public class ApplyReq {
    @NotEmpty
    @Schema(description = "邀请token")
    private String inviteToken;

    @Size(max = 500)
    @Schema(description = "申请备注")
    private String remark;
}
