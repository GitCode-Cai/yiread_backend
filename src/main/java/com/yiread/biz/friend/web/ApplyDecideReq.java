package com.yiread.biz.friend.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

@Data
@Schema(name = "ApplyDecideReq", description = "处理好友申请请求")
public class ApplyDecideReq {
    @NotEmpty
    @Schema(description = "申请ID")
    private String applyId;

    @NotEmpty
    @Schema(description = "处理动作：ACCEPT/REJECT")
    private String action;
}
