package com.yiread.biz.annotation.web;

import com.alibaba.fastjson.JSONObject;
import com.yiread.base.result.IdObfuscateUtils;
import com.yiread.base.result.Result;
import com.yiread.base.web.RequestInfo;
import com.yiread.biz.annotation.biz.AnnotationAggregateService;
import com.yiread.biz.annotation.biz.AnnotationManager;
import com.yiread.biz.annotation.domain.AnnotationType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/annotation")
@Tag(name = "annotation", description = "标注接口")
@RequiredArgsConstructor
public class AnnotationController {
    private final AnnotationManager annotationManager;
    private final AnnotationAggregateService annotationAggregateService;

    @PostMapping(value = "/create", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "创建标注", description = "创建文档标注")
    public Result<AnnotationCreateResp> create(@Valid @RequestBody AnnotationCreateReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long userDocId = IdObfuscateUtils.parseUserDocId(req.getDocId());
        AnnotationType type = parseAnnotationType(req.getType());

        long annotationId = this.annotationManager.createAnnotation(
                userId,
                userDocId,
                type,
                req.getPageIndex(),
                req.getColor(),
                req.getSelectedText(),
                toJsonObject(req.getUnderlineData()),
                toJsonObject(req.getHighlightData()),
                toJsonObject(req.getLineData()),
                toJsonObject(req.getRectangleData())
        );
        return Result.success(new AnnotationCreateResp(IdObfuscateUtils.obfuscateAnnotationId(annotationId)));
    }

    @PostMapping(value = "/update", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "更新标注", description = "更新标注颜色与绘制数据")
    public Result<Void> update(@Valid @RequestBody AnnotationUpdateReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long annotationId = IdObfuscateUtils.parseAnnotationId(req.getAnnotationId());
        AnnotationType type = req.getType() == null || req.getType().isEmpty() ? null : parseAnnotationType(req.getType());

        this.annotationManager.updateAnnotation(
                userId,
                annotationId,
                type,
                req.getPageIndex(),
                req.getColor(),
                req.getSelectedText(),
                toJsonObject(req.getUnderlineData()),
                toJsonObject(req.getHighlightData()),
                toJsonObject(req.getLineData()),
                toJsonObject(req.getRectangleData())
        );
        return Result.success();
    }

    @PostMapping(value = "/delete", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "删除标注", description = "删除标注并级联删除其便签")
    public Result<Void> delete(@Valid @RequestBody AnnotationDeleteReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long annotationId = IdObfuscateUtils.parseAnnotationId(req.getAnnotationId());
        this.annotationManager.deleteAnnotation(userId, annotationId);
        return Result.success();
    }

    @PostMapping(value = "/list", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "获取标注列表", description = "获取文档下自己的标注")
    public Result<AnnotationListResp> list(@Valid @RequestBody AnnotationListReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long userDocId = IdObfuscateUtils.parseUserDocId(req.getDocId());
        return Result.success(this.annotationManager.loadAnnotationList(userId, userDocId));
    }

    @PostMapping(value = "/aggregate", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "按段落聚合标注", description = "返回好友的非空白标注聚合结果，优先按文档段落聚合，段落缺失时降级为按页聚合")
    public Result<AnnotationAggregateResp> aggregate(@Valid @RequestBody AnnotationListReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long userDocId = IdObfuscateUtils.parseUserDocId(req.getDocId());
        return Result.success(this.annotationAggregateService.aggregate(userId, userDocId));
    }

    private static AnnotationType parseAnnotationType(String type) {
        return AnnotationType.valueOf(type.toUpperCase(Locale.ROOT));
    }

    private static JSONObject toJsonObject(Map<String, Object> data) {
        if (data == null) {
            return null;
        }
        return new JSONObject(data);
    }
}
