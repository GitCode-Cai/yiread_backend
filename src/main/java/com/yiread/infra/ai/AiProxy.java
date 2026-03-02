package com.yiread.infra.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.FluxSink;

import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.*;
import java.util.stream.Stream;

@Component
@Slf4j
public class AiProxy {
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient;

    private final String aiUrl;
    private final String aiKey;
    private final EmbeddingModel embeddingModel;

    public AiProxy(@Value("${ai.url}") String aiUrl,
                   @Value("${ai.key}") String aiKey,
                   @Value("${ai.proxy.enabled}") boolean aiProxyEnabled,
                   @Value("${ai.proxy.host}") String aiProxyHost,
                   @Value("${ai.proxy.port}") int aiProxyPort,
                   EmbeddingModel embeddingModel) {
        this.aiUrl = aiUrl;
        this.aiKey = aiKey;
        this.embeddingModel = embeddingModel;

        if (aiProxyEnabled) {
            this.httpClient = HttpClient.newBuilder()
                    .proxy(ProxySelector.of(new InetSocketAddress(aiProxyHost, aiProxyPort)))
                    .build();
        } else {
            this.httpClient = HttpClient.newHttpClient();
        }
    }

    public float[] embed(String text) {
        return this.embeddingModel.embed(text);
    }

    public AiOutput callAiAndWait(LlmType llmType, Message... messages) {
        return this.callAiAndWait(llmType, Arrays.asList(messages));
    }

    public AiOutput callAiAndWait(LlmType llmType, List<Message> messages) {
        return this.callAiStream(llmType, messages)
                .reduce(new AiOutputAccumulator(), AiOutputAccumulator::append)
                .map(AiOutputAccumulator::export)
                .block();
    }

    public Flux<AiOutput> callAiStream(LlmType llmType, List<Message> messages) {
        String requestBody = this.buildRequestBody(llmType, messages);
        if (requestBody == null) {
            return Flux.error(new IllegalStateException("build request body failed"));
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(this.aiUrl + "/v1/chat/completions"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + this.aiKey)
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        var copyOfMdcMap = MDC.getCopyOfContextMap();
        return Flux.create(sink -> {
            int[] tokenUsedTotal = {0};
            AiOutputAccumulator accumulator = new AiOutputAccumulator();

            Thread worker = new Thread(() -> {
                MDC.setContextMap(copyOfMdcMap);
                try {
                    HttpResponse<Stream<String>> response = httpClient.send(request, HttpResponse.BodyHandlers.ofLines());

                    this.handleHttpResponse(response, sink, tokenUsedTotal, accumulator);

                    if (!sink.isCancelled()) {
                        sink.complete();
                    }
                } catch (Exception ex) {
                    if (!sink.isCancelled()) {
                        sink.error(ex);
                    }
                } finally {
                    MDC.clear();
                }
            }, "ai-think-stream");
            worker.setDaemon(true);
            worker.start();
        });
    }

    /**
     * 处理HTTP响应, 将数据流转换为AiOutput
     *
     * @param response       HTTP响应
     * @param sink           数据流接收器
     * @param tokenUsedTotal 累计token使用数
     */
    private void handleHttpResponse(HttpResponse<java.util.stream.Stream<String>> response, FluxSink<AiOutput> sink, int[] tokenUsedTotal, AiOutputAccumulator accumulator) {
        response.body().forEach(line -> {
            if (!line.startsWith("data:")) {
                return;
            }
            String data = line.substring(5).trim();
            if (data.isEmpty()) {
                return;
            }
            if ("[DONE]".equals(data)) {
                return;
            }
            try {
                JsonNode node = objectMapper.readTree(data);
                JsonNode usageNode = node.path("usage").path("total_tokens");
                if (usageNode.isInt()) {
                    // 累计token使用数
                    tokenUsedTotal[0] += usageNode.asInt();
                }

                JsonNode delta = node.path("choices").path(0).path("delta");
                // 取到AI回复的内容
                String content = delta.path("content").asText("");
                // 取到AI的思考的内容
                String reasoningChunk = this.extractReasoningChunk(delta.path("reasoning_details"));

                AiOutput aiOutput = new AiOutput(content, tokenUsedTotal[0], reasoningChunk);
                accumulator.append(aiOutput);
                sink.next(aiOutput);

            } catch (Exception ex) {
                sink.error(ex);
            }
        });
    }

    /**
     * 构建请求体
     *
     * @param llmType  模型类型
     * @param messages 消息
     * @return 请求体
     */
    private String buildRequestBody(LlmType llmType, List<Message> messages) {
        String model = llmType.getModelName();
        List<Map<String, Object>> payloadMessages = messages.stream()
                .map(m -> Map.of(
                        "role", m.getMessageType().name().toLowerCase(),
                        "content", this.buildMessageContent(m)
                ))
                .toList();

        Map<String, Object> payload = new HashMap<>();
        payload.put("model", model);
        payload.put("stream", true);
        payload.put("stream_options", Map.of("include_usage", true));
        payload.put("messages", payloadMessages);
        payload.put("reasoning", Map.of("enabled", true));

        try {
            return this.objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            log.error("Build AI request body failed", ex);
            return null;
        }
    }

    private Object buildMessageContent(Message message) {
        if (!(message instanceof org.springframework.ai.chat.messages.UserMessage userMessage)) {
            return message.getText();
        }
        List<org.springframework.ai.content.Media> mediaList = userMessage.getMedia();
        if (mediaList.isEmpty()) {
            return message.getText();
        }

        List<Map<String, Object>> parts = new java.util.ArrayList<>();
        String text = message.getText();
        if (!text.isBlank()) {
            parts.add(Map.of("type", "text", "text", text));
        }
        for (org.springframework.ai.content.Media media : mediaList) {
            String mimeType = media.getMimeType().toString();
            String base64 = Base64.getEncoder().encodeToString(media.getDataAsByteArray());
            String dataUrl = "data:" + mimeType + ";base64," + base64;
            parts.add(Map.of(
                    "type", "image_url",
                    "image_url", Map.of("url", dataUrl)
            ));
        }
        return parts;
    }

    /**
     * 从reasoning_details中提取reasoning chunk
     */
    private String extractReasoningChunk(JsonNode reasoningDetails) {
        if (!reasoningDetails.isArray()) {
            return "";
        }
        record IndexedText(int index, String text) {
        }
        List<IndexedText> items = new java.util.ArrayList<>();
        for (JsonNode item : reasoningDetails) {
            int index = item.has("index") ? item.path("index").asInt(Integer.MAX_VALUE) : Integer.MAX_VALUE;
            String text = item.path("text").asText("");
            if (!text.isEmpty()) {
                items.add(new IndexedText(index, text));
            }
        }
        items.sort(java.util.Comparator.comparingInt(IndexedText::index));
        StringBuilder chunkBuilder = new StringBuilder();
        for (IndexedText item : items) {
            chunkBuilder.append(item.text());
        }
        return chunkBuilder.toString();
    }

    private static class AiOutputAccumulator {
        private final StringBuilder textSb = new StringBuilder();
        private final StringBuilder reasoningSb = new StringBuilder();
        private final int[] tokenUsed = {0};

        public AiOutputAccumulator append(AiOutput aiOutput) {
            this.textSb.append(aiOutput.text());
            this.reasoningSb.append(aiOutput.reasoning());
            this.tokenUsed[0] += aiOutput.tokenCount();
            return this;
        }

        public AiOutput export() {
            return new AiOutput(this.textSb.toString(), this.tokenUsed[0], this.reasoningSb.toString());
        }
    }

}
