package com.yiread.biz.document.biz;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import com.yiread.biz.document.dao.PdfParagraphDAO;
import com.yiread.biz.document.domain.PdfParagraphDO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class PdfParagraphService {
    private static final String CACHE_KEY_PREFIX = "paragraph:";

    private final PdfParagraphDAO pdfParagraphDAO;
    private final PdfParagraphExtractor pdfParagraphExtractor;
    private final StringRedisTemplate redisTemplate;
    private final long cacheTtlSeconds;

    public PdfParagraphService(
            PdfParagraphDAO pdfParagraphDAO,
            PdfParagraphExtractor pdfParagraphExtractor,
            StringRedisTemplate redisTemplate,
            @Value("${pdf.paragraph.cache.ttl-seconds:3600}") long cacheTtlSeconds
    ) {
        this.pdfParagraphDAO = pdfParagraphDAO;
        this.pdfParagraphExtractor = pdfParagraphExtractor;
        this.redisTemplate = redisTemplate;
        this.cacheTtlSeconds = cacheTtlSeconds;
    }

    public void refreshParagraphs(long globalDocId, Path pdfFile) throws Exception {
        List<PdfParagraphExtractor.Paragraph> parsed = this.pdfParagraphExtractor.extract(pdfFile);
        List<PdfParagraphDO> rows = new ArrayList<>(parsed.size());
        for (PdfParagraphExtractor.Paragraph paragraph : parsed) {
            PdfParagraphDO row = new PdfParagraphDO();
            row.setGlobalDocId(globalDocId);
            row.setPageIndex(paragraph.pageIndex());
            row.setParagraphIndex(paragraph.paragraphIndex());
            row.setX1(paragraph.x1());
            row.setY1(paragraph.y1());
            row.setX2(paragraph.x2());
            row.setY2(paragraph.y2());
            row.setTextContent(paragraph.textContent());
            row.setParseLineGapThreshold(paragraph.lineGapThreshold());
            row.setParseParagraphGapThreshold(paragraph.paragraphGapThreshold());
            rows.add(row);
        }

        this.pdfParagraphDAO.deleteAllByGlobalDocId(globalDocId);
        if (!rows.isEmpty()) {
            this.pdfParagraphDAO.saveAll(rows);
        }
        this.evictCache(globalDocId);

        long pageCount = rows.stream().map(PdfParagraphDO::getPageIndex).distinct().count();
        log.info("gDoc [{}] paragraph extraction done. pages={}, paragraphs={}", globalDocId, pageCount, rows.size());
    }

    public List<ParagraphView> loadParagraphs(long globalDocId) {
        String cached = this.redisTemplate.opsForValue().get(cacheKey(globalDocId));
        if (cached != null && !cached.isBlank()) {
            try {
                List<ParagraphView> views = JSON.parseObject(cached, new TypeReference<List<ParagraphView>>() {});
                if (views != null) {
                    return views;
                }
            } catch (Exception ex) {
                log.warn("Failed to deserialize pdf paragraph cache. globalDocId={}, reason={}", globalDocId, ex.toString());
            }
        }

        List<ParagraphView> views = this.pdfParagraphDAO.findAllByGlobalDocIdOrderByPageIndexAscParagraphIndexAsc(globalDocId)
                .stream()
                .map(ParagraphView::from)
                .toList();
        if (!views.isEmpty()) {
            try {
                this.redisTemplate.opsForValue().set(cacheKey(globalDocId), JSON.toJSONString(views), this.cacheTtlSeconds, TimeUnit.SECONDS);
            } catch (Exception ex) {
                log.warn("Failed to serialize pdf paragraph cache. globalDocId={}, reason={}", globalDocId, ex.toString());
            }
        }
        return views;
    }

    public void evictCache(long globalDocId) {
        this.redisTemplate.delete(cacheKey(globalDocId));
    }

    private static String cacheKey(long globalDocId) {
        return CACHE_KEY_PREFIX + globalDocId;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ParagraphView {
        private long id;
        private int pageIndex;
        private int paragraphIndex;
        private double x1;
        private double y1;
        private double x2;
        private double y2;
        private String textContent;

        public static ParagraphView from(PdfParagraphDO row) {
            return new ParagraphView(
                    row.getId(),
                    row.getPageIndex(),
                    row.getParagraphIndex(),
                    row.getX1(),
                    row.getY1(),
                    row.getX2(),
                    row.getY2(),
                    row.getTextContent());
        }
    }
}
