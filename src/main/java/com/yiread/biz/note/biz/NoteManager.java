package com.yiread.biz.note.biz;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.base.infra.domain.CommonStatus;
import com.yiread.biz.annotation.dao.AnnotationDAO;
import com.yiread.biz.annotation.domain.AnnotationDO;
import com.yiread.biz.note.dao.NoteDAO;
import com.yiread.biz.note.dao.NoteVideoDAO;
import com.yiread.biz.note.domain.NoteDO;
import com.yiread.biz.note.domain.NoteVideoDO;
import com.yiread.biz.video.dao.VideoDAO;
import com.yiread.biz.video.domain.VideoDO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class NoteManager {
    private final NoteDAO noteDAO;
    private final NoteVideoDAO noteVideoDAO;
    private final VideoDAO videoDAO;
    private final AnnotationDAO annotationDAO;

    private String normalizeContent(String content) {
        return content == null ? "" : content;
    }

    public NoteDO getNoteOrThrow(String userId, long noteId) {
        NoteDO note = this.noteDAO.findById(noteId).orElseThrow(() -> new YiReadException(ErrCodes.NOTE_NOT_EXIST, noteId));
        if (!Objects.equals(note.getUserId(), userId)) {
            throw new YiReadException(ErrCodes.NOTE_UID_MISMATCH, noteId, note.getUserId(), userId);
        }
        return note;
    }

    public long createNote(String userId, long annotationId, String content, List<Long> videoIds) {
        AnnotationDO annotation = this.annotationDAO.findById(annotationId)
                .orElseThrow(() -> new YiReadException(ErrCodes.ANNOTATION_NOT_EXIST, annotationId));
        if (!Objects.equals(annotation.getUserId(), userId)) {
            throw new YiReadException(ErrCodes.ANNOTATION_UID_MISMATCH, annotationId, annotation.getUserId(), userId);
        }

        NoteDO note = new NoteDO();
        note.setUserId(userId);
        note.setAnnotationId(annotationId);
        note.setStatus(CommonStatus.NORMAL);
        note.setContent(this.normalizeContent(content));
        this.noteDAO.save(note);

        if (videoIds != null) {
            this.replaceVideos(note.getId(), videoIds);
        }
        return note.getId();
    }

    public void updateNote(String userId, long noteId, String content, List<Long> videoIds) {
        NoteDO note = this.getNoteOrThrow(userId, noteId);
        note.setContent(this.normalizeContent(content));
        this.noteDAO.save(note);

        if (videoIds != null) {
            this.replaceVideos(noteId, videoIds);
        }
    }

    public void deleteNote(String userId, long noteId) {
        NoteDO note = this.getNoteOrThrow(userId, noteId);
        if (note.getStatus() == CommonStatus.DELETED) {
            return;
        }

        note.setStatus(CommonStatus.DELETED);
        this.noteDAO.save(note);
        this.noteVideoDAO.deleteAllByNoteId(noteId);
    }

    public Map<Long, List<NoteDO>> loadNotesByAnnotationIds(List<Long> annotationIds) {
        if (annotationIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return this.noteDAO.findAllByAnnotationIdInAndStatusOrderByIdDesc(annotationIds, CommonStatus.NORMAL).stream()
                .collect(Collectors.groupingBy(NoteDO::getAnnotationId, LinkedHashMap::new, Collectors.toList()));
    }

    public Map<Long, List<VideoDO>> loadNoteVideos(List<Long> noteIds) {
        if (noteIds.isEmpty()) {
            return Collections.emptyMap();
        }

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

    public void deleteNotesByAnnotationIds(Collection<Long> annotationIds) {
        if (annotationIds.isEmpty()) {
            return;
        }

        List<NoteDO> notes = this.noteDAO.findAllByAnnotationIdInAndStatusOrderByIdDesc(annotationIds, CommonStatus.NORMAL);
        if (notes.isEmpty()) {
            return;
        }

        List<Long> noteIds = notes.stream().map(NoteDO::getId).toList();
        this.noteVideoDAO.deleteAllByNoteIdIn(noteIds);
        for (NoteDO note : notes) {
            note.setStatus(CommonStatus.DELETED);
            this.noteDAO.save(note);
        }
    }

    private void replaceVideos(long noteId, List<Long> videoIds) {
        this.noteVideoDAO.deleteAllByNoteId(noteId);
        for (Long videoId : videoIds) {
            NoteVideoDO rel = new NoteVideoDO();
            rel.setNoteId(noteId);
            rel.setVideoId(videoId);
            this.noteVideoDAO.save(rel);
        }
    }
}
