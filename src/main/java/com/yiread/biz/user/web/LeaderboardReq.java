package com.yiread.biz.user.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "LeaderboardReq", description = "学习时长排行榜请求")
public class LeaderboardReq {

    @NotEmpty
    @Schema(description = "榜单周期：day（日榜）、day3（三日榜）、week（周榜）、month（月榜）、total（总榜）")
    private String period;
}
