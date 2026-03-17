package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;


@Data
@AllArgsConstructor
@Schema(name = "ChatSseResult", description = "SSE事件数据包装（Result<ChatResp>）")
public class ChatSseResult {
    @Schema(description = "请求是否成功")
    private final boolean success;
    @Schema(description = "错误码，成功时为空")
    private final String errCode;
    @Schema(description = "错误信息，成功时为空")
    private final String errMsg;
    @Schema(description = "响应数据")
    private final ChatResp data;
}
