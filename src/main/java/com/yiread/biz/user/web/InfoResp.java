package com.yiread.biz.user.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "InfoResp", description = "用户信息响应")
public class InfoResp {
    @Schema(description = "昵称")
    private String nick;
    @Schema(description = "头像URL")
    private String avatar;
    @Schema(description = "剩余token配额")
    private int tokenRemaining;
    @Schema(description = "已使用token")
    private int tokenUsed;
}
