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

    /**
     * 快速添加文档到索引的方法
     * 该方法使用响应式编程模型，通过Flux和Mono处理异步操作
     *
     * @param globalDoc 全局文档对象，包含文档的元信息
     * @param chunkDocs 文档块列表，需要被索引的文档分块
     * @param options   索引选项，包含批处理大小、并发数等配置
     * @return 返回一个Mono对象，最终包含索引结果
     */
    public Mono<IndexResult> addDocumentsFast(GlobalDocumentDO globalDoc, List<Document> chunkDocs, IndexOptions options) {
        // 如果文档块列表为空或null，直接返回空的索引结果
        if (chunkDocs == null || chunkDocs.isEmpty()) {
            return Mono.just(IndexResult.empty());
        }
        // 设置索引选项，如果options为null则使用默认选项
        IndexOptions opts = options == null ? IndexOptions.defaults() : options;

        // 删除已存在的索引
        this.deleteByGlobalDocId(globalDoc.getId());

        // 设置批处理大小，如果options中未指定则使用默认值
        int batchSize = opts.batchSize() > 0 ? opts.batchSize() : this.defaultBatchSize;
        // 设置嵌入并发数，如果options中未指定则使用默认值
        int embedConcurrency = opts.embedConcurrency() > 0 ? opts.embedConcurrency() : this.defaultEmbedConcurrency;
        // 设置更新插入并发数，如果options中未指定则使用默认值
        int upsertConcurrency = opts.upsertConcurrency() > 0 ? opts.upsertConcurrency() : this.defaultUpsertConcurrency;

        // 记录开始时间
        long start = System.currentTimeMillis();
        // 创建原子计数器，用于统计重试次数和批处理计数
        AtomicInteger embedRetryCount = new AtomicInteger();
        AtomicInteger upsertRetryCount = new AtomicInteger();
        AtomicInteger batchCounter = new AtomicInteger();

        // 准备文档块项列表
        List<ChunkItem> items = prepareChunkItems(globalDoc, chunkDocs);
        // 获取总文档块数量
        int total = items.size();

        // 使用Flux处理文档块列表，进行批处理和异步操作
        return Flux.fromIterable(items)
                // 按指定大小对文档块进行分组
                .buffer(batchSize)
                // 并发处理嵌入操作
                .flatMap(batch -> embedBatch(globalDoc, batchCounter.incrementAndGet(), batch, embedRetryCount), embedConcurrency)
                // 并发处理更新插入操作
                .flatMap(batch -> upsertBatch(globalDoc, batch.batchNo(), batch, upsertRetryCount), upsertConcurrency)
                // 收集所有操作结果
                .collectList()
                // 生成索引结果摘要
                .map(outcomes -> summarize(total, start, embedRetryCount.get(), upsertRetryCount.get(), outcomes))
                // 记录索引完成的日志信息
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

    /**
     * 准备块项目(ChunkItem)列表的方法
     * 该方法将文档列表转换为块项目列表，每个块项目包含文本、元数据等信息
     *
     * @param globalDoc 全局文档对象，包含文档的全局信息
     * @param chunkDocs 需要处理的文档列表
     * @return 包含处理后的块项目的列表
     */
    private List<ChunkItem> prepareChunkItems(GlobalDocumentDO globalDoc, List<Document> chunkDocs) {
        // 根据输入文档列表的大小初始化结果列表，避免扩容操作
        List<ChunkItem> items = new ArrayList<>(chunkDocs.size());
        // 遍历文档列表，处理每个文档
        for (int i = 0; i < chunkDocs.size(); i++) {
            Document doc = chunkDocs.get(i);  // 获取当前索引处的文档
            String text = doc.getText();      // 获取文档文本内容
            // 跳过空文本或空白文本的文档
            if (text == null || text.isBlank()) {
                continue;
            }

            String now = Instant.now().atZone(this.appTimeZone).format(PAYLOAD_TIME_FORMATTER);
            String chunkId = UUID.randomUUID().toString();  // 生成唯一的块ID
            int page = resolvePage(doc);                     // 解析文档页码

            // 创建并填充元数据映射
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

            // 将元数据更新回文档对象
            doc.getMetadata().putAll(metadata);

            // 创建新的块项目并添加到结果列表
            Map<String, Object> payload = new HashMap<>(metadata);
            payload.put("doc_content", text);
            items.add(new ChunkItem(chunkId, i, page, text, payload));
        }
        return items;  // 返回处理后的块项目列表
    }

    /**
     * 解析文档页码的方法
     *
     * @param doc 包含元数据的文档对象
     * @return 解析得到的页码，如果无法解析则返回0
     */
    private int resolvePage(Document doc) {
        // 从文档元数据中获取page字段的值
        Object pageVal = doc.getMetadata().get("page_number");
        // 检查pageVal是否为Number类型，如果是则转换为int值返回
        if (pageVal instanceof Number n) {
            return n.intValue();
        }
        // 如果pageVal不为null，尝试将其转换为字符串并解析为整数
        if (pageVal != null) {
            try {
                return Integer.parseInt(String.valueOf(pageVal));
            } catch (NumberFormatException ignore) {
                // 如果转换失败，忽略异常并继续执行
            }
        }
        // 如果以上条件都不满足，返回默认值0
        return 0;
    }

    /**
     * 对一批文档块进行向量嵌入处理
     *
     * @param globalDoc    全局文档对象
     * @param batchNo      批次号
     * @param batch        待处理的文档块列表
     * @param retryCounter 重试计数器
     * @return 返回一个包含嵌入结果的Mono对象
     */
    private Mono<EmbeddedBatch> embedBatch(GlobalDocumentDO globalDoc, int batchNo, List<ChunkItem> batch, AtomicInteger retryCounter) {
        // 提取文档块中的文本内容
        List<String> texts = batch.stream().map(ChunkItem::text).toList();    // 将文档块列表转换为文本列表
        // 记录开始时间
        long start = System.currentTimeMillis();    // 记录当前时间，用于计算处理耗时

        // 使用异步方式调用嵌入模型处理文本
        return Mono.fromCallable(() -> this.embeddingModel.embed(texts))    // 创建Mono对象，调用嵌入模型处理文本
                // 指定在弹性调度线程池上执行
                .subscribeOn(Schedulers.boundedElastic())    // 指定在弹性线程池上执行该操作
                // 处理嵌入结果
                .map(vectors -> {    // 处理嵌入模型返回的向量结果
                    // 计算耗时
                    long elapsed = System.currentTimeMillis() - start;    // 计算从开始到现在的耗时
                    // 检查向量结果是否有效
                    if (vectors == null || vectors.size() != batch.size()) {    // 检查向量结果是否为空或大小不匹配
                        // 记录错误日志
                        log.error("gDoc [{}] embed batch {} size mismatch. expected={}, actual={}, elapsed={}ms",    // 记录错误日志
                                globalDoc.getId(), batchNo, batch.size(), vectors == null ? 0 : vectors.size(), elapsed);
                        // 返回失败的批次结果
                        return EmbeddedBatch.failed(batchNo, batch);    // 返回失败的批次结果
                    }

                    // 创建嵌入项目列表
                    List<EmbeddedItem> embeddedItems = new ArrayList<>(batch.size());    // 创建与批次大小相同的嵌入项目列表
                    // 遍历每个文档块及其对应的向量
                    for (int i = 0; i < batch.size(); i++) {    // 遍历批次中的每个文档块
                        ChunkItem item = batch.get(i);    // 获取当前文档块
                        float[] vector = vectors.get(i);
                        // 检查向量是否有效
                        if (vector == null || vector.length == 0) {
                            // 记录错误日志
                            log.error("gDoc [{}] embed batch {} empty vector. chunkId={}", globalDoc.getId(), batchNo, item.chunkId());
                            // 返回失败的批次结果
                            return EmbeddedBatch.failed(batchNo, batch);
                        }
                        // 创建并添加嵌入项目
                        embeddedItems.add(new EmbeddedItem(item, vector));
                    }

                    // 获取向量的维度
                    int dim = embeddedItems.getFirst().vector().length;
                    // 记录成功日志
                    log.info("gDoc [{}] embed batch {} done. size={}, dim={}, elapsed={}ms",
                            globalDoc.getId(), batchNo, embeddedItems.size(), dim, elapsed);
                    // 返回成功的批次结果
                    return EmbeddedBatch.success(batchNo, embeddedItems);
                })
                // 添加自定义重试机制
                .retryWhen(buildRetry("embed", globalDoc, batchNo, batch, retryCounter))
                // 网络错误重试
                .retryWhen(buildEmbeddingNetworkRetry(globalDoc, batchNo, batch, retryCounter))
                .onErrorResume(ex -> {
                    log.error("gDoc [{}] embed batch {} failed after retries. size={}, reason={}",
                            globalDoc.getId(), batchNo, batch.size(), ex.toString());
                    return Mono.just(EmbeddedBatch.failed(batchNo, batch));
                });
    }

    /**
     * 批量插入或更新向量数据到Qdrant数据库
     *
     * @param globalDoc    全局文档对象，用于标识所属文档
     * @param batchNo      批次编号，用于跟踪处理进度
     * @param batch        包含嵌入向量的批次数据
     * @param retryCounter 重试计数器，记录当前重试次数
     * @return 返回UpsertOutcome的Mono对象，表示操作结果
     */
    private Mono<UpsertOutcome> upsertBatch(GlobalDocumentDO globalDoc, int batchNo, EmbeddedBatch batch, AtomicInteger retryCounter) {
        // 检查批次是否成功，如果失败则直接返回失败结果
        if (!batch.success()) {
            return Mono.just(UpsertOutcome.failed(batchNo, batch.failedChunkIds()));
        }
        List<EmbeddedItem> items = batch.items();
        int dim = items.getFirst().vector().length;
        long start = System.currentTimeMillis();

        return Mono.fromRunnable(() -> {
                    // 确保集合存在，如果不存在则创建
                    ensureCollection(dim);
                    // 将嵌入项目转换为Qdrant点格式
                    List<QdrantHttpClient.Point> points = items.stream()
                            .map(item -> new QdrantHttpClient.Point(
                                    item.item().chunkId(),
                                    item.vector(),
                                    item.item().payload()
                            ))
                            .toList();
                    try {
                        // 执行批量插入操作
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
                    // 构建失败ID列表并记录错误日志
                    List<String> failedIds = items.stream().map(it -> it.item().chunkId()).toList();
                    log.error("gDoc [{}] upsert batch {} failed after retries. size={}, reason={}",
                            globalDoc.getId(), batchNo, items.size(), ex.toString());
                    return Mono.just(UpsertOutcome.failed(batchNo, failedIds));
                });
    }

    /**
     * 确保Qdrant集合存在，如果不存在则创建它
     *
     * @param dim 向量维度，用于创建集合时指定向量的维度大小
     */
    private void ensureCollection(int dim) {
        // 检查集合是否已经确保存在，如果是则直接返回
        if (this.collectionEnsured.get()) {
            return;
        }
        synchronized (this.collectionEnsured) {
            // 双重检查，防止并发情况下重复创建集合
            if (this.collectionEnsured.get()) {
                return;
            }
            try {
                // 调用HTTP客户端确保集合存在
                this.qdrantHttpClient.ensureCollectionExists(this.collectionName, dim);
                this.collectionEnsured.set(true);
            } catch (IOException | InterruptedException ex) {
                throw new IllegalStateException("ensure qdrant collection failed: " + this.collectionName, ex);
            }
        }
    }

    /**
     * 构建重试配置，用于处理操作失败时的重试逻辑
     *
     * @param stage        阶段名称，标识当前重试所处的处理阶段
     * @param globalDoc    全局文档对象，用于标识所属文档
     * @param batchNo      批次编号，用于跟踪处理进度
     * @param batch        当前批次数据列表
     * @param retryCounter 重试计数器，记录当前重试次数
     * @return 返回Retry对象，用于配置重试行为
     */
    private Retry buildRetry(String stage, GlobalDocumentDO globalDoc, int batchNo, List<?> batch, AtomicInteger retryCounter) {
        // 配置退避策略、最大重试次数和抖动，并过滤可重试的异常类型
        return Retry.backoff(this.retryMaxAttempts, Duration.ofMillis(this.retryFirstBackoffMs))
                .maxBackoff(Duration.ofMillis(this.retryMaxBackoffMs))
                .jitter(0.5d)
                .filter(this::isRetryable)
                .doBeforeRetry(signal -> {
                    // 更新重试计数并在每次重试前记录警告日志
                    int count = retryCounter.incrementAndGet();
                    log.warn("gDoc [{}] {} batch {} retrying. attempt={}, size={}, reason={}",
                            globalDoc.getId(),
                            stage,
                            batchNo,
                            signal.totalRetries() + 1,
                            batch == null ? 0 : batch.size(),
                            signal.failure().toString());
                    if (count % 20 == 0) {
                        // 每20次重试记录一次累积重试警告
                        log.warn("gDoc [{}] {} retries accumulated: {}", globalDoc.getId(), stage, count);
                    }
                });
    }

    /**
     * 构建嵌入网络重试配置，专门用于处理嵌入向量时的网络故障重试
     *
     * @param globalDoc    全局文档对象，用于标识所属文档
     * @param batchNo      批次编号，用于跟踪处理进度
     * @param batch        当前批次数据列表
     * @param retryCounter 重试计数器，记录当前重试次数
     * @return 返回Retry对象，用于配置网络重试行为
     */
    private Retry buildEmbeddingNetworkRetry(GlobalDocumentDO globalDoc, int batchNo, List<?> batch, AtomicInteger retryCounter) {
        // 配置退避策略、最大重试次数和抖动，并使用专门的网络重试过滤器
        return Retry.backoff(this.retryMaxAttempts, Duration.ofMillis(this.retryFirstBackoffMs))
                .maxBackoff(Duration.ofMillis(this.retryMaxBackoffMs))
                .jitter(0.5d)
                .filter(this::isEmbeddingRetryable)
                .doBeforeRetry(signal -> {
                    // 更新重试计数并在每次重试前记录网络重试警告日志
                    int count = retryCounter.incrementAndGet();
                    log.warn("gDoc [{}] embed batch {} network retry. attempt={}, size={}, reason={}",
                            globalDoc.getId(),
                            batchNo,
                            signal.totalRetries() + 1,
                            batch == null ? 0 : batch.size(),
                            signal.failure().toString());
                    if (count % 20 == 0) {
                        // 每20次重试记录一次累积网络重试警告
                        log.warn("gDoc [{}] embed network retries accumulated: {}", globalDoc.getId(), count);
                    }
                });
    }

    /**
     * 判断异常是否可以重试，检查异常类型和HTTP状态码来确定是否值得重试
     *
     * @param throwable 需要判断的异常对象
     * @return 返回布尔值，true表示该异常可以重试，false表示不应重试
     */
    private boolean isRetryable(Throwable throwable) {
        // 检查是否存在HTTP状态码异常，并判断是否为可重试的状态码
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

        // 遍历异常链以查找包装的IO失败中的状态码
        Throwable current = throwable;
        while (current != null) {
            Integer statusCode = extractStatusCode(current.getMessage());
            if (statusCode != null) {
                return statusCode == 429 || statusCode == 503 || statusCode == 504 || statusCode >= 500;
            }
            current = current.getCause();
        }

        // 检查异常消息中是否包含特定的可重试错误模式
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

    /**
     * 判断嵌入操作的异常是否可以重试，专门用于处理嵌入向量时的网络异常
     *
     * @param throwable 需要判断的异常对象
     * @return 返回布尔值，true表示该异常可以重试，false表示不应重试
     */
    private boolean isEmbeddingRetryable(Throwable throwable) {
        // 检查是否为资源访问异常，这种异常通常是可以重试的
        if (throwable instanceof ResourceAccessException) {
            return true;
        }
        String msg = findMessageInChain(throwable);
        if (msg == null) {
            return false;
        }
        // 检查异常消息中是否包含特定的网络错误模式
        return msg.contains("RST_STREAM")
                || msg.contains("Protocol error")
                || msg.contains("protocol error")
                || msg.contains("timeout")
                || msg.contains("Timeout")
                || msg.contains("Connection reset")
                || msg.contains("connection reset");
    }

    /**
     * 在异常链中查找HTTP状态码异常
     *
     * @param throwable 待检查的异常对象
     * @return 返回找到的HttpStatusCodeException，如果未找到则返回null
     */
    private HttpStatusCodeException findHttpStatusCodeException(Throwable throwable) {
        // 遍历异常链，查找HTTP状态码异常
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof HttpStatusCodeException httpStatusCodeException) {
                return httpStatusCodeException;
            }
            current = current.getCause();
        }
        return null;
    }

    /**
     * 在异常链中查找非空消息
     *
     * @param throwable 待检查的异常对象
     * @return 返回找到的第一个非空消息，如果未找到则返回null
     */
    private String findMessageInChain(Throwable throwable) {
        // 遍历异常链，查找包含有效消息的异常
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

    /**
     * 汇总索引操作的结果统计信息
     *
     * @param total         总共处理的项目数量
     * @param start         开始时间戳，用于计算耗时
     * @param embedRetries  嵌入重试次数
     * @param upsertRetries 插入/更新重试次数
     * @param outcomes      操作结果列表
     * @return 返回汇总后的IndexResult对象
     */
    private IndexResult summarize(int total, long start, int embedRetries, int upsertRetries, List<UpsertOutcome> outcomes) {
        int success = 0;
        List<String> failedIds = new ArrayList<>();
        // 遍历结果列表，统计成功数量和失败ID
        for (UpsertOutcome outcome : outcomes) {
            success += outcome.successCount();
            failedIds.addAll(outcome.failedChunkIds());
        }
        // 过滤掉空值并去重失败ID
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
