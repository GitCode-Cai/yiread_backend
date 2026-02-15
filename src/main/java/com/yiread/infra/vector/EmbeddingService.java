//package com.yiread.infra.vector;
//
//import com.yiread.base.err.ErrCodes;
//import com.yiread.base.err.YiReadException;
//import com.fasterxml.jackson.databind.JsonNode;
//import com.fasterxml.jackson.databind.ObjectMapper;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.http.HttpEntity;
//import org.springframework.http.HttpHeaders;
//import org.springframework.http.HttpMethod;
//import org.springframework.http.MediaType;
//import org.springframework.http.ResponseEntity;
//import org.springframework.stereotype.Component;
//import org.springframework.web.client.RestTemplate;
//
//import java.util.ArrayList;
//import java.util.HashMap;
//import java.util.List;
//import java.util.Map;
//
///**
// * 文本向量化服务
// * 使用 OpenAI Embedding API（通过 OpenRouter）将文本转换为向量
// */
//@Slf4j
//@Component
//public class EmbeddingService {
//    private static final String EMBEDDING_MODEL = "text-embedding-3-small";
//    private static final int EMBEDDING_DIMENSION = 1536;
//
//    private final RestTemplate restTemplate;
//    private final ObjectMapper objectMapper;
//
//    @Value("${ai.url}")
//    private String aiUrl;
//
//    @Value("${ai.key}")
//    private String aiKey;
//
//    public EmbeddingService() {
//        this.restTemplate = new RestTemplate();
//        this.objectMapper = new ObjectMapper();
//    }
//
//    /**
//     * 将文本转换为向量
//     *
//     * @param content 文本内容
//     * @return 向量数组（维度 1536）
//     */
//    public float[] embed(String content) {
//        if (content == null || content.isEmpty()) {
//            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "Content cannot be null or empty");
//        }
//
//        try {
//            log.debug("Embedding text, length: {}", content.length());
//
//            // 构建请求
//            Map<String, Object> requestBody = new HashMap<>();
//            requestBody.put("model", EMBEDDING_MODEL);
//            requestBody.put("input", content);
//
//            HttpHeaders headers = new HttpHeaders();
//            headers.setContentType(MediaType.APPLICATION_JSON);
//            headers.setBearerAuth(aiKey);
//
//            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);
//
//            // 调用 API
//            String url = aiUrl + "/v1/embeddings";
//            ResponseEntity<String> response = restTemplate.exchange(
//                    url,
//                    HttpMethod.POST,
//                    request,
//                    String.class
//            );
//
//            // 解析响应
//            JsonNode jsonNode = objectMapper.readTree(response.getBody());
//            JsonNode dataNode = jsonNode.get("data");
//
//            if (dataNode == null || !dataNode.isArray() || dataNode.size() == 0) {
//                throw new YiReadException(ErrCodes.RAG_EMBEDDING_FAIL, "Invalid response format");
//            }
//
//            JsonNode embeddingNode = dataNode.get(0).get("embedding");
//            if (embeddingNode == null || !embeddingNode.isArray()) {
//                throw new YiReadException(ErrCodes.RAG_EMBEDDING_FAIL, "Embedding not found in response");
//            }
//
//            // 转换为 float 数组
//            float[] embedding = new float[EMBEDDING_DIMENSION];
//            for (int i = 0; i < EMBEDDING_DIMENSION; i++) {
//                embedding[i] = embeddingNode.get(i).floatValue();
//            }
//
//            log.debug("Embedding completed, dimension: {}", embedding.length);
//            return embedding;
//
//        } catch (YiReadException e) {
//            throw e;
//        } catch (Exception e) {
//            log.error("Embedding failed", e);
//            throw new YiReadException(ErrCodes.RAG_EMBEDDING_FAIL, e.getMessage(), e);
//        }
//    }
//
//    /**
//     * 批量将文本转换为向量
//     * 一次 API 调用处理多个文本，大幅提升性能
//     *
//     * @param contents 文本内容列表
//     * @return 向量数组列表，顺序与输入一致
//     */
//    public List<float[]> embedBatch(List<String> contents) {
//        if (contents == null || contents.isEmpty()) {
//            throw new YiReadException(ErrCodes.ILLEGAL_ARGUMENT, "Contents cannot be null or empty");
//        }
//
//        try {
//            log.info("Batch embedding texts, count: {}", contents.size());
//
//            // 构建请求（input 是数组）
//            Map<String, Object> requestBody = new HashMap<>();
//            requestBody.put("model", EMBEDDING_MODEL);
//            requestBody.put("input", contents);
//
//            HttpHeaders headers = new HttpHeaders();
//            headers.setContentType(MediaType.APPLICATION_JSON);
//            headers.setBearerAuth(aiKey);
//
//            HttpEntity<Map<String, Object>> request = new HttpEntity<>(requestBody, headers);
//
//            // 调用 API
//            String url = aiUrl + "/v1/embeddings";
//            ResponseEntity<String> response = restTemplate.exchange(
//                    url,
//                    HttpMethod.POST,
//                    request,
//                    String.class
//            );
//
//            // 解析响应
//            JsonNode jsonNode = objectMapper.readTree(response.getBody());
//            JsonNode dataNode = jsonNode.get("data");
//            if (dataNode == null || !dataNode.isArray()) {
//                throw new YiReadException(ErrCodes.RAG_EMBEDDING_FAIL, "Invalid response format");
//            }
//
//            // 提取所有向量
//            List<float[]> embeddings = new ArrayList<>();
//            for (int i = 0; i < dataNode.size(); i++) {
//                JsonNode embeddingNode = dataNode.get(i).get("embedding");
//                if (embeddingNode == null || !embeddingNode.isArray()) {
//                    throw new YiReadException(ErrCodes.RAG_EMBEDDING_FAIL,
//                            "Embedding not found for index " + i);
//                }
//
//                float[] embedding = new float[EMBEDDING_DIMENSION];
//                for (int j = 0; j < EMBEDDING_DIMENSION; j++) {
//                    embedding[j] = embeddingNode.get(j).floatValue();
//                }
//                embeddings.add(embedding);
//            }
//
//            log.info("Batch embedding completed, count: {}", embeddings.size());
//            return embeddings;
//
//        } catch (YiReadException e) {
//            throw e;
//        } catch (Exception e) {
//            log.error("Batch embedding failed", e);
//            throw new YiReadException(ErrCodes.RAG_EMBEDDING_FAIL, e.getMessage(), e);
//        }
//    }
//
//    /**
//     * 获取向量维度
//     */
//    public int getDimension() {
//        return EMBEDDING_DIMENSION;
//    }
//}
//
