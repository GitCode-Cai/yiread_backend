package com.yiread.biz.annotation.biz;

import com.yiread.base.infra.domain.CommonStatus;
import com.yiread.base.result.IdObfuscateUtils;
import com.yiread.biz.annotation.domain.AnnotationDO;
import com.yiread.biz.annotation.web.AnnotationAggregateResp;
import com.yiread.biz.annotation.web.AnnotationListResp;
import com.yiread.biz.document.biz.DocumentManager;
import com.yiread.biz.document.biz.PdfParagraphService;
import com.yiread.biz.document.domain.GlobalDocumentDO;
import com.yiread.biz.note.biz.NoteManager;
import com.yiread.biz.note.domain.NoteDO;
import com.yiread.biz.note.web.NoteVideoVO;
import com.yiread.biz.user.dao.UserDAO;
import com.yiread.biz.user.domain.UserDO;
import com.yiread.biz.video.domain.VideoDO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Objects;

@Slf4j
@Component
@RequiredArgsConstructor
public class AnnotationAggregateService {
    private final AnnotationManager annotationManager;
    private final DocumentManager documentManager;
    private final PdfParagraphService pdfParagraphService;
    private final AnnotationGeometryResolver annotationGeometryResolver;
    private final NoteManager noteManager;
    private final UserDAO userDAO;

    public AnnotationAggregateResp aggregate(String userId, long userDocId) {
        this.documentManager.checkUserDocumentBelongsToUser(userId, userDocId);
        GlobalDocumentDO globalDocument = this.documentManager.getGlobalDocumentOrThrow(userId, userDocId);
        List<AnnotationDO> visibleAnnotations = this.annotationManager.loadVisibleAnnotations(userId, userDocId, CommonStatus.NORMAL);
        Map<Long, List<NoteDO>> validNotesByAnnotationId = loadValidNotesByAnnotationId(visibleAnnotations);
        List<AnnotationDO> annotations = filterFriendAnnotationsWithNotes(userId, visibleAnnotations, validNotesByAnnotationId);
        if (annotations.isEmpty()) {
            return new AnnotationAggregateResp(false, List.of(), List.of());
        }

        Map<Long, AnnotationAggregateResp.AnnotationVO> annotationVOMap =
                buildAggregateAnnotationVOMap(annotations, validNotesByAnnotationId);
        List<PdfParagraphService.ParagraphView> paragraphs = this.pdfParagraphService.loadParagraphs(globalDocument.getId());
        // 降级
        boolean degraded = paragraphs.isEmpty();
        List<AnnotationAggregateResp.GroupVO> groups = degraded
                // 按页聚合
                ? this.aggregateByPage(annotations, annotationVOMap)
                // 按段落聚合
                : this.aggregateByParagraph(annotations, annotationVOMap, paragraphs);
        List<AnnotationAggregateResp.AnnotationVO> unmatched = degraded
                ? List.of()
                // 收集未匹配标注
                : this.collectUnmatched(annotations, annotationVOMap, paragraphs);
        // 超过 20% 未聚合输出警告日志
        if (!annotations.isEmpty()) {
            double unmatchedRatio = (double) unmatched.size() / annotations.size();
            if (!degraded && unmatchedRatio > 0.2d) {
                log.warn("annotation aggregate unmatched ratio is high. userDocId={}, globalDocId={}, annotations={}, unmatched={}",
                        userDocId, globalDocument.getId(), annotations.size(), unmatched.size());
            }
        }
        log.info("annotation aggregate done. userDocId={}, globalDocId={}, annotations={}, groups={}, unmatched={}, degraded={}",
                userDocId, globalDocument.getId(), annotations.size(), groups.size(), unmatched.size(), degraded);

        return new AnnotationAggregateResp(degraded, groups, unmatched);
    }

    private List<AnnotationAggregateResp.GroupVO> aggregateByParagraph(
            List<AnnotationDO> annotations,
            Map<Long, AnnotationAggregateResp.AnnotationVO> annotationVOMap,
            List<PdfParagraphService.ParagraphView> paragraphs
    ) {
        Map<Long, AnnotationAggregateResp.GroupVO> groups = new LinkedHashMap<>();
        Map<Integer, List<PdfParagraphService.ParagraphView>> paragraphsByPage = new HashMap<>();
        for (PdfParagraphService.ParagraphView paragraph : paragraphs) {
            paragraphsByPage.computeIfAbsent(paragraph.getPageIndex(), key -> new ArrayList<>()).add(paragraph);
        }

        for (AnnotationDO annotation : annotations) {
            AnnotationGeometryResolver.BoundingBox box = this.annotationGeometryResolver.resolve(annotation);
            if (box == null || annotation.getPageIndex() == null) {
                continue;
            }
            List<PdfParagraphService.ParagraphView> candidates = paragraphsByPage.getOrDefault(annotation.getPageIndex(), List.of());
            PdfParagraphService.ParagraphView bestParagraph = null;
            double bestArea = 0d;
            for (PdfParagraphService.ParagraphView paragraph : candidates) {
                double overlapArea = box.overlapArea(new AnnotationGeometryResolver.BoundingBox(
                        paragraph.getPageIndex(),
                        paragraph.getX1(),
                        paragraph.getY1(),
                        paragraph.getX2(),
                        paragraph.getY2()));
                if (overlapArea > bestArea) {
                    bestArea = overlapArea;
                    bestParagraph = paragraph;
                }
            }
            if (bestParagraph == null) {
                continue;
            }
            AnnotationAggregateResp.GroupVO group = groups.get(bestParagraph.getId());
            if (group == null) {
                group = new AnnotationAggregateResp.GroupVO(
                        bestParagraph.getPageIndex(),
                        bestParagraph.getParagraphIndex(),
                        false,
                        bestParagraph.getX1(),
                        bestParagraph.getY1(),
                        bestParagraph.getX2(),
                        bestParagraph.getY2(),
                        new ArrayList<>()
                );
                groups.put(bestParagraph.getId(), group);
            }
            group.getAnnotations().add(annotationVOMap.get(annotation.getId()));
        }

        return groups.values().stream()
                .filter(group -> !group.getAnnotations().isEmpty())
                .sorted(Comparator.comparing(AnnotationAggregateResp.GroupVO::getPageIndex)
                        .thenComparing(group -> group.getParagraphIndex() == null ? Integer.MAX_VALUE : group.getParagraphIndex()))
                .toList();
    }

    private List<AnnotationAggregateResp.GroupVO> aggregateByPage(
            List<AnnotationDO> annotations,
            Map<Long, AnnotationAggregateResp.AnnotationVO> annotationVOMap
    ) {
        Map<Integer, List<AnnotationAggregateResp.AnnotationVO>> byPage = new LinkedHashMap<>();
        for (AnnotationDO annotation : annotations) {
            if (annotation.getPageIndex() == null) {
                continue;
            }
            byPage.computeIfAbsent(annotation.getPageIndex(), key -> new ArrayList<>())
                    .add(annotationVOMap.get(annotation.getId()));
        }

        return byPage.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new AnnotationAggregateResp.GroupVO(
                        entry.getKey(),
                        null,
                        true,
                        null,
                        null,
                        null,
                        null,
                        entry.getValue()))
                .toList();
    }

    private List<AnnotationAggregateResp.AnnotationVO> collectUnmatched(
            List<AnnotationDO> annotations,
            Map<Long, AnnotationAggregateResp.AnnotationVO> annotationVOMap,
            List<PdfParagraphService.ParagraphView> paragraphs
    ) {
        List<AnnotationAggregateResp.AnnotationVO> unmatched = new ArrayList<>();
        Map<Integer, List<PdfParagraphService.ParagraphView>> paragraphsByPage = new HashMap<>();
        for (PdfParagraphService.ParagraphView paragraph : paragraphs) {
            paragraphsByPage.computeIfAbsent(paragraph.getPageIndex(), key -> new ArrayList<>()).add(paragraph);
        }
        for (AnnotationDO annotation : annotations) {
            AnnotationGeometryResolver.BoundingBox box = this.annotationGeometryResolver.resolve(annotation);
            if (box == null || annotation.getPageIndex() == null) {
                unmatched.add(annotationVOMap.get(annotation.getId()));
                continue;
            }
            boolean matched = false;
            for (PdfParagraphService.ParagraphView paragraph : paragraphsByPage.getOrDefault(annotation.getPageIndex(), List.of())) {
                double overlapArea = box.overlapArea(new AnnotationGeometryResolver.BoundingBox(
                        paragraph.getPageIndex(),
                        paragraph.getX1(),
                        paragraph.getY1(),
                        paragraph.getX2(),
                        paragraph.getY2()));
                if (overlapArea > 0d) {
                    matched = true;
                    break;
                }
            }
            if (!matched) {
                unmatched.add(annotationVOMap.get(annotation.getId()));
            }
        }
        return unmatched;
    }

    private List<AnnotationDO> filterFriendAnnotationsWithNotes(
            String userId,
            List<AnnotationDO> annotations,
            Map<Long, List<NoteDO>> validNotesByAnnotationId
    ) {
        if (annotations.isEmpty()) {
            return List.of();
        }
        if (validNotesByAnnotationId.isEmpty()) {
            return List.of();
        }
        return annotations.stream()
                .filter(annotation -> !Objects.equals(annotation.getUserId(), userId))
                .filter(annotation -> validNotesByAnnotationId.containsKey(annotation.getId()))
                .toList();
    }

    private Map<Long, AnnotationAggregateResp.AnnotationVO> buildAggregateAnnotationVOMap(
            List<AnnotationDO> annotations,
            Map<Long, List<NoteDO>> validNotesByAnnotationId
    ) {
        if (annotations.isEmpty()) {
            return Map.of();
        }
        Map<String, UserDO> usersById = this.userDAO.findAllByIdIn(
                        annotations.stream().map(AnnotationDO::getUserId).distinct().toList())
                .stream()
                .collect(java.util.stream.Collectors.toMap(UserDO::getId, user -> user));
        Map<Long, List<VideoDO>> noteVideosMap = this.noteManager.loadNoteVideos(
                validNotesByAnnotationId.values().stream().flatMap(List::stream).map(NoteDO::getId).toList());
        Map<Long, AnnotationAggregateResp.AnnotationVO> result = new LinkedHashMap<>();
        for (AnnotationDO annotation : annotations) {
            UserDO owner = usersById.get(annotation.getUserId());
            List<AnnotationListResp.NoteVO> notes = validNotesByAnnotationId.getOrDefault(annotation.getId(), List.of())
                    .stream()
                    .map(note -> toNoteVO(note, noteVideosMap))
                    .toList();
            result.put(annotation.getId(), new AnnotationAggregateResp.AnnotationVO(
                    toApiType(annotation.getType()),
                    owner == null ? "" : owner.getNick(),
                    owner == null ? null : owner.getAvatar(),
                    notes
            ));
        }
        return result;
    }

    private Map<Long, List<NoteDO>> loadValidNotesByAnnotationId(List<AnnotationDO> annotations) {
        Map<Long, List<NoteDO>> notesByAnnotationId = this.noteManager.loadNotesByAnnotationIds(
                annotations.stream().map(AnnotationDO::getId).toList());
        if (notesByAnnotationId.isEmpty()) {
            return Map.of();
        }
        Map<Long, List<NoteDO>> result = new LinkedHashMap<>();
        for (Map.Entry<Long, List<NoteDO>> entry : notesByAnnotationId.entrySet()) {
            List<NoteDO> validNotes = entry.getValue().stream()
                    .filter(note -> note.getContent() != null && !note.getContent().trim().isEmpty())
                    .toList();
            if (!validNotes.isEmpty()) {
                result.put(entry.getKey(), validNotes);
            }
        }
        return result;
    }

    private static AnnotationListResp.NoteVO toNoteVO(NoteDO note, Map<Long, List<VideoDO>> noteVideosMap) {
        List<NoteVideoVO> videos = noteVideosMap.getOrDefault(note.getId(), List.of()).stream()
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

    private static String toApiType(com.yiread.biz.annotation.domain.AnnotationType type) {
        return type == null ? null : type.name().toLowerCase(Locale.ROOT);
    }
}
