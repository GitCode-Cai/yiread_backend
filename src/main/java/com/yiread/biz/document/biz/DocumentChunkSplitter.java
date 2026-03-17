package com.yiread.biz.document.biz;

import com.yiread.biz.document.domain.Chunk;

import java.util.ArrayList;
import java.util.List;

public class DocumentChunkSplitter {
    private static final int FRAGMENT_SIZE = 20;
    private static final int CHUNK_SIZE = 800;

    static List<Chunk> splitChunks(List<String> pageTexts) {
        
        int pos = 0;
        int[] pageStarts = new int[pageTexts.size()];

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pageTexts.size(); i++) {
            pageStarts[i] = pos;
            pos += pageTexts.get(i).length() + 1;  
            sb.append(pageTexts.get(i)).append("\n");
        }
        String fullText = sb.toString();

        
        String[] lines = fullText.split("\n", -1);

        
        List<String> segments = new ArrayList<>();
        List<Chunk> chunks = new ArrayList<>();

        StringBuilder segment = new StringBuilder();
        int segmentStartPos = 0;  

        for (String line : lines) {
            if (line.isEmpty()) {
                continue;
            }

            
            if (segment.isEmpty()) {
                segmentStartPos = getGlobalPosition(fullText, line);
            }

            
            if (line.length() < FRAGMENT_SIZE || segment.length() + line.length() + 1 < CHUNK_SIZE) {
                if (!segment.isEmpty()) {
                    segment.append("\n");
                }
                segment.append(line);
            } else {
                
                if (!segment.isEmpty()) {
                    segments.add(segment.toString());
                    int pageNum = getPageNumber(segmentStartPos, pageStarts);
                    chunks.add(new Chunk(segment.toString(), pageNum));
                }
                
                segment = new StringBuilder(line);
                segmentStartPos = getGlobalPosition(fullText, line);
            }
        }

        
        if (!segment.isEmpty()) {
            segments.add(segment.toString());
            int pageNum = getPageNumber(segmentStartPos, pageStarts);
            chunks.add(new Chunk(segment.toString(), pageNum));
        }

        return chunks;
    }

    
    private static int getGlobalPosition(String fullText, String line) {
        return fullText.indexOf(line);
    }

    
    private static int getPageNumber(int position, int[] pageStarts) {
        for (int i = pageStarts.length - 1; i >= 0; i--) {
            if (position >= pageStarts[i]) {
                return i + 1;  
            }
        }
        return 1;  
    }
}