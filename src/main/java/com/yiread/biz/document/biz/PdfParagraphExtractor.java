package com.yiread.biz.document.biz;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Slf4j
@Component
public class PdfParagraphExtractor {
    public static final double DEFAULT_LINE_GAP_THRESHOLD = 0.5d;
    public static final double DEFAULT_PARAGRAPH_GAP_THRESHOLD = 1.5d;

    public List<Paragraph> extract(Path pdfFile) throws IOException {
        return this.extract(pdfFile, DEFAULT_LINE_GAP_THRESHOLD, DEFAULT_PARAGRAPH_GAP_THRESHOLD);
    }

    public List<Paragraph> extract(Path pdfFile, double lineGapThreshold, double paragraphGapThreshold) throws IOException {
        try (PDDocument document = Loader.loadPDF(pdfFile.toFile())) {
            ParagraphStripper stripper = new ParagraphStripper(lineGapThreshold, paragraphGapThreshold);
            stripper.getText(document);
            return stripper.getParagraphs();
        }
    }

    public record Paragraph(
            int pageIndex,
            int paragraphIndex,
            double x1,
            double y1,
            double x2,
            double y2,
            String textContent,
            double lineGapThreshold,
            double paragraphGapThreshold
    ) {
    }

    private static final class ParagraphStripper extends PDFTextStripper {
        private final double lineGapThreshold;
        private final double paragraphGapThreshold;
        private final List<Paragraph> paragraphs = new ArrayList<>();
        private final List<Glyph> currentPageGlyphs = new ArrayList<>();

        private ParagraphStripper(double lineGapThreshold, double paragraphGapThreshold) throws IOException {
            this.lineGapThreshold = lineGapThreshold;
            this.paragraphGapThreshold = paragraphGapThreshold;
            this.setSortByPosition(true);
        }

        @Override
        protected void startPage(PDPage page) throws IOException {
            this.currentPageGlyphs.clear();
            super.startPage(page);
        }

        @Override
        protected void writeString(String text, List<TextPosition> textPositions) throws IOException {
            for (TextPosition position : textPositions) {
                String unicode = position.getUnicode();
                if (StringUtils.isBlank(unicode)) {
                    continue;
                }
                this.currentPageGlyphs.add(new Glyph(
                        position.getXDirAdj(),
                        position.getYDirAdj(),
                        Math.max(position.getWidthDirAdj(), 0d),
                        Math.max(position.getHeightDir(), 0d),
                        unicode));
            }
        }

        @Override
        protected void endPage(PDPage page) throws IOException {
            int pageIndex = this.getCurrentPageNo() - 1;
            List<Line> lines = buildLines(this.currentPageGlyphs, this.lineGapThreshold);
            List<Paragraph> pageParagraphs = buildParagraphs(lines, pageIndex, this.lineGapThreshold, this.paragraphGapThreshold);
            this.paragraphs.addAll(pageParagraphs);
            super.endPage(page);
        }

        public List<Paragraph> getParagraphs() {
            return List.copyOf(this.paragraphs);
        }

        private List<Line> buildLines(List<Glyph> glyphs, double threshold) {
            if (glyphs.isEmpty()) {
                return List.of();
            }
            List<Glyph> sorted = glyphs.stream()
                    .sorted(Comparator.comparingDouble(Glyph::y).thenComparingDouble(Glyph::x))
                    .toList();

            List<Line> lines = new ArrayList<>();
            List<Glyph> current = new ArrayList<>();
            double baselineY = Double.NaN;
            double avgHeight = 0d;

            for (Glyph glyph : sorted) {
                if (current.isEmpty()) {
                    current.add(glyph);
                    baselineY = glyph.y();
                    avgHeight = glyph.height();
                    continue;
                }
                double tolerance = Math.max(avgHeight, glyph.height()) * threshold;
                if (Math.abs(glyph.y() - baselineY) > tolerance) {
                    lines.add(toLine(current));
                    current = new ArrayList<>();
                    current.add(glyph);
                    baselineY = glyph.y();
                    avgHeight = glyph.height();
                    continue;
                }
                current.add(glyph);
                baselineY = ((baselineY * (current.size() - 1)) + glyph.y()) / current.size();
                avgHeight = ((avgHeight * (current.size() - 1)) + glyph.height()) / current.size();
            }

            if (!current.isEmpty()) {
                lines.add(toLine(current));
            }
            return lines;
        }

        private List<Paragraph> buildParagraphs(List<Line> lines, int pageIndex, double lineGapThreshold, double paragraphGapThreshold) {
            if (lines.isEmpty()) {
                return List.of();
            }

            List<Paragraph> result = new ArrayList<>();
            List<Line> current = new ArrayList<>();

            for (Line line : lines) {
                if (current.isEmpty()) {
                    current.add(line);
                    continue;
                }
                Line previous = current.get(current.size() - 1);
                double gap = Math.max(0d, line.y1() - previous.y2());
                double threshold = Math.max(previous.height(), line.height()) * paragraphGapThreshold;
                if (gap > threshold) {
                    result.add(toParagraph(current, pageIndex, result.size(), lineGapThreshold, paragraphGapThreshold));
                    current = new ArrayList<>();
                }
                current.add(line);
            }

            if (!current.isEmpty()) {
                result.add(toParagraph(current, pageIndex, result.size(), lineGapThreshold, paragraphGapThreshold));
            }
            return result;
        }

        private Line toLine(List<Glyph> glyphs) {
            List<Glyph> sorted = glyphs.stream()
                    .sorted(Comparator.comparingDouble(Glyph::x))
                    .toList();
            StringBuilder text = new StringBuilder();
            double x1 = Double.MAX_VALUE;
            double y1 = Double.MAX_VALUE;
            double x2 = Double.MIN_VALUE;
            double y2 = Double.MIN_VALUE;
            Glyph previous = null;
            for (Glyph glyph : sorted) {
                if (previous != null) {
                    double gap = glyph.x() - previous.right();
                    double threshold = Math.max(previous.width(), glyph.width()) * 0.35d;
                    if (gap > threshold) {
                        text.append(' ');
                    }
                }
                text.append(glyph.text());
                x1 = Math.min(x1, glyph.x());
                y1 = Math.min(y1, glyph.y());
                x2 = Math.max(x2, glyph.right());
                y2 = Math.max(y2, glyph.bottom());
                previous = glyph;
            }
            return new Line(x1, y1, x2, y2, y2 - y1, normalizeText(text.toString()));
        }

        private Paragraph toParagraph(List<Line> lines, int pageIndex, int paragraphIndex, double lineGapThreshold, double paragraphGapThreshold) {
            double x1 = Double.MAX_VALUE;
            double y1 = Double.MAX_VALUE;
            double x2 = Double.MIN_VALUE;
            double y2 = Double.MIN_VALUE;
            StringBuilder text = new StringBuilder();
            for (Line line : lines) {
                if (text.length() > 0) {
                    text.append('\n');
                }
                text.append(line.text());
                x1 = Math.min(x1, line.x1());
                y1 = Math.min(y1, line.y1());
                x2 = Math.max(x2, line.x2());
                y2 = Math.max(y2, line.y2());
            }
            return new Paragraph(
                    pageIndex,
                    paragraphIndex,
                    x1,
                    y1,
                    x2,
                    y2,
                    normalizeText(text.toString()),
                    lineGapThreshold,
                    paragraphGapThreshold
            );
        }

        private String normalizeText(String text) {
            return text == null ? "" : text.replace('\u00A0', ' ').replaceAll("[ \\t]+", " ").trim();
        }
    }

    private record Glyph(double x, double y, double width, double height, String text) {
        private double right() {
            return this.x + this.width;
        }

        private double bottom() {
            return this.y + this.height;
        }
    }

    private record Line(double x1, double y1, double x2, double y2, double height, String text) {
    }
}
