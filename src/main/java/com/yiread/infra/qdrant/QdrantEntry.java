package com.yiread.infra.qdrant;

import com.yiread.biz.document.domain.Chunk;

public record QdrantEntry(
        Chunk chunk,
        float[] embedding
) {
}
