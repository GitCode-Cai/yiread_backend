//package com.yiread.infra.vector;
//
//import java.util.List;
//
///**
// * Rerank 客户端接口
// * 提供文档重排序能力
// */
//public interface RerankClient {
//
//    /**
//     * 对文档列表进行重排序
//     *
//     * @param query 查询文本
//     * @param documents 待排序的文档列表
//     * @param topK 返回前 K 个结果
//     * @return 重排序后的结果列表，按相关性分数降序排列
//     */
//    List<RerankResult> rerank(String query, List<String> documents, int topK);
//}
//
