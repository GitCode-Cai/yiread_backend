package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(name = "ConversationDTO", description = "对话信息")
public class ConversationDTO {
    @Schema(description = "对话ID（混淆后）")
    private final String cid;
    @Schema(description = "对话标题")
    private final String title;
    @Schema(description = "消息列表")
    private final List<MessageDTO> messages;
}
