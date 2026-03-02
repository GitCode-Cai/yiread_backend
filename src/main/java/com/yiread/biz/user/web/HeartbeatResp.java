package com.yiread.biz.user.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "HeartbeatResp", description = "在线心跳响应")
public class HeartbeatResp {

    @Schema(description = "服务端时间戳（毫秒）")
    private long serverTs;

    @Schema(description = "累计学习总秒数")
    private long totalStudySeconds;
}
