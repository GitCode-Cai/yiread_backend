package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 聊天响应
 * 流式阶段（done=false）：只返回 deltaText
 * 结束阶段（done=true）：可选返回 answer 和 segments
 */
@Data
@AllArgsConstructor
@Schema(name = "ChatResp", description = "聊天流式响应单元")
public class ChatResp {
    @Schema(description = "是否已完成")
    private final boolean done;
    @Schema(description = "本次增量回答（done=false 时返回）")
    private final String deltaText;
    @Schema(description = "本次增量推理块（done=false 时返回）")
    private final List<ReasoningBlock> deltaReasoningBlocks;
    @Schema(description = "本次消耗 token 数")
    private final long tokenUsed;

    // 下面的只有 done=true 的时候才返回

    @Schema(description = "消息ID（done=true 时返回，混淆后）")
    private final String messageId;
    @Schema(description = "完整回答（done=true 时返回）")
    private final String answer;
    @Schema(description = "推理块列表（done=true 时返回）")
    private final List<ReasoningBlock> reasoningBlocks;
    @Schema(description = "对话标题（done=true 时返回）")
    private final String title;
    @Schema(description = "引用映射（done=true 时返回）")
    private final Map<String, RagRefDTO> refs;

    @Data
    @AllArgsConstructor
    @Schema(name = "ReasoningBlock", description = "推理块")
    public static class ReasoningBlock {
        @Schema(description = "小标题")
        private final String heading;
        @Schema(description = "内容")
        private final String body;
    }
}
