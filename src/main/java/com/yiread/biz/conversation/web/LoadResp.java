package com.yiread.biz.conversation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(name = "LoadResp", description = "加载对话响应")
public class LoadResp {
    @Schema(description = "文档PDF哈希")
    private String pdfHash;
    @Schema(description = "文档下载地址")
    private String docUrl;
    @Schema(description = "对话列表")
    private List<ConversationDTO> conversations;
}
