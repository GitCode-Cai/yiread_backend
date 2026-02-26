package com.yiread.biz.friend.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "ApplyDecideResp", description = "处理好友申请响应")
public class ApplyDecideResp {
    @Schema(description = "处理状态")
    private String state;
}
