package com.yiread.biz.document.biz;

import com.yiread.biz.document.dao.PdfParagraphDAO;
import com.yiread.biz.document.domain.PdfParagraphDO;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
public class PdfParagraphService {
    private final PdfParagraphDAO pdfParagraphDAO;
    private final PdfParagraphExtractor pdfParagraphExtractor;

    public PdfParagraphService(
            PdfParagraphDAO pdfParagraphDAO,
            PdfParagraphExtractor pdfParagraphExtractor
    ) {
        this.pdfParagraphDAO = pdfParagraphDAO;
        this.pdfParagraphExtractor = pdfParagraphExtractor;
    }

    @org.springframework.transaction.annotation.Transactional
    public void rebuildParagraphs(long globalDocId, Path pdfFile) throws Exception {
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

        long pageCount = rows.stream().map(PdfParagraphDO::getPageIndex).distinct().count();
        log.info("gDoc [{}] paragraph extraction done. pages={}, paragraphs={}", globalDocId, pageCount, rows.size());
    }

    public List<ParagraphView> loadParagraphs(long globalDocId) {
        return this.pdfParagraphDAO.findAllByGlobalDocIdOrderByPageIndexAscParagraphIndexAsc(globalDocId)
                .stream()
                .map(ParagraphView::from)
                .toList();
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
