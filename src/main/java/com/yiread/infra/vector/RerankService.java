//package com.yiread.infra.vector;
//
//import com.yiread.base.err.ErrCodes;
//import com.yiread.base.err.YiReadException;
//import jakarta.annotation.Resource;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.stereotype.Component;
//
//import java.util.ArrayList;
//import java.util.HashMap;
//import java.util.List;
//import java.util.Map;
//
///**
// * RAG 重排序服务
// * 使用 RerankClient 对检索结果进行重新排序，提升相关性
// */
//@Slf4j
//@Component
//public class RerankService {
//
//    @Resource
//    private RerankClient rerankClient;
//
//    /**
//     * 对检索结果进行重排序
//     *
//     * @param question 用户问题
//     * @param citations 原始检索结果列表
//     * @return 重新排序后的 Citation 列表，按相关性分数降序排列
//     */
//    public List<CitationBO> rerank(String question, List<CitationBO> citations) {
//        if (question == null || question.isEmpty()) {
//            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "Question cannot be null or empty");
//        }
//        if (citations == null || citations.isEmpty()) {
//            log.warn("Empty citations list, returning as is");
//            return citations;
//        }
//
//        try {
//
//            // 先选出一部分候选文档，避免全量文档导致成本过高
//            // 候选文档数量和 topK 数量需要根据实际情况调整
//
//            int candidateN = Math.min(50,citations.size());
//            int topK = Math.min(20,candidateN);
//
//            log.debug("Starting rerank: questionLength={}, citationsCount={}", question.length(), citations.size());
//
//
//            List<CitationBO> candidateCitations = citations.subList(0, candidateN);
//
//            // 1. 提取文档内容列表
//            List<String> documents = candidateCitations.stream().map(CitationBO::content).toList();
//
//            // 2. 调用 RerankClient 进行重排序
//            List<RerankResult> rerankResults = rerankClient.rerank(question, documents,topK);
//
//            // 3. 构建索引到原始 Citation 的映射（用于快速查找）
//            Map<Integer, CitationBO> indexToCitationMap = new HashMap<>();
//            for (int i = 0; i < citations.size(); i++) {
//                indexToCitationMap.put(i, citations.get(i));
//            }
//
//            // 4. 根据 rerank 结果重新排序并更新 score
//            List<CitationBO> rerankedCitations = new ArrayList<>();
//            // List<Integer> processedIndices = new ArrayList<>();
//            boolean[] seen = new boolean[citations.size()];
//
//            for (RerankResult rerankResult : rerankResults) {
//                int originalIndex = rerankResult.index();
//
//                if (originalIndex < 0 || originalIndex >= citations.size()) {
//                    log.warn("Invalid index from rerank: index={}, citationsSize={}", originalIndex, citations.size());
//                    continue;
//                }
//
//                CitationBO originalCitation = indexToCitationMap.get(originalIndex);
//                if (originalCitation == null) {
//                    log.warn("Citation not found for index: {}", originalIndex);
//                    continue;
//                }
//
//                // 使用 rerank 返回的新分数
//                float newScore = (float) rerankResult.score();
//
//                // 创建新的 Citation 对象（record 不可变，需要新建）
//                CitationBO rerankedCitation = new CitationBO(
//                        originalCitation.chunkId(),
//                        originalCitation.chunkIndex(),
//                        newScore,
//                        originalCitation.content(),
//                        originalCitation.startPage(),
//                        originalCitation.endPage(),
//                        originalCitation.vector()
//                );
//                rerankedCitations.add(rerankedCitation);
//                // processedIndices.add(originalIndex);
//                seen[originalIndex] = true;
//            }
//
//            // 如果 rerank 返回的结果数量少于原始数量，补充剩余的（使用原始顺序和分数）
//            if (rerankedCitations.size() < citations.size()) {
//                log.warn("Rerank returned fewer results than expected: reranked={}, original={}",
//                        rerankedCitations.size(), citations.size());
//                // 添加未包含的 citations（保持原始顺序）
//                for (int i = 0; i < citations.size(); i++) {
//                    if(!seen[i]){
//                    // if (!processedIndices.contains(i)) {
//                        rerankedCitations.add(citations.get(i));
//                    }
//                }
//            }
//
//            log.info("Rerank completed: originalCount={}, rerankedCount={}", citations.size(), rerankedCitations.size());
//            return rerankedCitations;
//
//        } catch (YiReadException e) {
//            throw e;
//        } catch (Exception e) {
//            log.error("Rerank failed: questionLength={}, citationsCount={}", question.length(), citations.size(), e);
//            throw new YiReadException(ErrCodes.RAG_RERANK_FAIL, e.getMessage(), e);
//        }
//    }
//}
