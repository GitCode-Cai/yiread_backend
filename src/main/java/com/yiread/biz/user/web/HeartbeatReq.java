package com.yiread.biz.user.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "HeartbeatReq", description = "在线心跳请求")
public class HeartbeatReq {

    @Min(0)
    @Schema(description = "客户端时间戳（毫秒）")
    private long clientTs;

    @NotEmpty
    @Schema(description = "会话ID，同一次应用生命周期内保持不变")
    private String sessionId;

    @Min(0)
    @Schema(description = "会话内递增序号，每次心跳+1")
    private long seq;

    @Schema(description = "是否前台活跃，为false时不累计学习时长，不传默认true")
    private Boolean active;
}
