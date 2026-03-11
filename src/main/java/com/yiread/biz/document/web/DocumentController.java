package com.yiread.biz.document.web;

import com.yiread.base.infra.dao.EnumInt;
import com.yiread.base.result.IdObfuscateUtils;
import com.yiread.base.result.Result;
import com.yiread.base.web.RequestInfo;
import com.yiread.biz.document.biz.DocumentManager;
import com.yiread.biz.document.domain.DocumentStatus;
import com.yiread.biz.document.domain.UserDocumentDO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(value = "/document", consumes = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "document", description = "文档管理接口")
public class DocumentController {
    @Resource
    private DocumentManager documentManager;

    @PostMapping("/list")
    @Operation(summary = "获取文档列表", description = "获取当前用户的文档列表")
    public Result<ListResp> list() {
        String userId = RequestInfo.getUserIdOrThrow();
        List<UserDocumentDO> userDocs = this.documentManager.listUserDocsByUserId(userId);
        return Result.success(new ListResp(
                userDocs.stream().map(
                                d -> new InfoResp(
                                        IdObfuscateUtils.obfuscateUserDocId(d.getId()),
                                        EnumInt.valueOf(DocumentStatus.class, d.getStatus()).name(),
                                        d.getTitle(),
                                        d.getCoverUrl(),
                                        d.getDocUrl(),
                                        this.documentManager.getPdfUrlByUserDoc(d)
                                ))
                        .toList()
        ));
    }

    @PostMapping("/upload_start")
    @Operation(summary = "开始上传文档", description = "开始上传文档，返回上传URL与文档ID")
    public Result<UploadStartResp> uploadStart(@Valid @RequestBody UploadStartReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        DocumentManager.StartResult result = this.documentManager.startUploadGlobalDocument(userId, req.getPdfHash(), req.getTitle());
        return Result.success(new UploadStartResp(
                result.transferRequired(),
                IdObfuscateUtils.obfuscateUserDocId(result.userDocId()),
                result.uploadUrl()
        ));
    }

    @PostMapping("/upload_end")
    @Operation(summary = "上传文档结束", description = "完成上传后通知服务端解析文档")
    public Result<Void> uploadEnd(@Valid @RequestBody UploadEndReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        this.documentManager.endUploadGlobalDocument(userId, req.getPdfHash());
        return Result.success();
    }

    @PostMapping("/upload_cancel")
    @Operation(summary = "取消上传文档", description = "取消上传中的文档并清理关联记录")
    public Result<Void> uploadCancel(@Valid @RequestBody UploadCancelReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long userDocId = IdObfuscateUtils.parseUserDocId(req.getId());
        this.documentManager.cancelUploadGlobalDocument(userId, userDocId);
        return Result.success();
    }

    @PostMapping("/info")
    @Operation(summary = "获取文档信息", description = "获取指定文档详情")
    public Result<InfoResp> info(@Valid @RequestBody InfoReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long userDocId = IdObfuscateUtils.parseUserDocId(req.getId());
        UserDocumentDO userDoc = this.documentManager.getUserDocumentOrThrow(userId, userDocId);
        return Result.success(new InfoResp(
                IdObfuscateUtils.obfuscateUserDocId(userDocId),
                EnumInt.valueOf(DocumentStatus.class, userDoc.getStatus()).name(),
                userDoc.getTitle(),
                userDoc.getCoverUrl(),
                userDoc.getDocUrl(),
                this.documentManager.getPdfUrlByUserDoc(userDoc)));
    }

    @PostMapping("/rename")
    @Operation(summary = "重命名文档", description = "更新文档标题")
    public Result<Void> rename(@Valid @RequestBody RenameReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long userDocId = IdObfuscateUtils.parseUserDocId(req.getId());
        this.documentManager.renameUserDocument(userId, userDocId, req.getTitle());
        return Result.success();
    }

    @PostMapping("/delete")
    @Operation(summary = "删除文档", description = "删除指定文档")
    public Result<Void> delete(@Valid @RequestBody DeleteReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long userDocId = IdObfuscateUtils.parseUserDocId(req.getId());
        this.documentManager.deleteUserDocument(userId, userDocId);
        return Result.success();
    }
}
