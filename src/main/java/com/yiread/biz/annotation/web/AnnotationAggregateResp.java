package com.yiread.biz.annotation.web;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
@Schema(name = "AnnotationAggregateResp", description = "按段落聚合后的标注结果")
public class AnnotationAggregateResp {
    @Schema(description = "是否降级为按页聚合")
    private boolean degraded;
    @Schema(description = "聚合结果")
    private List<GroupVO> groups;
    @Schema(description = "未匹配到段落的标注")
    private List<AnnotationVO> unmatched;

    @Data
    @AllArgsConstructor
    @Schema(name = "AnnotationAggregateGroupVO", description = "单个段落或页级聚合结果")
    public static class GroupVO {
        @Schema(description = "页码，从0开始")
        private Integer pageIndex;
        @Schema(description = "段落索引，降级场景为空")
        private Integer paragraphIndex;
        @Schema(description = "是否为按页降级聚合")
        private boolean pageFallback;
        @Schema(description = "段落左上角 x")
        private Double x1;
        @Schema(description = "段落左上角 y")
        private Double y1;
        @Schema(description = "段落右下角 x")
        private Double x2;
        @Schema(description = "段落右下角 y")
        private Double y2;
        @Schema(description = "归属到该段落或页的标注列表")
        private List<AnnotationVO> annotations;
    }

    @Data
    @AllArgsConstructor
    @Schema(name = "AnnotationAggregateAnnotationVO", description = "聚合接口返回的轻量标注信息")
    public static class AnnotationVO {
        @Schema(description = "标注类型")
        private String type;
        @Schema(description = "标注归属用户昵称")
        private String nick;
        @Schema(description = "标注归属用户头像")
        private String avatar;
        @Schema(description = "标注下的便签列表")
        private List<AnnotationListResp.NoteVO> notes;
    }
}
