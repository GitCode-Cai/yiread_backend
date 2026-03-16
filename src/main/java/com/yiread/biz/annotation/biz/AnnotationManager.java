package com.yiread.biz.annotation.biz;

import com.alibaba.fastjson.JSONObject;
import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.base.infra.domain.CommonStatus;
import com.yiread.base.result.IdObfuscateUtils;
import com.yiread.biz.annotation.dao.AnnotationDAO;
import com.yiread.biz.annotation.domain.AnnotationDO;
import com.yiread.biz.annotation.domain.AnnotationType;
import com.yiread.biz.annotation.web.AnnotationListResp;
import com.yiread.biz.document.biz.DocumentManager;
import com.yiread.biz.document.dao.UserDocumentDAO;
import com.yiread.biz.document.domain.DocumentStatus;
import com.yiread.biz.document.domain.UserDocumentDO;
import com.yiread.biz.friend.biz.FriendManager;
import com.yiread.biz.note.biz.NoteManager;
import com.yiread.biz.note.domain.NoteDO;
import com.yiread.biz.note.web.NoteVideoVO;
import com.yiread.biz.video.domain.VideoDO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class AnnotationManager {
    private final AnnotationDAO annotationDAO;
    private final DocumentManager documentManager;
    private final UserDocumentDAO userDocumentDAO;
    private final FriendManager friendManager;
    private final NoteManager noteManager;

    public AnnotationDO getAnnotationOrThrow(String userId, long annotationId) {
        AnnotationDO annotation = this.annotationDAO.findById(annotationId)
                .orElseThrow(() -> new YiReadException(ErrCodes.ANNOTATION_NOT_EXIST, annotationId));
        if (!Objects.equals(annotation.getUserId(), userId)) {
            throw new YiReadException(ErrCodes.ANNOTATION_UID_MISMATCH, annotationId, annotation.getUserId(), userId);
        }
        return annotation;
    }

    public long createAnnotation(String userId, long userDocId, AnnotationType type, Integer pageIndex, String color,
                                 String selectedText, JSONObject underlineData, JSONObject highlightData,
                                 JSONObject lineData, JSONObject rectangleData) {
        this.documentManager.checkUserDocumentBelongsToUser(userId, userDocId);

        AnnotationDO annotation = new AnnotationDO();
        annotation.setUserId(userId);
        annotation.setUserDocId(userDocId);
        annotation.setStatus(CommonStatus.NORMAL);
        annotation.setType(type);
        annotation.setPageIndex(pageIndex);
        annotation.setColor(color);
        annotation.setSelectedText(selectedText);
        annotation.setUnderlineData(underlineData);
        annotation.setHighlightData(highlightData);
        annotation.setLineData(lineData);
        annotation.setRectangleData(rectangleData);
        this.annotationDAO.save(annotation);
        return annotation.getId();
    }

    public void updateAnnotation(String userId, long annotationId, AnnotationType type, Integer pageIndex, String color,
                                 String selectedText, JSONObject underlineData, JSONObject highlightData,
                                 JSONObject lineData, JSONObject rectangleData) {
        AnnotationDO annotation = this.getAnnotationOrThrow(userId, annotationId);

        if (type != null) {
            annotation.setType(type);
        }
        if (pageIndex != null) {
            annotation.setPageIndex(pageIndex);
        }
        if (color != null) {
            annotation.setColor(color);
        }
        if (selectedText != null) {
            annotation.setSelectedText(selectedText);
        }
        if (underlineData != null) {
            annotation.setUnderlineData(underlineData);
        }
        if (highlightData != null) {
            annotation.setHighlightData(highlightData);
        }
        if (lineData != null) {
            annotation.setLineData(lineData);
        }
        if (rectangleData != null) {
            annotation.setRectangleData(rectangleData);
        }
        this.annotationDAO.save(annotation);
    }

    public void deleteAnnotation(String userId, long annotationId) {
        AnnotationDO annotation = this.getAnnotationOrThrow(userId, annotationId);
        if (annotation.getStatus() == CommonStatus.DELETED) {
            return;
        }

        annotation.setStatus(CommonStatus.DELETED);
        this.annotationDAO.save(annotation);
        this.noteManager.deleteNotesByAnnotationIds(List.of(annotationId));
    }

    public AnnotationListResp loadAnnotationList(String userId, long userDocId) {
        List<AnnotationDO> annotations = this.loadSelfAnnotations(userId, userDocId, CommonStatus.NORMAL);
        if (annotations.isEmpty()) {
            return new AnnotationListResp(Collections.emptyList());
        }

        return new AnnotationListResp(new java.util.ArrayList<>(this.loadAnnotationVOMap(annotations).values()));
    }

    public List<AnnotationDO> loadSelfAnnotations(String userId, long userDocId, CommonStatus status) {
        this.documentManager.checkUserDocumentBelongsToUser(userId, userDocId);
        return this.annotationDAO.findAllByUserDocIdInAndStatusOrderByIdDesc(List.of(userDocId), status);
    }

    public List<AnnotationDO> loadVisibleAnnotations(String userId, long userDocId, CommonStatus status) {
        UserDocumentDO selfDoc = this.documentManager.getUserDocumentOrThrow(userId, userDocId);
        Set<Long> visibleUserDocIds = new LinkedHashSet<>();
        visibleUserDocIds.add(selfDoc.getId());

        List<String> friendUserIds = this.friendManager.getFriendUserIds(userId);
        if (!friendUserIds.isEmpty()) {
            List<UserDocumentDO> friendDocs = this.userDocumentDAO.findAllByGlobalDocIdAndUserIdInAndStatusNot(
                    selfDoc.getGlobalDocId(), friendUserIds, DocumentStatus.DELETED.intValue());
            friendDocs.stream()
                    .map(UserDocumentDO::getId)
                    .forEach(visibleUserDocIds::add);
        }

        return this.annotationDAO.findAllByUserDocIdInAndStatusOrderByIdDesc(visibleUserDocIds, status);
    }

    public Map<Long, AnnotationListResp.AnnotationVO> loadAnnotationVOMap(List<AnnotationDO> annotations) {
        if (annotations.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<NoteDO>> notesByAnnotationId = this.noteManager.loadNotesByAnnotationIds(
                annotations.stream().map(AnnotationDO::getId).toList());
        Map<Long, List<VideoDO>> noteVideosMap = this.noteManager.loadNoteVideos(
                notesByAnnotationId.values().stream().flatMap(List::stream).map(NoteDO::getId).toList());
        Map<Long, AnnotationListResp.AnnotationVO> result = new LinkedHashMap<>();
        for (AnnotationDO annotation : annotations) {
            result.put(annotation.getId(), toAnnotationVO(annotation, notesByAnnotationId, noteVideosMap));
        }
        return result;
    }

    private static AnnotationListResp.AnnotationVO toAnnotationVO(
            AnnotationDO annotation,
            Map<Long, List<NoteDO>> notesByAnnotationId,
            Map<Long, List<VideoDO>> noteVideosMap
    ) {
        List<AnnotationListResp.NoteVO> notes = notesByAnnotationId.getOrDefault(annotation.getId(), Collections.emptyList())
                .stream()
                .map(note -> toNoteVO(note, noteVideosMap))
                .toList();

        return new AnnotationListResp.AnnotationVO(
                IdObfuscateUtils.obfuscateAnnotationId(annotation.getId()),
                IdObfuscateUtils.obfuscateUserDocId(annotation.getUserDocId()),
                annotation.getUserId(),
                toApiType(annotation.getType()),
                annotation.getPageIndex(),
                annotation.getColor(),
                annotation.getSelectedText(),
                annotation.getUnderlineData(),
                annotation.getHighlightData(),
                annotation.getLineData(),
                annotation.getRectangleData(),
                notes
        );
    }

    private static AnnotationListResp.NoteVO toNoteVO(NoteDO note, Map<Long, List<VideoDO>> noteVideosMap) {
        List<NoteVideoVO> videos = noteVideosMap.getOrDefault(note.getId(), Collections.emptyList()).stream()
                .map(v -> new NoteVideoVO(
                        IdObfuscateUtils.obfuscateVideoId(v.getId()),
                        v.getStatus().name(),
                        v.getProgress(),
                        v.getUrl()))
                .toList();

        return new AnnotationListResp.NoteVO(
                IdObfuscateUtils.obfuscateNoteId(note.getId()),
                note.getContent(),
                videos
        );
    }

    private static String toApiType(AnnotationType type) {
        return type.name().toLowerCase(Locale.ROOT);
    }
}
