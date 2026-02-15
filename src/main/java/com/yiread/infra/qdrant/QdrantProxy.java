package com.yiread.infra.qdrant;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.biz.document.domain.Chunk;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.util.Pair;
import org.springframework.stereotype.Component;

import java.awt.*;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
public class QdrantProxy {
    private static final String COLLECTION_NAME = "yiread";
    private static final int VECTOR_DIMENSIONS = 1024;
    private final QdrantHttpClient client;

    public QdrantProxy(@Value("${qdrant.host}") String host, @Value("${qdrant.port}") int port) throws InterruptedException, IOException {
        this.client = new QdrantHttpClient(host, port);

        this.client.ensureCollectionExists(COLLECTION_NAME, VECTOR_DIMENSIONS);
    }

    /**
     * 存储论文片段的向量
     */
    public void store(long globalDocId, List<QdrantEntry> entries) {
        try {
            this.client.upsert(COLLECTION_NAME, entries.stream().map(
                    e -> new QdrantHttpClient.Point(
                            UUID.randomUUID().toString(),
                            e.embedding(),
                            Map.of(
                                    "globalDocId", globalDocId,
                                    "text", e.chunk().text(),
                                    "page", e.chunk().page()
                            ))).toList());
        } catch (Exception ex) {
            log.error("save chunk vectors error. gDocId: {}", globalDocId, ex);
            throw new YiReadException(ErrCodes.RAG_SAVE_VECTOR_FAIL);
        }
    }

    /**
     * 根据全局文档ID删除向量
     */
    public void deleteByGlobalDocId(long globalDocId) {
        try {
            this.client.deleteByFilter(COLLECTION_NAME, Map.of(
                    "must", List.of(Map.of(
                            "key", "globalDocId",
                            "match", Map.of("value", globalDocId)
                    ))
            ));
        } catch (Exception ex) {
            log.error("删除块向量失败 gDocId: {}", globalDocId, ex);
            throw new YiReadException(ErrCodes.RAG_SAVE_VECTOR_FAIL);
        }
    }

    /**
     * 召回论文片段
     */
    public List<Chunk> recall(long globalDocId, float[] vector, int limit) {
        try {
            List<QdrantHttpClient.ScoredPoint> result = this.client.search(COLLECTION_NAME, vector, limit, Pair.of("globalDocId", globalDocId));
            return result.stream()
                    .map((r -> new Chunk(
                            r.getPayload().getString("text"),
                            r.getPayload().getIntValue("page")
                    ))).toList();
        } catch (Exception ex) {
            log.error("recall from gDocId: {} error", globalDocId, ex);
            throw new YiReadException(ErrCodes.RAG_SEARCH_VECTOR_FAIL);
        }
    }
}
