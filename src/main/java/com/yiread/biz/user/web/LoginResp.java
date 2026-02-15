package com.yiread.biz.user.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "LoginResp", description = "登录响应")
public class LoginResp {
    @Schema(description = "登录token")
    private String token;
}

