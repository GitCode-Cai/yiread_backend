package com.yiread.biz.note.biz;

import com.alibaba.fastjson.JSONObject;
import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.base.infra.domain.CommonStatus;
import com.yiread.biz.document.biz.DocumentManager;
import com.yiread.biz.note.dao.NoteDAO;
import com.yiread.biz.note.dao.NoteVideoDAO;
import com.yiread.biz.note.domain.NoteDO;
import com.yiread.biz.note.domain.NoteVideoDO;
import com.yiread.biz.video.dao.VideoDAO;
import com.yiread.biz.video.domain.VideoDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class NoteManager {
    private static final String DELETED_PREFIX = "d]";

    private final NoteDAO noteDAO;
    private final NoteVideoDAO noteVideoDAO;
    private final VideoDAO videoDAO;
    private final DocumentManager documentManager;

    private String normalizeContent(String content) {
        return content == null ? "" : content;
    }

    private NoteDO getNoteOrThrow(String userId, long noteId) {
        NoteDO note = this.noteDAO.findById(noteId).orElseThrow(() -> new YiReadException(ErrCodes.NOTE_NOT_EXIST, noteId));

        // 校验文档归属，确保当前用户可操作该便签
        if (!Objects.equals(note.getUserId(), userId)) {
            throw new YiReadException(ErrCodes.NOTE_UID_MISMATCH, noteId, note.getUserId(), userId);
        }

        return note;
    }

    /**
     * 列出文档下的所有便签
     */
    public List<NoteDO> listNotes(String userId, long userDocId) {
        // 校验当前客户与传入的客户文档关系
        this.documentManager.checkUserDocumentBelongsToUser(userId, userDocId);

        return this.noteDAO.findAllByUserDocIdAndStatusOrderByIdDesc(userDocId, CommonStatus.NORMAL);
    }

    /**
     * 创建便签
     */
    public long createNote(String userId, long userDocId, String anchorId, JSONObject anchor, String content, String color,
                           List<Long> videoIds) {
        // 校验当前客户与传入的客户文档关系
        this.documentManager.checkUserDocumentBelongsToUser(userId, userDocId);

        // 校验当前锚点是否存在，没有则创建
        // 幂等设计：同一锚点重复创建时直接返回已有便签ID，传入的 videoIds 不做处理
        NoteDO note = this.noteDAO.findByUserDocIdAndAnchorId(userDocId, anchorId).orElse(null);
        if (note != null) {
            return note.getId();
        }

        note = new NoteDO();
        note.setUserId(userId);
        note.setUserDocId(userDocId);
        note.setStatus(CommonStatus.NORMAL);
        note.setAnchorId(anchorId);
        note.setAnchor(anchor);
        note.setContent(this.normalizeContent(content));
        note.setColor(color);
        this.noteDAO.save(note);

        // 批量写入视频关联
        if (videoIds != null && !videoIds.isEmpty()) {
            long noteId = note.getId();
            for (Long videoId : videoIds) {
                NoteVideoDO rel = new NoteVideoDO();
                rel.setNoteId(noteId);
                rel.setVideoId(videoId);
                this.noteVideoDAO.save(rel);
            }
        }

        return note.getId();
    }

    /**
     * 修改便签
     */
    public void updateNote(String userId, long noteId, String content, JSONObject anchor, String color,
                           List<Long> videoIds) {
        NoteDO note = this.getNoteOrThrow(userId, noteId);
        note.setContent(this.normalizeContent(content));
        if (anchor != null) {
            note.setAnchor(anchor);
        }
        if (color != null) {
            note.setColor(color);
        }
        this.noteDAO.save(note);

        // 若传入 videoIds（包括空列表），则替换所有视频关联
        if (videoIds != null) {
            this.noteVideoDAO.deleteAllByNoteId(noteId);
            for (Long videoId : videoIds) {
                NoteVideoDO rel = new NoteVideoDO();
                rel.setNoteId(noteId);
                rel.setVideoId(videoId);
                this.noteVideoDAO.save(rel);
            }
        }
    }

    /**
     * 批量加载便签对应的视频列表，按 noteId 分组
     */
    public Map<Long, List<VideoDO>> loadNoteVideos(List<Long> noteIds) {
        List<NoteVideoDO> allRels = this.noteVideoDAO.findAllByNoteIdIn(noteIds);
        if (allRels.isEmpty()) {
            return Collections.emptyMap();
        }

        List<Long> videoIds = allRels.stream().map(NoteVideoDO::getVideoId).distinct().toList();
        Map<Long, VideoDO> videoMap = this.videoDAO.findAllByIdIn(videoIds).stream()
                .collect(Collectors.toMap(VideoDO::getId, v -> v));

        return allRels.stream()
                .filter(rel -> videoMap.containsKey(rel.getVideoId()))
                .collect(Collectors.groupingBy(
                        NoteVideoDO::getNoteId,
                        Collectors.mapping(rel -> videoMap.get(rel.getVideoId()), Collectors.toList())
                ));
    }

    /**
     * 删除便签
     */
    public void deleteNote(String userId, long noteId) {
        NoteDO note = this.getNoteOrThrow(userId, noteId);

        // 幂等
        if (note.getStatus() == CommonStatus.DELETED) {
            return;
        }

        // 校验文档归属，确保当前用户可操作该便签
        if (!Objects.equals(note.getUserId(), userId)) {
            throw new YiReadException(ErrCodes.NOTE_UID_MISMATCH, noteId, note.getUserId(), userId);
        }

        note.setStatus(CommonStatus.DELETED);
        note.setAnchorId(DELETED_PREFIX + System.currentTimeMillis() + "-" + note.getAnchorId());
        this.noteDAO.save(note);
    }
}
