package com.yiread.biz.user.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "LoginStatusReq", description = "登录状态请求")
public class LoginStatusReq {
    @Schema(description = "状态token")
    private String statusToken;
}

