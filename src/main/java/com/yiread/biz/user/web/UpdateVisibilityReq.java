package com.yiread.biz.user.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
@Schema(name = "UpdateVisibilityReq", description = "修改排行榜可见性请求")
public class UpdateVisibilityReq {

    @NotEmpty
    @Schema(description = "榜单周期：last_24h / last_3d / last_7d / last_30d / total")
    private String period;

    @NotNull
    @JsonProperty("is_public")
    @Schema(description = "是否公开")
    private Boolean isPublic;
}
