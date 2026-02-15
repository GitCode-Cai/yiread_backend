//package com.yiread.infra.vector;
//
//import com.cohere.api.Cohere;
//import com.cohere.api.resources.v2.requests.V2RerankRequest;
//import com.cohere.api.resources.v2.types.V2RerankResponse;
//import com.yiread.base.err.ErrCodes;
//import com.yiread.base.err.YiReadException;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.stereotype.Component;
//
//import java.util.ArrayList;
//import java.util.List;
//
///**
// * Cohere Rerank 客户端实现
// * 使用 Cohere 官方 Java SDK 调用 v2 Rerank API
// */
//@Slf4j
//@Component
//public class CohereRerankClient implements RerankClient {
//
//    private final Cohere cohere;
//    private final String model;
//
//    /**
//     * 构造器注入 Cohere 客户端和模型配置
//     *
//     * @param cohere Cohere 客户端实例
//     * @param model 模型名称（从配置文件读取，默认 rerank-v4.0-pro）
//     */
//    public CohereRerankClient(Cohere cohere,
//                             @Value("${rerank.model:rerank-v4.0-pro}") String model) {
//        if (cohere == null) {
//            throw new IllegalArgumentException("Cohere client cannot be null");
//        }
//        if (model == null || model.isEmpty()) {
//            throw new IllegalArgumentException("Rerank model cannot be null or empty");
//        }
//        this.cohere = cohere;
//        this.model = model;
//        log.info("CohereRerankClient initialized with model: {}", model);
//    }
//
//    @Override
//    public List<RerankResult> rerank(String query, List<String> documents, int topK) {
//        if (query == null || query.isEmpty()) {
//            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "Query cannot be null or empty");
//        }
//        if (documents == null || documents.isEmpty()) {
//            log.warn("Empty documents list, returning empty results");
//            return new ArrayList<>();
//        }
//        if (topK <= 0) {
//            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "topK must be positive");
//        }
//
//        try {
//            log.debug("Starting rerank: queryLength={}, documentsCount={}, topK={}, model={}",
//                    query.length(), documents.size(), topK, model);
//
//            // 构建 V2 Rerank 请求
//            V2RerankRequest request = V2RerankRequest.builder()
//                    .model(model)
//                    .query(query)
//                    .documents(documents)
//                    .topN(Math.min(topK, documents.size()))
//                    .build();
//
//            // 调用 Cohere v2 Rerank API
//            long startTime = System.currentTimeMillis();
//            V2RerankResponse response = cohere.v2().rerank(request);
//            long elapsedMs = System.currentTimeMillis() - startTime;
//            log.debug("Rerank API call completed: elapsedMs={}, model={}", elapsedMs, model);
//
//            // 转换响应为 RerankResult 列表
//            // 注意：Cohere v2 API 返回的结果已经按相关性分数降序排序，无需再次排序
//
//            List<RerankResult> results = new ArrayList<>();
//            if (response.getResults() != null) {
//                for (com.cohere.api.resources.v2.types.V2RerankResponseResultsItem rerankResult : response.getResults()) {
//                    int index = rerankResult.getIndex();
//                    double score = rerankResult.getRelevanceScore();
//                    String document = index >= 0 && index < documents.size()
//                            ? documents.get(index)
//                            : "";
//
//                    results.add(new RerankResult(index, score, document));
//                }
//            }
//
//            // Cohere v2 API 已经返回排序好的结果（按相关性降序），且数量已由 topN 限制
//            log.info("Rerank completed: queryLength={}, documentsCount={}, resultsCount={}, model={}",
//                    query.length(), documents.size(), results.size(), model);
//            return results;
//
//        } catch (YiReadException e) {
//            throw e;
//        } catch (Exception e) {
//            log.error("Rerank failed: queryLength={}, documentsCount={}, topK={}, model={}",
//                    query.length(), documents.size(), topK, model, e);
//            throw new YiReadException(ErrCodes.RAG_RERANK_FAIL, e.getMessage(), e);
//        }
//    }
//}
