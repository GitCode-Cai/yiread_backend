package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 本类只用于Knife4j生成接口文档用,不参与任何实际业务逻辑
 * (此类只影响接口文档中SSE返回类型的接口的Result<ChatResp>显示)
 */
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
