package com.yiread.biz.user.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "LoginStatusResp", description = "登录状态响应")
public class LoginStatusResp {
    @Schema(description = "是否已登录")
    private boolean login;
    @Schema(description = "登录token，未登录时为空")
    private String token;
}

