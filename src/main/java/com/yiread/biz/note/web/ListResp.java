package com.yiread.biz.note.web;

import com.alibaba.fastjson.JSONObject;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(name = "ListResp", description = "笔记列表响应")
public class ListResp {
    @Schema(description = "笔记列表")
    private List<NoteVO> notes;

    @Data
    @AllArgsConstructor
    @Schema(name = "NoteVO", description = "笔记信息")
    public static class NoteVO {
        @Schema(description = "笔记ID（混淆后）")
        private String id;
        @Schema(description = "文档ID（混淆后）")
        private String docId;
        @Schema(description = "锚点ID")
        private String anchorId;
        @Schema(description = "锚点信息JSON")
        private JSONObject anchor;
        @Schema(description = "笔记内容")
        private String content;
        @Schema(description = "颜色标识")
        private String color;
        @Schema(description = "视频列表（无视频时为空列表）")
        private List<NoteVideoVO> videos;
    }
}
