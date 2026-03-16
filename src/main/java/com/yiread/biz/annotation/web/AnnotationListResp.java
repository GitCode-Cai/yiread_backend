package com.yiread.biz.annotation.web;

import com.alibaba.fastjson.JSONObject;
import com.yiread.biz.note.web.NoteVideoVO;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(name = "AnnotationListResp", description = "标注列表响应")
public class AnnotationListResp {
    @Schema(description = "标注列表")
    private List<AnnotationVO> annotations;

    @Data
    @AllArgsConstructor
    @Schema(name = "AnnotationVO", description = "标注信息")
    public static class AnnotationVO {
        @Schema(description = "标注ID（混淆后）")
        private String annotationId;
        @Schema(description = "文档ID（混淆后）")
        private String docId;
        @Schema(description = "标注归属用户ID")
        private String ownerUserId;
        @Schema(description = "标注类型")
        private String type;
        @Schema(description = "页码")
        private Integer pageIndex;
        @Schema(description = "颜色")
        private String color;
        @Schema(description = "选中文本")
        private String selectedText;
        @Schema(description = "下划线标注数据")
        private JSONObject underlineData;
        @Schema(description = "高亮标注数据")
        private JSONObject highlightData;
        @Schema(description = "线段标注数据")
        private JSONObject lineData;
        @Schema(description = "矩形标注数据")
        private JSONObject rectangleData;
        @Schema(description = "标注下的便签列表")
        private List<NoteVO> notes;
    }

    @Data
    @AllArgsConstructor
    @Schema(name = "AnnotationNoteVO", description = "标注下的便签")
    public static class NoteVO {
        @Schema(description = "便签ID（混淆后）")
        private String noteId;
        @Schema(description = "便签内容")
        private String content;
        @Schema(description = "视频列表")
        private List<NoteVideoVO> videos;
    }
}
