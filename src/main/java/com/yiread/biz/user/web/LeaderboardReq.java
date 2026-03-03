package com.yiread.biz.user.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
@Schema(name = "LeaderboardReq", description = "学习时长排行榜请求")
public class LeaderboardReq {

    @Min(1)
    @Schema(description = "分页页码，从1开始。每个榜单每页固定5条", example = "1")
    private Integer page;
}
