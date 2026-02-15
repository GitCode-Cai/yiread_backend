package com.yiread.biz.conversation.web;

import com.yiread.biz.conversation.domain.MessageRoleType;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(name = "MessageDTO", description = "消息信息")
public class MessageDTO {
    @Schema(description = "消息ID（混淆后）")
    private final String id;
    @Schema(description = "角色类型")
    private final MessageRoleType role;
    @Schema(description = "消息文本")
    private final String text;
    @Schema(description = "用户引用片段列表")
    private final List<String> quoteTexts;
    @Schema(description = "图片URL列表")
    private final List<String> imageUrls;
    @Schema(description = "视频URL")
    private final MessageVideoDTO video;
    @Schema(description = "引用列表")
    private final List<RagRefDTO> citations;

    @Schema(description = "是否置顶")
    private final boolean pinned;
    @Schema(description = "置顶时间（yyyy-MM-dd HH:mm:ss）")
    private final String timePinned;
}
