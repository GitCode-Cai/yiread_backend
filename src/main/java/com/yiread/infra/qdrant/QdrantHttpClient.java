package com.yiread.infra.qdrant;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.util.Pair;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
public class QdrantHttpClient {
    private final HttpClient httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_2)
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final String baseUrl;

    public QdrantHttpClient(String host, int port) {
        this.baseUrl = "http://" + host + ":" + port;
    }

    /**
     * 确保集合存在（不存在则创建）。
     */
    public void ensureCollectionExists(String collectionName, int vectorSize) throws IOException, InterruptedException {
        if (isCollectionExists(collectionName)) {
            return;
        }
        createCollection(collectionName, vectorSize);
    }

    private boolean isCollectionExists(String collectionName) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(this.baseUrl + "/collections/" + collectionName))
                .GET()
                .build();

        HttpResponse<String> response = this.httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        return response.statusCode() == 200;
    }

    private void createCollection(String collectionName, int vectorSize) throws IOException, InterruptedException {
        Map<String, Object> body = Map.of(
                "vectors", Map.of(
                        "size", vectorSize,
                        "distance", "Cosine"
                )
        );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(this.baseUrl + "/collections/" + collectionName))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(JSON.toJSONString(body)))
                .build();

        HttpResponse<String> response = this.httpClient.send(request,
                HttpResponse.BodyHandlers.ofString());

        boolean success = response.statusCode() >= 200 && response.statusCode() < 300;
        if (success) {
            log.info("创建集合成功: {}", collectionName);
        } else {
            log.error("创建集合失败: {} - {}", collectionName, response.body());
        }
    }

    /**
     * 批量 upsert 向量点。
     */
    public void upsert(String collectionName, List<Point> points) throws IOException, InterruptedException {
        Map<String, Object> body = Map.of(
                "points", points
        );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(this.baseUrl + "/collections/" + collectionName + "/points"))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(JSON.toJSONString(body)))
                .build();

        HttpResponse<String> response = this.httpClient.send(request,
                HttpResponse.BodyHandlers.ofString());

        int statusCode = response.statusCode();
        String bodyText = response.body();
        boolean success = statusCode >= 200 && statusCode < 300;
        if (!success) {
            log.error("qdrant upsert failed: collection={}, status={}, body={}", collectionName, statusCode, bodyText);
            throw new IOException("qdrant upsert failed: status=" + statusCode + ", body=" + bodyText);
        }
    }

    /**
     * 按过滤条件删除向量点。
     */
    public void deleteByFilter(String collectionName, Map<String, Object> filter) throws IOException, InterruptedException {
        Map<String, Object> body = Map.of(
                "filter", filter
        );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(this.baseUrl + "/collections/" + collectionName + "/points/delete"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.toJSONString(body)))
                .build();

        HttpResponse<String> response = this.httpClient.send(request,
                HttpResponse.BodyHandlers.ofString());

        boolean success = response.statusCode() >= 200 && response.statusCode() < 300;
        if (!success) {
            log.error("删除向量失败: {} - {}", collectionName, response.body());
        }
    }

    /**
     * 向量检索。
     */
    public List<ScoredPoint> search(String collectionName, float[] vector, int limit, Pair<String, Object> filter) throws IOException, InterruptedException {
        Map<String, Object> body = Map.of(
                "vector", vector,
                "limit", limit,
                "with_payload", true,
                "with_vector", false,
                "filter", Map.of(
                        "must", List.of(Map.of(
                                "key", filter.getFirst(),
                                "match", Map.of("value", filter.getSecond())))));

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(this.baseUrl + "/collections/" + collectionName + "/points/search"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.toJSONString(body)))
                .build();

        HttpResponse<String> response = this.httpClient.send(request,
                HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() == 200) {
            JSONObject responseBody = JSON.parseObject(response.body());
            JSONArray result = responseBody.getJSONArray("result");

            return result.stream()
                    .map(item -> JSON.toJavaObject((JSONObject) item, ScoredPoint.class))
                    .collect(Collectors.toList());
        } else {
            log.error("检索向量失败: {} - {}", collectionName, response.body());
            return new ArrayList<>();
        }
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Point {
        private String id;
        private float[] vector;
        private Map<String, Object> payload;
    }

    @Data
    public static class ScoredPoint {
        private String id;
        private Double score;
        private JSONObject payload;
    }
}
