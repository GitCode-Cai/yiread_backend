package com.yiread.biz.friend.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(name = "ApplyResp", description = "发送好友申请响应")
public class ApplyResp {
    @Schema(description = "处理状态")
    private String state;
}
