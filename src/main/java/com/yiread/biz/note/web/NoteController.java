package com.yiread.biz.note.web;

import com.yiread.base.result.IdObfuscateUtils;
import com.yiread.base.result.Result;
import com.yiread.base.web.RequestInfo;
import com.yiread.biz.note.biz.NoteManager;
import com.yiread.biz.note.domain.NoteDO;
import com.yiread.biz.video.domain.VideoDO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping(value = "/note", consumes = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "note", description = "笔记接口")
@RequiredArgsConstructor
public class NoteController {
    private final NoteManager noteManager;

    @PostMapping("/list")
    @Operation(summary = "获取笔记列表", description = "获取文档下的笔记列表")
    public Result<ListResp> list(@Valid @RequestBody ListReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long userDocId = IdObfuscateUtils.parseUserDocId(req.getDocId());

        List<NoteDO> notes = this.noteManager.listNotes(userId, userDocId);
        if (notes.isEmpty()) {
            return Result.success(new ListResp(Collections.emptyList()));
        }

        List<Long> noteIds = notes.stream().map(NoteDO::getId).toList();
        Map<Long, List<VideoDO>> noteVideosMap = this.noteManager.loadNoteVideos(noteIds);

        return Result.success(new ListResp(notes.stream()
                .map(n -> {
                    List<NoteVideoVO> videos = noteVideosMap.getOrDefault(n.getId(), Collections.emptyList())
                            .stream()
                            .map(v -> new NoteVideoVO(
                                    IdObfuscateUtils.obfuscateVideoId(v.getId()),
                                    v.getStatus().name(),
                                    v.getProgress(),
                                    v.getUrl()))
                            .toList();
                    return new ListResp.NoteVO(
                            IdObfuscateUtils.obfuscateNoteId(n.getId()),
                            IdObfuscateUtils.obfuscateUserDocId(n.getUserDocId()),
                            n.getAnchorId(),
                            n.getAnchor(),
                            n.getContent(),
                            n.getColor(),
                            videos);
                })
                .toList()));
    }

    /**
     * 创建便签
     */
    @PostMapping("/create")
    @Operation(summary = "创建笔记", description = "创建文档笔记")
    public Result<CreateResp> create(@Valid @RequestBody CreateReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long userDocId = IdObfuscateUtils.parseUserDocId(req.getDocId());

        List<Long> videoIds = (req.getVideoIds() != null)
                ? req.getVideoIds().stream()
                        .filter(id -> id != null && !id.isEmpty())
                        .map(IdObfuscateUtils::parseVideoId)
                        .toList()
                : null;

        long noteId = this.noteManager.createNote(
                userId,
                userDocId,
                req.getAnchorId(),
                req.getAnchor(),
                req.getContent(),
                req.getColor(),
                videoIds
        );

        return Result.success(new CreateResp(IdObfuscateUtils.obfuscateNoteId(noteId)));
    }

    /**
     * 修改便签
     */
    @PostMapping("/update")
    @Operation(summary = "更新笔记", description = "更新笔记内容")
    public Result<Void> update(@Valid @RequestBody UpdateReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long noteId = IdObfuscateUtils.parseNoteId(req.getNoteId());

        List<Long> videoIds = (req.getVideoIds() != null)
                ? req.getVideoIds().stream()
                        .filter(id -> id != null && !id.isEmpty())
                        .map(IdObfuscateUtils::parseVideoId)
                        .toList()
                : null;

        this.noteManager.updateNote(userId, noteId, req.getContent(), req.getAnchor(), req.getColor(), videoIds);

        return Result.success();
    }

    /**
     * 删除便签
     */
    @PostMapping("/delete")
    @Operation(summary = "删除笔记", description = "删除指定笔记")
    public Result<Void> delete(@Valid @RequestBody DeleteReq req) {
        String userId = RequestInfo.getUserIdOrThrow();
        long noteId = IdObfuscateUtils.parseNoteId(req.getNoteId());

        this.noteManager.deleteNote(userId, noteId);

        return Result.success();
    }
}
