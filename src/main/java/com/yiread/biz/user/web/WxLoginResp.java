package com.yiread.biz.user.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "WxLoginResp", description = "微信登录参数响应")
public class WxLoginResp {
    @Schema(description = "微信AppId")
    private String appId;
    @Schema(description = "回调地址")
    private String redirectUri;
    @Schema(description = "state参数")
    private String state;
    @Schema(description = "状态token")
    private String statusToken;
}

