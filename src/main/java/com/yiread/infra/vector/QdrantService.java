//package com.yiread.infra.vector;
//
//import com.yiread.base.err.ErrCodes;
//import com.yiread.base.err.YiReadException;
//import io.qdrant.client.QdrantClient;
//import io.qdrant.client.QdrantGrpcClient;
//import io.qdrant.client.PointIdFactory;
//import io.qdrant.client.VectorsFactory;
//import io.qdrant.client.ValueFactory;
//import io.qdrant.client.grpc.Points;
//import io.qdrant.client.grpc.Points.PointStruct;
//import io.qdrant.client.grpc.Points.ScoredPoint;
//import io.qdrant.client.grpc.Points.SearchPoints;
//import io.qdrant.client.grpc.Common.Filter;
//import io.qdrant.client.grpc.Collections;
//import io.qdrant.client.grpc.Collections.Distance;
//import io.qdrant.client.grpc.JsonWithInt;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.stereotype.Component;
//
//import jakarta.annotation.PostConstruct;
//import jakarta.annotation.PreDestroy;
//import java.util.ArrayList;
//import java.util.HashMap;
//import java.util.List;
//import java.util.Map;
//import java.util.concurrent.ExecutionException;
//
///**
// * Qdrant 向量数据库服务
// * 负责向量的存储和检索（仅 upsert 和 search）
// * 使用 Factory 类创建所有对象
// */
//@Slf4j
//@Component
//public class QdrantService {
//
//    private static final String COLLECTION_NAME = "document_chunks";
//    /**
//     * 向量维度（与 EmbeddingService 保持一致）
//     */
//    private static final int VECTOR_DIMENSION = 1536;
//
//    @Value("${qdrant.host:localhost}")
//    private String host;
//
//    @Value("${qdrant.port:6334}")
//    private int port;
//
//    private QdrantClient client;
//
//    @PostConstruct
//    public void init() {
//        try {
//            // 使用 gRPC API 初始化 QdrantClient
//            // 根据官方文档：QdrantGrpcClient.newBuilder("localhost").build()
//            // 如果需要指定端口，使用 host:port 格式
//            String endpoint = port != 6334 ? host + ":" + port : host;
//            QdrantGrpcClient grpcClient = QdrantGrpcClient.newBuilder(host,port,false).build();
//            this.client = new QdrantClient(grpcClient);
//            log.info("Qdrant client initialized (gRPC): {}", endpoint);
//
//            // 初始化 collection（如果不存在则创建）
//            ensureCollectionExists();
//        } catch (Exception e) {
//            log.error("Failed to initialize Qdrant client", e);
//            throw new YiReadException(ErrCodes.RAG_QDRANT_UPSERT_FAIL, "Failed to initialize Qdrant client: " + e.getMessage(), e);
//        }
//    }
//
//    /**
//     * 确保 collection 存在，如果不存在则创建
//     */
//    private void ensureCollectionExists() {
//        try {
//            // 检查 collection 是否存在
//            boolean collectionExists = false;
//            try {
//                var collectionInfo = client.getCollectionInfoAsync(COLLECTION_NAME).get();
//                if (collectionInfo != null) {
//                    collectionExists = true;
//                    log.info("Qdrant collection '{}' already exists", COLLECTION_NAME);
//                }
//            } catch (ExecutionException e) {
//                // Collection 不存在时会抛出异常，这是正常的
//                if (e.getCause() != null && e.getCause().getMessage() != null
//                        && e.getCause().getMessage().contains("doesn't exist")) {
//                    log.info("Qdrant collection '{}' does not exist, will create it", COLLECTION_NAME);
//                } else {
//                    throw e;
//                }
//            } catch (InterruptedException e) {
//                Thread.currentThread().interrupt();
//                throw new YiReadException(ErrCodes.RAG_QDRANT_UPSERT_FAIL, "Interrupted while checking collection", e);
//            }
//
//            // 如果 collection 不存在，创建它
//            if (!collectionExists) {
//                log.info("Creating Qdrant collection '{}' with dimension {}", COLLECTION_NAME, VECTOR_DIMENSION);
//
//                // 构建向量配置
//                Collections.VectorParams vectorParams = Collections.VectorParams.newBuilder()
//                        .setSize(VECTOR_DIMENSION)
//                        .setDistance(Distance.Cosine)  // 使用余弦相似度
//                        .build();
//
//                Collections.VectorsConfig vectorsConfig = Collections.VectorsConfig.newBuilder()
//                        .setParams(vectorParams)
//                        .build();
//
//                // 构建创建 collection 的请求
//                Collections.CreateCollection createCollectionRequest = Collections.CreateCollection.newBuilder()
//                        .setCollectionName(COLLECTION_NAME)
//                        .setVectorsConfig(vectorsConfig)
//                        .build();
//
//                // 执行创建
//                try {
//                    client.createCollectionAsync(createCollectionRequest).get();
//                    log.info("Qdrant collection '{}' created successfully", COLLECTION_NAME);
//                } catch (ExecutionException e) {
//                    // 如果创建失败（可能因为并发创建），再次检查是否存在
//                    try {
//                        var collectionInfo = client.getCollectionInfoAsync(COLLECTION_NAME).get();
//                        if (collectionInfo != null) {
//                            log.info("Qdrant collection '{}' was created by another process", COLLECTION_NAME);
//                        } else {
//                            throw new YiReadException(ErrCodes.RAG_QDRANT_UPSERT_FAIL,
//                                    "Failed to create collection: " + e.getCause().getMessage(), e.getCause());
//                        }
//                    } catch (Exception checkEx) {
//                        throw new YiReadException(ErrCodes.RAG_QDRANT_UPSERT_FAIL,
//                                "Failed to create collection: " + e.getCause().getMessage(), e.getCause());
//                    }
//                } catch (InterruptedException e) {
//                    Thread.currentThread().interrupt();
//                    throw new YiReadException(ErrCodes.RAG_QDRANT_UPSERT_FAIL, "Interrupted while creating collection", e);
//                }
//            }
//        } catch (YiReadException e) {
//            throw e;
//        } catch (Exception e) {
//            log.error("Failed to ensure collection exists: {}", COLLECTION_NAME, e);
//            throw new YiReadException(ErrCodes.RAG_QDRANT_UPSERT_FAIL,
//                    "Failed to ensure collection exists: " + e.getMessage(), e);
//        }
//    }
//
//    @PreDestroy
//    public void destroy() {
//        if (client != null) {
//            try {
//                client.close();
//                log.info("Qdrant client closed");
//            } catch (Exception e) {
//                log.error("Error closing Qdrant client", e);
//            }
//        }
//    }
//
//    /**
//     * 插入或更新向量点
//     *
//     * @param pointId 点ID（对应 chunkId）
//     * @param vector 向量
//     * @param payload 元数据（包含 globalDocId, chunkIndex 等）
//     */
//    public void upsert(long pointId, float[] vector, Map<String, Object> payload) {
//        try {
//            log.debug("Upserting point to Qdrant: pointId={}", pointId);
//
//            // 使用 ValueFactory 转换 payload
//            // 根据官方文档：使用 Map.of("color", value("red"), "rand_number", value(32))
//            Map<String, JsonWithInt.Value> qdrantPayload = new HashMap<>();
//            for (Map.Entry<String, Object> entry : payload.entrySet()) {
//                Object value = entry.getValue();
//                JsonWithInt.Value payloadValue;
//                if (value instanceof Number num) {
//                    payloadValue = ValueFactory.value(num.longValue());
//                } else if (value instanceof String str) {
//                    payloadValue = ValueFactory.value(str);
//                } else {
//                    payloadValue = ValueFactory.value(value.toString());
//                }
//                qdrantPayload.put(entry.getKey(), payloadValue);
//            }
//
//            // 使用 VectorsFactory 构建向量
//            List<Float> vectorList = floatList(vector);
//            Points.Vectors vectors = VectorsFactory.vectors(vectorList);
//
//            // 使用 PointIdFactory 构建点ID
//            var pointIdProto = PointIdFactory.id(pointId);
//
//            // 构建点
//            PointStruct point = PointStruct.newBuilder()
//                    .setId(pointIdProto)
//                    .setVectors(vectors)
//                    .putAllPayload(qdrantPayload)
//                    .build();
//
//            // 执行 upsert（使用 Async 方法，等待完成）
//            // 根据官方文档：client.upsertAsync("{collection_name}", points).get()
//            try {
//                client.upsertAsync(COLLECTION_NAME, List.of(point)).get();
//            } catch (ExecutionException e) {
//                throw new YiReadException(ErrCodes.RAG_QDRANT_UPSERT_FAIL, "Upsert execution failed: " + e.getCause().getMessage(), e.getCause());
//            } catch (InterruptedException e) {
//                Thread.currentThread().interrupt();
//                throw new YiReadException(ErrCodes.RAG_QDRANT_UPSERT_FAIL, "Upsert interrupted", e);
//            }
//
//            log.debug("Upserted point to Qdrant: pointId={}", pointId);
//
//        } catch (YiReadException e) {
//            throw e;
//        } catch (Exception e) {
//            log.error("Failed to upsert point to Qdrant: pointId={}", pointId, e);
//            throw new YiReadException(ErrCodes.RAG_QDRANT_UPSERT_FAIL, "pointId=" + pointId + ", error=" + e.getMessage(), e);
//        }
//    }
//
//    /**
//     * 相似度搜索
//     *
//     * @param queryVector 查询向量
//     * @param limit 返回结果数量
//     * @param filter 过滤条件（可选，null 表示不过滤）
//     * @return 相似度搜索结果
//     */
//    public List<ScoredPoint> search(float[] queryVector, int limit, Filter filter) {
//        try {
//            log.debug("Searching in Qdrant: limit={}", limit);
//
//            // 转换向量为 List<Float>
//            List<Float> queryVectorList = floatList(queryVector);
//
//            // 构建 SearchPoints 请求
//            // 根据官方文档：使用 addAllVector() 而不是 setQuery()
//            SearchPoints.Builder requestBuilder = SearchPoints.newBuilder()
//                    .setCollectionName(COLLECTION_NAME)
//                    .addAllVector(queryVectorList)
//                    .setLimit(limit)
//                    .setWithVectors(
//                            Points.WithVectorsSelector.newBuilder()
//                                    .setEnable(true)
//                                    .build()
//                    );
//
//            // 如果提供了 filter，添加到请求中
//            if (filter != null) {
//                requestBuilder.setFilter(filter);
//            }
//
//            SearchPoints request = requestBuilder.build();
//
////            ScoredPoint p = null;
////            List<Float> dataList = p.getVectors().getVector().getDataList();
//            // 执行搜索（使用 Async 方法，等待完成）
//            // 根据官方文档：client.searchAsync(SearchPoints.newBuilder()...).get()
//            List<ScoredPoint> results;
//            try {
//                results = client.searchAsync(request).get();
//            } catch (ExecutionException e) {
//                throw new YiReadException(ErrCodes.RAG_QDRANT_SEARCH_FAIL, "Search execution failed: " + e.getCause().getMessage(), e.getCause());
//            } catch (InterruptedException e) {
//                Thread.currentThread().interrupt();
//                throw new YiReadException(ErrCodes.RAG_QDRANT_SEARCH_FAIL, "Search interrupted", e);
//            }
//
//            log.debug("Search completed, found {} results", results.size());
//
//            return results;
//
//        } catch (YiReadException e) {
//            throw e;
//        } catch (Exception e) {
//            log.error("Failed to search in Qdrant", e);
//            throw new YiReadException(ErrCodes.RAG_QDRANT_SEARCH_FAIL, e.getMessage(), e);
//        }
//    }
//
//    /**
//     * 将 float[] 转换为 List<Float>
//     */
//    private List<Float> floatList(float[] array) {
//        List<Float> list = new ArrayList<>(array.length);
//        for (float f : array) {
//            list.add(f);
//        }
//        return list;
//    }
//}
