package com.yiread.biz.note.web;

import com.yiread.base.result.IdObfuscateUtils;
import com.yiread.base.result.Result;
import com.yiread.base.web.RequestInfo;
import com.yiread.biz.note.biz.NoteManager;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(value = "/note", consumes = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "note", description = "便签接口")
@RequiredArgsConstructor
public class NoteController {
    private final NoteManager noteManager;

    @PostMapping("/create")
    @Operation(summary = "创建便签", description = "为指定标注创建便签")
    public Result<CreateResp> create(@Valid @RequestBody CreateReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long annotationId = IdObfuscateUtils.parseAnnotationId(req.getAnnotationId());
        List<Long> videoIds = req.getVideoIds() == null ? null : req.getVideoIds().stream()
                .filter(id -> id != null && !id.isEmpty())
                .map(IdObfuscateUtils::parseVideoId)
                .toList();

        long noteId = this.noteManager.createNote(userId, annotationId, req.getContent(), videoIds);
        return Result.success(new CreateResp(IdObfuscateUtils.obfuscateNoteId(noteId)));
    }

    @PostMapping("/update")
    @Operation(summary = "更新便签", description = "更新便签内容与视频关联")
    public Result<Void> update(@Valid @RequestBody UpdateReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long noteId = IdObfuscateUtils.parseNoteId(req.getNoteId());
        List<Long> videoIds = req.getVideoIds() == null ? null : req.getVideoIds().stream()
                .filter(id -> id != null && !id.isEmpty())
                .map(IdObfuscateUtils::parseVideoId)
                .toList();

        this.noteManager.updateNote(userId, noteId, req.getContent(), videoIds);
        return Result.success();
    }

    @PostMapping("/delete")
    @Operation(summary = "删除便签", description = "删除指定便签但保留标注")
    public Result<Void> delete(@Valid @RequestBody DeleteReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long noteId = IdObfuscateUtils.parseNoteId(req.getNoteId());
        this.noteManager.deleteNote(userId, noteId);
        return Result.success();
    }
}
