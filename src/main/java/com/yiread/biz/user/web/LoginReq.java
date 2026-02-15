package com.yiread.biz.user.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "LoginReq", description = "登录请求")
public class LoginReq {
    @NotEmpty
    @Schema(description = "邀请码")
    private String inviteCode;
}
