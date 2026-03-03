package com.yiread.biz.user.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "UpdateVisibilityReq", description = "修改排行榜可见性请求")
public class UpdateVisibilityReq {

    @JsonProperty("last_24h")
    @Schema(description = "日榜是否公开，不传则不修改")
    private Boolean last24h;

    @JsonProperty("last_3d")
    @Schema(description = "3日榜是否公开，不传则不修改")
    private Boolean last3d;

    @JsonProperty("last_7d")
    @Schema(description = "7日榜是否公开，不传则不修改")
    private Boolean last7d;

    @JsonProperty("last_30d")
    @Schema(description = "30日榜是否公开，不传则不修改")
    private Boolean last30d;

    @JsonProperty("total")
    @Schema(description = "总榜是否公开，不传则不修改")
    private Boolean total;
}
