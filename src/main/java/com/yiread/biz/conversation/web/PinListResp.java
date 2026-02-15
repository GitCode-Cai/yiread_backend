package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(name = "PinListResp", description = "置顶消息列表响应")
public class PinListResp {
    @Schema(description = "置顶消息列表")
    private final List<MessageDTO> pins;
}

