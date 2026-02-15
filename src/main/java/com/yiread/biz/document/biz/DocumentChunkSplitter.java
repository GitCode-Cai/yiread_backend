package com.yiread.biz.document.biz;

import com.yiread.biz.document.domain.Chunk;

import java.util.ArrayList;
import java.util.List;

public class DocumentChunkSplitter {
    private static final int FRAGMENT_SIZE = 20;
    private static final int CHUNK_SIZE = 800;

    static List<Chunk> splitChunks(List<String> pageTexts) {
        // 计算每个页面在全文中的起始位置
        int pos = 0;
        int[] pageStarts = new int[pageTexts.size()];

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pageTexts.size(); i++) {
            pageStarts[i] = pos;
            pos += pageTexts.get(i).length() + 1;  // +1 for newline
            sb.append(pageTexts.get(i)).append("\n");
        }
        String fullText = sb.toString();

        // 按换行符拆分
        String[] lines = fullText.split("\n", -1);

        // 按 CHUNK_SIZE 拼回去
        List<String> segments = new ArrayList<>();
        List<Chunk> chunks = new ArrayList<>();

        StringBuilder segment = new StringBuilder();
        int segmentStartPos = 0;  // 记录当前 segment 的起始位置

        for (String line : lines) {
            if (line.isEmpty()) {
                continue;
            }

            // 如果当前 segment 为空，记录起始位置
            if (segment.isEmpty()) {
                segmentStartPos = getGlobalPosition(fullText, line);
            }

            // 判断是否添加到当前 segment
            if (line.length() < FRAGMENT_SIZE || segment.length() + line.length() + 1 < CHUNK_SIZE) {
                if (!segment.isEmpty()) {
                    segment.append("\n");
                }
                segment.append(line);
            } else {
                // segment 已满，保存当前 segment
                if (!segment.isEmpty()) {
                    segments.add(segment.toString());
                    int pageNum = getPageNumber(segmentStartPos, pageStarts);
                    chunks.add(new Chunk(segment.toString(), pageNum));
                }
                // 开始新 segment
                segment = new StringBuilder(line);
                segmentStartPos = getGlobalPosition(fullText, line);
            }
        }

        // 保存最后的 segment
        if (!segment.isEmpty()) {
            segments.add(segment.toString());
            int pageNum = getPageNumber(segmentStartPos, pageStarts);
            chunks.add(new Chunk(segment.toString(), pageNum));
        }

        return chunks;
    }

    /**
     * 根据全文和指定行获取该行在全文中的位置
     */
    private static int getGlobalPosition(String fullText, String line) {
        return fullText.indexOf(line);
    }

    /**
     * 根据全文位置获取所在页码
     * pageStarts 数组存储每一页的起始位置
     */
    private static int getPageNumber(int position, int[] pageStarts) {
        for (int i = pageStarts.length - 1; i >= 0; i--) {
            if (position >= pageStarts[i]) {
                return i + 1;  // 页码从 1 开始
            }
        }
        return 1;  // 默认第一页
    }
}