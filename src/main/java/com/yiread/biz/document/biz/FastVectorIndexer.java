package com.yiread.biz.document.biz;

import com.yiread.biz.document.domain.GlobalDocumentDO;
import com.yiread.infra.qdrant.QdrantHttpClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.util.retry.Retry;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
public class FastVectorIndexer {

    private static final Pattern STATUS_PATTERN = Pattern.compile("status=(\\d{3})");
    private static final DateTimeFormatter PAYLOAD_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final EmbeddingModel embeddingModel;
    private final QdrantHttpClient qdrantHttpClient;
    private final String collectionName;
    private final ZoneId appTimeZone;

    private final int defaultBatchSize;
    private final int defaultEmbedConcurrency;
    private final int defaultUpsertConcurrency;
    private final int retryMaxAttempts;
    private final long retryFirstBackoffMs;
    private final long retryMaxBackoffMs;

    private final AtomicBoolean collectionEnsured = new AtomicBoolean(false);

    public FastVectorIndexer(
            EmbeddingModel embeddingModel,
            @Value("${qdrant.host}") String qdrantHost,
            @Value("${qdrant.port}") int qdrantPort,
            @Value("${spring.ai.vectorstore.qdrant.collection-name:yiread}") String collectionName,
            @Value("${app.timezone}") ZoneId appTimeZone,
            @Value("${yiread.embedding.fast.batch-size}") int defaultBatchSize,
            @Value("${yiread.embedding.fast.embed-concurrency}") int defaultEmbedConcurrency,
            @Value("${yiread.embedding.fast.upsert-concurrency}") int defaultUpsertConcurrency,
            @Value("${yiread.embedding.fast.retry.max-attempts}") int retryMaxAttempts,
            @Value("${yiread.embedding.fast.retry.first-backoff-ms}") long retryFirstBackoffMs,
            @Value("${yiread.embedding.fast.retry.max-backoff-ms}") long retryMaxBackoffMs
    ) {
        this.embeddingModel = embeddingModel;
        this.appTimeZone = appTimeZone;
        this.qdrantHttpClient = new QdrantHttpClient(qdrantHost, qdrantPort);
        this.collectionName = collectionName;
        this.defaultBatchSize = Math.max(1, defaultBatchSize);
        this.defaultEmbedConcurrency = Math.max(1, defaultEmbedConcurrency);
        this.defaultUpsertConcurrency = Math.max(1, defaultUpsertConcurrency);
        this.retryMaxAttempts = Math.max(1, retryMaxAttempts);
        this.retryFirstBackoffMs = Math.max(1, retryFirstBackoffMs);
        this.retryMaxBackoffMs = Math.max(this.retryFirstBackoffMs, retryMaxBackoffMs);
    }

    public Mono<IndexResult> addDocumentsFast(GlobalDocumentDO globalDoc, List<Document> chunkDocs) {
        return addDocumentsFast(globalDoc, chunkDocs, IndexOptions.defaults());
    }

    private void deleteByGlobalDocId(long globalDocId) {
        try {
            this.qdrantHttpClient.deleteByFilter(this.collectionName, Map.of(
                    "should", List.of(
                            Map.of(
                                    "key", "gdoc_id",
                                    "match", Map.of("value", globalDocId)
                            )
                    )
            ));
        } catch (IOException | InterruptedException ex) {
            throw new IllegalStateException("qdrant delete by globalDocId failed: " + globalDocId, ex);
        }
    }

    
    public Mono<IndexResult> addDocumentsFast(GlobalDocumentDO globalDoc, List<Document> chunkDocs, IndexOptions options) {
        
        if (chunkDocs == null || chunkDocs.isEmpty()) {
            return Mono.just(IndexResult.empty());
        }
        
        IndexOptions opts = options == null ? IndexOptions.defaults() : options;

        
        this.deleteByGlobalDocId(globalDoc.getId());

        
        int batchSize = opts.batchSize() > 0 ? opts.batchSize() : this.defaultBatchSize;
        
        int embedConcurrency = opts.embedConcurrency() > 0 ? opts.embedConcurrency() : this.defaultEmbedConcurrency;
        
        int upsertConcurrency = opts.upsertConcurrency() > 0 ? opts.upsertConcurrency() : this.defaultUpsertConcurrency;

        
        long start = System.currentTimeMillis();
        
        AtomicInteger embedRetryCount = new AtomicInteger();
        AtomicInteger upsertRetryCount = new AtomicInteger();
        AtomicInteger batchCounter = new AtomicInteger();

        
        List<ChunkItem> items = prepareChunkItems(globalDoc, chunkDocs);
        
        int total = items.size();

        
        return Flux.fromIterable(items)
                
                .buffer(batchSize)
                
                .flatMap(batch -> embedBatch(globalDoc, batchCounter.incrementAndGet(), batch, embedRetryCount), embedConcurrency)
                
                .flatMap(batch -> upsertBatch(globalDoc, batch.batchNo(), batch, upsertRetryCount), upsertConcurrency)
                
                .collectList()
                
                .map(outcomes -> summarize(total, start, embedRetryCount.get(), upsertRetryCount.get(), outcomes))
                
                .doOnNext(result -> log.info("gDoc [{}] fast index done. total={}, success={}, failed={}, batches={}, elapsed={}ms, embedRetries={}, upsertRetries={}",
                        globalDoc.getId(),
                        result.totalChunks(),
                        result.successCount(),
                        result.failedChunkIds().size(),
                        result.batches(),
                        result.elapsedMs(),
                        result.embedRetryCount(),
                        result.upsertRetryCount()
                ));
    }

    
    private List<ChunkItem> prepareChunkItems(GlobalDocumentDO globalDoc, List<Document> chunkDocs) {
        
        List<ChunkItem> items = new ArrayList<>(chunkDocs.size());
        
        for (int i = 0; i < chunkDocs.size(); i++) {
            Document doc = chunkDocs.get(i);  
            String text = doc.getText();      
            
            if (text == null || text.isBlank()) {
                continue;
            }

            String now = Instant.now().atZone(this.appTimeZone).format(PAYLOAD_TIME_FORMATTER);
            String chunkId = UUID.randomUUID().toString();  
            int page = resolvePage(doc);                     

            
            Map<String, Object> metadata = new HashMap<>();
            Object fileName = doc.getMetadata().get("file_name");
            if (fileName == null) {
                fileName = doc.getMetadata().get("fileName");
            }
            metadata.put("gdoc_id", globalDoc.getId());
            metadata.put("chunk_index", i);
            metadata.put("page_start", page);
            metadata.put("page_end", page);
            metadata.put("source", "pdf");
            metadata.put("file_name", fileName == null ? "" : String.valueOf(fileName));
            metadata.put("total_chunks", chunkDocs.size());
            metadata.put("created_at", now);
            metadata.put("updated_at", now);

            
            doc.getMetadata().putAll(metadata);

            
            Map<String, Object> payload = new HashMap<>(metadata);
            payload.put("doc_content", text);
            items.add(new ChunkItem(chunkId, i, page, text, payload));
        }
        return items;  
    }

    
    private int resolvePage(Document doc) {
        
        Object pageVal = doc.getMetadata().get("page_number");
        
        if (pageVal instanceof Number n) {
            return n.intValue();
        }
        
        if (pageVal != null) {
            try {
                return Integer.parseInt(String.valueOf(pageVal));
            } catch (NumberFormatException ignore) {
                
            }
        }
        
        return 0;
    }

    
    private Mono<EmbeddedBatch> embedBatch(GlobalDocumentDO globalDoc, int batchNo, List<ChunkItem> batch, AtomicInteger retryCounter) {
        
        List<String> texts = batch.stream().map(ChunkItem::text).toList();    
        
        long start = System.currentTimeMillis();    

        
        return Mono.fromCallable(() -> this.embeddingModel.embed(texts))    
                
                .subscribeOn(Schedulers.boundedElastic())    
                
                .map(vectors -> {    
                    
                    long elapsed = System.currentTimeMillis() - start;    
                    
                    if (vectors == null || vectors.size() != batch.size()) {    
                        
                        log.error("gDoc [{}] embed batch {} size mismatch. expected={}, actual={}, elapsed={}ms",    
                                globalDoc.getId(), batchNo, batch.size(), vectors == null ? 0 : vectors.size(), elapsed);
                        
                        return EmbeddedBatch.failed(batchNo, batch);    
                    }

                    
                    List<EmbeddedItem> embeddedItems = new ArrayList<>(batch.size());    
                    
                    for (int i = 0; i < batch.size(); i++) {    
                        ChunkItem item = batch.get(i);    
                        float[] vector = vectors.get(i);
                        
                        if (vector == null || vector.length == 0) {
                            
                            log.error("gDoc [{}] embed batch {} empty vector. chunkId={}", globalDoc.getId(), batchNo, item.chunkId());
                            
                            return EmbeddedBatch.failed(batchNo, batch);
                        }
                        
                        embeddedItems.add(new EmbeddedItem(item, vector));
                    }

                    
                    int dim = embeddedItems.getFirst().vector().length;
                    
                    log.info("gDoc [{}] embed batch {} done. size={}, dim={}, elapsed={}ms",
                            globalDoc.getId(), batchNo, embeddedItems.size(), dim, elapsed);
                    
                    return EmbeddedBatch.success(batchNo, embeddedItems);
                })
                
                .retryWhen(buildRetry("embed", globalDoc, batchNo, batch, retryCounter))
                
                .retryWhen(buildEmbeddingNetworkRetry(globalDoc, batchNo, batch, retryCounter))
                .onErrorResume(ex -> {
                    log.error("gDoc [{}] embed batch {} failed after retries. size={}, reason={}",
                            globalDoc.getId(), batchNo, batch.size(), ex.toString());
                    return Mono.just(EmbeddedBatch.failed(batchNo, batch));
                });
    }

    
    private Mono<UpsertOutcome> upsertBatch(GlobalDocumentDO globalDoc, int batchNo, EmbeddedBatch batch, AtomicInteger retryCounter) {
        
        if (!batch.success()) {
            return Mono.just(UpsertOutcome.failed(batchNo, batch.failedChunkIds()));
        }
        List<EmbeddedItem> items = batch.items();
        int dim = items.getFirst().vector().length;
        long start = System.currentTimeMillis();

        return Mono.fromRunnable(() -> {
                    
                    ensureCollection(dim);
                    
                    List<QdrantHttpClient.Point> points = items.stream()
                            .map(item -> new QdrantHttpClient.Point(
                                    item.item().chunkId(),
                                    item.vector(),
                                    item.item().payload()
                            ))
                            .toList();
                    try {
                        
                        this.qdrantHttpClient.upsert(this.collectionName, points);
                    } catch (IOException | InterruptedException ex) {
                        throw new IllegalStateException("qdrant upsert failed: " + this.collectionName, ex);
                    }
                })
                .subscribeOn(Schedulers.boundedElastic())
                .thenReturn(UpsertOutcome.success(batchNo, items.size()))
                .doOnSuccess(outcome -> log.info("gDoc [{}] upsert batch {} done. size={}, dim={}, elapsed={}ms",
                        globalDoc.getId(), batchNo, items.size(), dim, System.currentTimeMillis() - start))
                .retryWhen(buildRetry("upsert", globalDoc, batchNo, items, retryCounter))
                .onErrorResume(ex -> {
                    
                    List<String> failedIds = items.stream().map(it -> it.item().chunkId()).toList();
                    log.error("gDoc [{}] upsert batch {} failed after retries. size={}, reason={}",
                            globalDoc.getId(), batchNo, items.size(), ex.toString());
                    return Mono.just(UpsertOutcome.failed(batchNo, failedIds));
                });
    }

    
    private void ensureCollection(int dim) {
        
        if (this.collectionEnsured.get()) {
            return;
        }
        synchronized (this.collectionEnsured) {
            
            if (this.collectionEnsured.get()) {
                return;
            }
            try {
                
                this.qdrantHttpClient.ensureCollectionExists(this.collectionName, dim);
                this.collectionEnsured.set(true);
            } catch (IOException | InterruptedException ex) {
                throw new IllegalStateException("ensure qdrant collection failed: " + this.collectionName, ex);
            }
        }
    }

    
    private Retry buildRetry(String stage, GlobalDocumentDO globalDoc, int batchNo, List<?> batch, AtomicInteger retryCounter) {
        
        return Retry.backoff(this.retryMaxAttempts, Duration.ofMillis(this.retryFirstBackoffMs))
                .maxBackoff(Duration.ofMillis(this.retryMaxBackoffMs))
                .jitter(0.5d)
                .filter(this::isRetryable)
                .doBeforeRetry(signal -> {
                    
                    int count = retryCounter.incrementAndGet();
                    log.warn("gDoc [{}] {} batch {} retrying. attempt={}, size={}, reason={}",
                            globalDoc.getId(),
                            stage,
                            batchNo,
                            signal.totalRetries() + 1,
                            batch == null ? 0 : batch.size(),
                            signal.failure().toString());
                    if (count % 20 == 0) {
                        
                        log.warn("gDoc [{}] {} retries accumulated: {}", globalDoc.getId(), stage, count);
                    }
                });
    }

    
    private Retry buildEmbeddingNetworkRetry(GlobalDocumentDO globalDoc, int batchNo, List<?> batch, AtomicInteger retryCounter) {
        
        return Retry.backoff(this.retryMaxAttempts, Duration.ofMillis(this.retryFirstBackoffMs))
                .maxBackoff(Duration.ofMillis(this.retryMaxBackoffMs))
                .jitter(0.5d)
                .filter(this::isEmbeddingRetryable)
                .doBeforeRetry(signal -> {
                    
                    int count = retryCounter.incrementAndGet();
                    log.warn("gDoc [{}] embed batch {} network retry. attempt={}, size={}, reason={}",
                            globalDoc.getId(),
                            batchNo,
                            signal.totalRetries() + 1,
                            batch == null ? 0 : batch.size(),
                            signal.failure().toString());
                    if (count % 20 == 0) {
                        
                        log.warn("gDoc [{}] embed network retries accumulated: {}", globalDoc.getId(), count);
                    }
                });
    }

    
    private boolean isRetryable(Throwable throwable) {
        
        HttpStatusCodeException httpEx = findHttpStatusCodeException(throwable);
        if (httpEx != null) {
            HttpStatus status = HttpStatus.resolve(httpEx.getStatusCode().value());
            if (status != null) {
                return status.value() == 429
                        || status == HttpStatus.SERVICE_UNAVAILABLE
                        || status == HttpStatus.GATEWAY_TIMEOUT
                        || status.is5xxServerError();
            }
            int raw = httpEx.getStatusCode().value();
            return raw == 429 || raw >= 500;
        }

        
        Throwable current = throwable;
        while (current != null) {
            Integer statusCode = extractStatusCode(current.getMessage());
            if (statusCode != null) {
                return statusCode == 429 || statusCode == 503 || statusCode == 504 || statusCode >= 500;
            }
            current = current.getCause();
        }

        
        String msg = null;
        if (throwable != null) {
            msg = throwable.getMessage();
        }
        return msg != null && (msg.contains("429")
                || msg.contains("503")
                || msg.contains("504")
                || msg.contains("timeout")
                || msg.contains("Timeout")
                || msg.contains("qdrant upsert failed"));
    }

    
    private boolean isEmbeddingRetryable(Throwable throwable) {
        
        if (throwable instanceof ResourceAccessException) {
            return true;
        }
        String msg = findMessageInChain(throwable);
        if (msg == null) {
            return false;
        }
        
        return msg.contains("RST_STREAM")
                || msg.contains("Protocol error")
                || msg.contains("protocol error")
                || msg.contains("timeout")
                || msg.contains("Timeout")
                || msg.contains("Connection reset")
                || msg.contains("connection reset");
    }

    
    private HttpStatusCodeException findHttpStatusCodeException(Throwable throwable) {
        
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof HttpStatusCodeException httpStatusCodeException) {
                return httpStatusCodeException;
            }
            current = current.getCause();
        }
        return null;
    }

    
    private String findMessageInChain(Throwable throwable) {
        
        Throwable current = throwable;
        while (current != null) {
            if (current.getMessage() != null && !current.getMessage().isBlank()) {
                return current.getMessage();
            }
            current = current.getCause();
        }
        return null;
    }

    private Integer extractStatusCode(String message) {
        if (message == null) {
            return null;
        }
        Matcher matcher = STATUS_PATTERN.matcher(message);
        if (!matcher.find()) {
            return null;
        }
        try {
            return Integer.parseInt(matcher.group(1));
        } catch (NumberFormatException ignore) {
            return null;
        }
    }

    
    private IndexResult summarize(int total, long start, int embedRetries, int upsertRetries, List<UpsertOutcome> outcomes) {
        int success = 0;
        List<String> failedIds = new ArrayList<>();
        
        for (UpsertOutcome outcome : outcomes) {
            success += outcome.successCount();
            failedIds.addAll(outcome.failedChunkIds());
        }
        
        failedIds = failedIds.stream().filter(Objects::nonNull).distinct().toList();
        long elapsed = System.currentTimeMillis() - start;
        return new IndexResult(total, success, failedIds, elapsed, embedRetries, upsertRetries, outcomes.size());
    }

    private record ChunkItem(String chunkId, int chunkIndex, int page, String text, Map<String, Object> payload) {
    }

    private record EmbeddedItem(ChunkItem item, float[] vector) {
    }

    private record EmbeddedBatch(int batchNo, boolean success, List<EmbeddedItem> items, List<String> failedChunkIds) {
        static EmbeddedBatch success(int batchNo, List<EmbeddedItem> items) {
            return new EmbeddedBatch(batchNo, true, items, List.of());
        }

        static EmbeddedBatch failed(int batchNo, List<ChunkItem> batch) {
            List<String> failedIds = batch.stream().map(ChunkItem::chunkId).toList();
            return new EmbeddedBatch(batchNo, false, List.of(), failedIds);
        }
    }

    private record UpsertOutcome(int batchNo, int successCount, List<String> failedChunkIds) {
        static UpsertOutcome success(int batchNo, int successCount) {
            return new UpsertOutcome(batchNo, successCount, List.of());
        }

        static UpsertOutcome failed(int batchNo, List<String> failedChunkIds) {
            return new UpsertOutcome(batchNo, 0, failedChunkIds);
        }
    }

    public record IndexOptions(int batchSize, int embedConcurrency, int upsertConcurrency) {
        public static IndexOptions defaults() {
            return new IndexOptions(0, 0, 0);
        }
    }

    public record IndexResult(
            int totalChunks,
            int successCount,
            List<String> failedChunkIds,
            long elapsedMs,
            int embedRetryCount,
            int upsertRetryCount,
            int batches
    ) {
        public static IndexResult empty() {
            return new IndexResult(0, 0, List.of(), 0L, 0, 0, 0);
        }
    }
}
