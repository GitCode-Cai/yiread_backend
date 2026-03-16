package com.yiread.biz.document.biz;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.YiReadException;
import com.yiread.biz.conversation.biz.PromptUtils;
import com.yiread.biz.conversation.domain.PromptType;
import com.yiread.biz.document.dao.GlobalDocumentDAO;
import com.yiread.biz.document.dao.UserDocumentDAO;
import com.yiread.biz.document.domain.DocumentStatus;
import com.yiread.biz.document.domain.GlobalDocumentDO;
import com.yiread.biz.document.domain.UserDocumentDO;
import com.yiread.biz.document.infra.DocumentParseWorkerIdProvider;
import com.yiread.infra.ai.AiOutput;
import com.yiread.infra.ai.AiProxy;
import com.yiread.infra.ai.LlmType;
import com.yiread.infra.pdf2html.Pdf2HtmlProxy;
import com.yiread.infra.storage.StorageProxy;
import lombok.extern.slf4j.Slf4j;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline;
import org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Component
public class DocumentManager {
    private static final ExecutorService PARSE_GLOBAL_DOCUMENT_THREAD_POOL = Executors.newFixedThreadPool(32);
    private static final String DEFAULT_DOCUMENT_COVER_URL = "https://yiread.lon1.cdn.digitaloceanspaces.com/etc/default_doc_cover.gif";
    private static final String DIR_DOC = "documents";
    private static final String DIR_COVER = "covers";
    private static final String WORK_DIR = System.getProperty("user.dir");
    private static final Path TMP_DIR_PATH = Path.of(WORK_DIR + "/tmp").toAbsolutePath();
    // 触发 fallback 目录条目数
    private static final int FAST_SUMMARY_MIN_OUTLINE_ITEMS = 3;
    // 最多收集目录条目数
    private static final int FAST_SUMMARY_MAX_OUTLINE_ITEMS = 80;
    // 目录标题标准化后单条最多字数
    private static final int FAST_SUMMARY_MAX_LINE_LENGTH = 80;
    // 最终传给摘要模型的输入总长度上限
    private static final int FAST_SUMMARY_MAX_OUTLINE_CHARS = 4000;
    // fallback 模式下，最多收集的页面数
    private static final int FAST_SUMMARY_FALLBACK_SAMPLE_PAGES = 20;
    // fallback 模式下，每段文本最小长度
    private static final int FAST_SUMMARY_FALLBACK_MIN_PARAGRAPH_CHARS = 30;
    // fallback 模式下，每段文本最大长度
    private static final int FAST_SUMMARY_FALLBACK_MAX_PARAGRAPH_CHARS = 200;
    // 封面渲染参数
    private static final float COVER_TARGET_WIDTH_PX = 200f;
    private static final float COVER_MAX_DPI = 300f;
    private static final int COVER_SCAN_MAX_PAGES = 3;
    private static final int COVER_WHITE_THRESHOLD = 245;
    private static final double COVER_MIN_NON_WHITE_RATIO = 0.002d;
    // 去掉目录标题末尾页码
    private static final Pattern OUTLINE_TRAILING_PAGE_PATTERN = Pattern.compile("\\s*\\.{0,3}\\s*\\d{1,4}\\s*$");
    // 去掉目录标题前导编号
    private static final Pattern OUTLINE_LEADING_NUMBER_PATTERN = Pattern.compile("^\\s*\\d+(\\.\\d+)*\\s+");

    private final GlobalDocumentDAO globalDocumentDAO;
    private final UserDocumentDAO userDocumentDAO;
    private final StorageProxy storageProxy;
    private final AiProxy aiProxy;
    private final VectorStore vectorStore;
    private final FastVectorIndexer fastVectorIndexer;
    private final PdfParagraphService pdfParagraphService;
    private final Pdf2HtmlProxy pdf2HtmlProxy;
    private final DocumentParseWorkerIdProvider workerIdProvider;
    private final ZoneId appTimeZone;

    @Value("${doc.parse.retry.interval-minutes:10}")
    private int parseRetryIntervalMinutes;
    @Value("${doc.parse.failed.user-doc-retain-hours:24}")
    private int parseFailedUserDocRetainHours;

    public DocumentManager(GlobalDocumentDAO globalDocumentDAO, UserDocumentDAO userDocumentDAO, StorageProxy storageProxy, AiProxy aiProxy, VectorStore vectorStore, FastVectorIndexer fastVectorIndexer, PdfParagraphService pdfParagraphService, Pdf2HtmlProxy pdf2HtmlProxy, DocumentParseWorkerIdProvider workerIdProvider, @Value("${app.timezone}") ZoneId appTimeZone) {
        this.globalDocumentDAO = globalDocumentDAO;
        this.userDocumentDAO = userDocumentDAO;
        this.storageProxy = storageProxy;
        this.aiProxy = aiProxy;
        this.vectorStore = vectorStore;
        this.fastVectorIndexer = fastVectorIndexer;
        this.pdfParagraphService = pdfParagraphService;
        this.pdf2HtmlProxy = pdf2HtmlProxy;
        this.workerIdProvider = workerIdProvider;
        this.appTimeZone = appTimeZone;
    }

    public void checkUserDocumentBelongsToUser(String userId, long userDocId) {
        this.getUserDocumentOrThrow(userId, userDocId);
    }

    public UserDocumentDO getUserDocumentOrThrow(String userId, long userDocId) {
        UserDocumentDO userDocumentDO = this.userDocumentDAO.findById(userDocId).orElseThrow(() -> new YiReadException(ErrCodes.USER_DOCUMENT_NOT_FOUND, userDocId));
        if (!userDocumentDO.getUserId().equals(userId)) {
            throw new YiReadException(ErrCodes.USER_DOCUMENT_UID_MISMATCH, userDocId, userId, userDocumentDO.getUserId());
        }
        return userDocumentDO;
    }

    public List<UserDocumentDO> listUserDocsByUserId(String userId) {
        return this.userDocumentDAO.findAllByUserIdAndStatusNotOrderByTimeCreatedDesc(userId, DocumentStatus.DELETED.intValue());
    }

    /**
     * 根据 UserDocument 获取原始 PDF 的直接访问 URL（供 EmbedPDF 客户端渲染使用）
     */
    public String getPdfUrlByUserDoc(UserDocumentDO userDoc) {
        GlobalDocumentDO globalDoc = this.globalDocumentDAO.findById(userDoc.getGlobalDocId()).orElse(null);
        if (globalDoc == null || globalDoc.getHash() == null) return null;
        String storagePath = DIR_DOC + "/" + globalDoc.getHash() + ".pdf";
        return this.storageProxy.buildFileDownloadUrl(storagePath);
    }

    public GlobalDocumentDO getGlobalDocumentOrThrow(String userId, long userDocId) {
        UserDocumentDO userDoc = this.getUserDocumentOrThrow(userId, userDocId);
        long globalDocId = userDoc.getGlobalDocId();
        GlobalDocumentDO globalDoc = this.globalDocumentDAO.findById(globalDocId).orElse(null);
        if (globalDoc == null) {
            throw new YiReadException(ErrCodes.GLOBAL_DOCUMENT_NOT_FOUND, globalDocId);
        }
        return globalDoc;
    }

    public StartResult startUploadGlobalDocument(String userId, String pdfHash, String title) {
        // 判断文件是否上传过
        GlobalDocumentDO globalDoc = this.globalDocumentDAO.findByHash(pdfHash).orElse(null);
        boolean transferRequired = globalDoc == null;
        long globalDocId = globalDoc == null ? 0 : globalDoc.getId();
        String uploadUrl;

        // 创建全局文档
        if (transferRequired) {
            String path = DIR_DOC + "/" + pdfHash + ".pdf";
            globalDoc = new GlobalDocumentDO();
            globalDoc.setStatus(DocumentStatus.UPLOADING.intValue());
            globalDoc.setHash(pdfHash);
            globalDoc.setDocUrl("");
            globalDoc.setCoverUrl(DEFAULT_DOCUMENT_COVER_URL);
            globalDoc.setSummary("");
            globalDoc.setUploadUserId(userId);
            this.globalDocumentDAO.save(globalDoc);
            globalDocId = globalDoc.getId();

            uploadUrl = this.storageProxy.buildFileUploadUrl(path);
        } else {
            uploadUrl = null;
        }

        // 创建用户文档
        UserDocumentDO userDoc = this.userDocumentDAO.findByUserIdAndGlobalDocId(userId, globalDocId).orElse(null);
        if (userDoc != null) {
            // 用户上传过这篇文档，直接幂等掉
            return new StartResult(transferRequired, userDoc.getId(), uploadUrl);
        }

        // 创建一条userDocument 记录
        userDoc = new UserDocumentDO();
        userDoc.setStatus(globalDoc.getStatus());
        userDoc.setUserId(userId);
        userDoc.setGlobalDocId(globalDocId);
        userDoc.setTitle(title);
        userDoc.setCoverUrl(globalDoc.getCoverUrl());
        userDoc.setDocUrl(globalDoc.getDocUrl());

        this.userDocumentDAO.save(userDoc);
        return new StartResult(transferRequired, userDoc.getId(), uploadUrl);
    }

    public record StartResult(
            boolean transferRequired,
            long userDocId,
            String uploadUrl
    ) {
    }

    public record CommonDoc(long userDocId, String title, String coverUrl) {}

    /**
     * 查询拥有当前用户指定文档对应全局文档的好友，返回当前用户侧该文档信息。
     */
    public Map<String, CommonDoc> getCommonDocByFriendIds(String selfUserId, long selfUserDocId, List<String> friendIds) {
        if (friendIds == null || friendIds.isEmpty()) {
            return Map.of();
        }

        UserDocumentDO selfDoc = this.getUserDocumentOrThrow(selfUserId, selfUserDocId);
        List<UserDocumentDO> friendDocs = this.userDocumentDAO.findAllByGlobalDocIdAndUserIdInAndStatusNot(
                selfDoc.getGlobalDocId(), friendIds, DocumentStatus.DELETED.intValue());

        Map<String, CommonDoc> result = new HashMap<>();
        CommonDoc commonDoc = new CommonDoc(selfDoc.getId(), selfDoc.getTitle(), selfDoc.getCoverUrl());
        for (UserDocumentDO friendDoc : friendDocs) {
            result.putIfAbsent(friendDoc.getUserId(), commonDoc);
        }
        return result;
    }

    /**
     * 批量查询当前用户（selfUserId）与每位好友的共同书籍。
     * 共同书籍定义：双方 UserDocumentDO 的 globalDocId 相同且均非 DELETED。
     * 返回值中的字段取自 selfUserId 侧。
     */
    public Map<String, List<CommonDoc>> getCommonDocsBatch(String selfUserId, List<String> friendIds) {
        if (friendIds == null || friendIds.isEmpty()) {
            return Map.of();
        }

        // 一次 DB 查询拿到所有人的非 DELETED 书籍
        List<String> allIds = new ArrayList<>(friendIds);
        allIds.add(selfUserId);
        List<UserDocumentDO> allDocs = this.userDocumentDAO
                .findAllByUserIdInAndStatusNot(allIds, DocumentStatus.DELETED.intValue());

        // 自己的 globalDocId → UserDocumentDO 映射
        Map<Long, UserDocumentDO> selfDocsByGlobalId = allDocs.stream()
                .filter(d -> d.getUserId().equals(selfUserId))
                .collect(Collectors.toMap(UserDocumentDO::getGlobalDocId, d -> d));

        // 好友的 globalDocId 集合（按好友分组）
        Map<String, Set<Long>> friendGlobalIds = new HashMap<>();
        for (UserDocumentDO doc : allDocs) {
            if (!doc.getUserId().equals(selfUserId)) {
                friendGlobalIds.computeIfAbsent(doc.getUserId(), k -> new HashSet<>())
                        .add(doc.getGlobalDocId());
            }
        }

        // 求交集，取自己侧的书籍数据
        Map<String, List<CommonDoc>> result = new HashMap<>();
        for (String friendId : friendIds) {
            Set<Long> gids = friendGlobalIds.getOrDefault(friendId, Set.of());
            List<CommonDoc> common = gids.stream()
                    .filter(selfDocsByGlobalId::containsKey)
                    .map(gid -> {
                        UserDocumentDO d = selfDocsByGlobalId.get(gid);
                        return new CommonDoc(d.getId(), d.getTitle(), d.getCoverUrl());
                    })
                    .toList();
            result.put(friendId, common);
        }
        return result;
    }

    public void endUploadGlobalDocument(String userId, String pdfHash) {
        GlobalDocumentDO globalDoc = this.globalDocumentDAO.findByHash(pdfHash).orElse(null);
        if (globalDoc == null) {
            throw new YiReadException(ErrCodes.GLOBAL_DOCUMENT_NOT_FOUND, pdfHash);
        }
        if (!Objects.equals(globalDoc.getUploadUserId(), userId)) {
            throw new YiReadException(ErrCodes.GLOBAL_DOCUMENT_UID_MISMATCH, pdfHash, userId, globalDoc.getUploadUserId());
        }

        String storagePath = DIR_DOC + "/" + globalDoc.getHash() + ".pdf";
        this.storageProxy.setFileToPublicRead(storagePath);
        log.info("mark gDoc to 'public-read' done. [{}]({})", globalDoc.getId(), globalDoc.getHash());

        globalDoc.setStatus(DocumentStatus.PARSING.intValue());
        this.globalDocumentDAO.save(globalDoc);

        this.userDocumentDAO.updateAllStatusByGlobalDocId(globalDoc.getId(), DocumentStatus.PARSING.intValue());

        PARSE_GLOBAL_DOCUMENT_THREAD_POOL.submit(() -> this.parseGlobalDocumentWithRetry(globalDoc.getId()));
    }

    @Transactional
    public void cancelUploadGlobalDocument(String userId, long userDocId) {
        UserDocumentDO userDoc = this.getUserDocumentOrThrow(userId, userDocId);
        GlobalDocumentDO globalDoc = this.globalDocumentDAO.findById(userDoc.getGlobalDocId()).orElse(null);
        if (globalDoc == null) {
            throw new YiReadException(ErrCodes.GLOBAL_DOCUMENT_NOT_FOUND, userDoc.getGlobalDocId());
        }
        if (!Objects.equals(globalDoc.getUploadUserId(), userId)) {
            throw new YiReadException(ErrCodes.GLOBAL_DOCUMENT_UID_MISMATCH, globalDoc.getHash(), userId, globalDoc.getUploadUserId());
        }
        if (globalDoc.getStatus() != DocumentStatus.UPLOADING.intValue()) {
            throw new YiReadException(ErrCodes.GLOBAL_DOCUMENT_NOT_READY, globalDoc.getHash(), globalDoc.getStatus());
        }

        this.userDocumentDAO.deleteAllByGlobalDocId(globalDoc.getId());
        this.globalDocumentDAO.deleteById(globalDoc.getId());
    }

    public void renameUserDocument(String userId, long docId, String newTitle) {
        UserDocumentDO userDocumentDO = this.getUserDocumentOrThrow(userId, docId);
        userDocumentDO.setTitle(newTitle);
        this.userDocumentDAO.save(userDocumentDO);
    }

    public void deleteUserDocument(String userId, long docId) {
        UserDocumentDO userDoc = this.getUserDocumentOrThrow(userId, docId);
        userDoc.setStatus(DocumentStatus.DELETED.intValue());
        userDoc.setGlobalDocId(userDoc.getGlobalDocId() + -System.currentTimeMillis() / 1000 * 100000);
        this.userDocumentDAO.save(userDoc);
    }

    /**
     * 解析文档前落库本次解析操作
     *
     * @param globalDocId 全局文档ID
     */
    public void parseGlobalDocumentWithRetry(long globalDocId) {
        // 校验
        GlobalDocumentDO globalDoc = this.globalDocumentDAO.findById(globalDocId).orElse(null);
        if (globalDoc == null) {
            return;
        }
        if (globalDoc.getStatus() != DocumentStatus.PARSING.intValue()) {
            return;
        }

        // 上锁,确保只有一个线程在解析这个文档
        Instant now = Instant.now();
        String workerId = this.workerIdProvider.workerId();
        int locked = this.globalDocumentDAO.lockForParse(
                globalDoc.getId(),
                DocumentStatus.PARSING.intValue(),
                now,
                now,
                workerId);
        if (locked <= 0) {
            return;
        }

        // 落库本次解析操作
        Integer retryCount = globalDoc.getParseRetryCount();
        int nextRetry = retryCount == null ? 1 : retryCount + 1;
        globalDoc.setParseRetryCount(nextRetry);
        globalDoc.setLastParseAt(now);
        globalDoc.setLastParseError(null);
        globalDoc.setParseWorkerId(workerId);
        this.globalDocumentDAO.save(globalDoc);

        try {
            this.parseGlobalDocumentInternal(globalDoc);
        } catch (Exception ex) {
            // 解析失败触发失败重试
            this.handleParseFailure(globalDoc.getId(), ex);
        }
    }

    /**
     * 解析文档
     *
     * @param globalDoc 全局文档
     */
    private void parseGlobalDocumentInternal(GlobalDocumentDO globalDoc) {
        // 记录整个处理流程的开始时间（end-start 的 start）
        long parseStartTime = System.currentTimeMillis();
        log.info("gDoc [{}]({}) parseGlobalDocument started", globalDoc.getId(), globalDoc.getHash());

        // 将 storage 里面的 pdf 下载到本地
        String filePathBody = TMP_DIR_PATH + "/" + globalDoc.getHash();
        Path pdfFilePath = this.downloadPdf(globalDoc, filePathBody);


        // 加载到内存
        try (var executor = Executors.newFixedThreadPool(4)
        ) {

            // 启动并发处理
            var futures = executor.invokeAll(List.of(
                    // () -> this.saveHtml(globalDoc, pdfFilePath),
                    () -> this.saveCover(globalDoc, pdfFilePath),
                    () -> this.saveSummary(globalDoc, pdfFilePath),
                    () -> this.saveRAG(globalDoc, pdfFilePath),
                    () -> this.saveParagraphs(globalDoc, pdfFilePath)
            ));
            for (var future : futures) {
                future.get();
            }
        } catch (Exception ex) {
            throw new YiReadException(ErrCodes.GLOBAL_DOCUMENT_PARSE_FAIL, globalDoc.getId(), ex.getMessage(), ex);
        }

        // 处理完毕，落库
        globalDoc.setStatus(DocumentStatus.NORMAL.intValue());
        globalDoc.setParseWorkerId(null);
        this.globalDocumentDAO.save(globalDoc);

        // 应用到所有 UserDocument 上
        this.userDocumentDAO.updateAllStatusByGlobalDocId(globalDoc.getId(), DocumentStatus.NORMAL.intValue());
        this.userDocumentDAO.updateAllParsedDataByGlobalDocId(globalDoc.getId(), globalDoc.getDocUrl(), globalDoc.getCoverUrl());

        // 记录整个处理流程的总耗时（end-start 的 end）
        long parseTotalElapsedMs = System.currentTimeMillis() - parseStartTime;
        log.info("Global document [{}]({}) parsing completed. Total time={}ms", globalDoc.getId(), globalDoc.getHash(), parseTotalElapsedMs);
    }

    /**
     * 处理解析失败
     *
     * @param globalDocId 全局文档ID
     * @param ex          异常
     */
    private void handleParseFailure(long globalDocId, Exception ex) {
        GlobalDocumentDO globalDoc = this.globalDocumentDAO.findById(globalDocId).orElse(null);
        if (globalDoc == null) {
            return;
        }
        String errorMsg = this.truncateErrorMessage(ex);
        globalDoc.setLastParseError(errorMsg);
        globalDoc.setLastParseAt(Instant.now());
        globalDoc.setParseWorkerId(null);

        // 重试超过三次则失败
        Integer retryCount = globalDoc.getParseRetryCount();
        int count = retryCount == null ? 0 : retryCount;
        if (count >= 3) {
            // 文档转为PARSE_FAILED状态
            globalDoc.setStatus(DocumentStatus.PARSE_FAILED.intValue());
            this.globalDocumentDAO.save(globalDoc);
            this.userDocumentDAO.updateAllStatusByGlobalDocId(globalDocId, DocumentStatus.PARSE_FAILED.intValue());

            // 清理向量数据库
            try {
                this.vectorStore.delete("gdoc_id == " + globalDocId);
            } catch (Exception cleanupEx) {
                log.error("全局文档 [{}] 向量数据清理失败", globalDocId, cleanupEx);
            }

            // 删除全局文档
            this.globalDocumentDAO.deleteById(globalDocId);
            log.error("全局文档 [{}] 解析失败，经过多次重试后已删除该文档记录。", globalDocId, ex);
            return;
        }

        this.globalDocumentDAO.save(globalDoc);
        log.error("全局文档 [{}] 解析失败，重试次数：{}", globalDocId, count, ex);
    }

    /**
     * 截断异常消息(数据库字段就1024varchar)
     *
     * @param ex 异常
     * @return 截断后的异常消息
     */
    private String truncateErrorMessage(Exception ex) {
        String message = ex.getMessage();
        if (message == null || message.isBlank()) {
            message = ex.getClass().getSimpleName();
        }
        int maxLen = 1024;
        if (message.length() <= maxLen) {
            return message;
        }
        return message.substring(0, maxLen);
    }

    /**
     * 重试所有被标记为解析中的文档
     */
    public void retryStuckParsingDocuments() {
        // 根据状态和时间获取需要重解析的文档
        LocalDateTime now = LocalDateTime.now();
        Instant minBefore = now.minusMinutes(this.parseRetryIntervalMinutes).atZone(this.appTimeZone).toInstant();
        List<GlobalDocumentDO> candidates = this.globalDocumentDAO.findParseRetryCandidates(
                DocumentStatus.PARSING.intValue(),
                minBefore,
                minBefore);

        for (GlobalDocumentDO candidate : candidates) {
            // 判断是否超过重试次数
            Integer retryCount = candidate.getParseRetryCount();
            if (retryCount != null && retryCount >= 3) {
                this.handleParseFailure(candidate.getId(), new RuntimeException("解析重试次数已超限"));
                continue;
            }
            // 没有解析时间也没有修改时间的文档不处理
            Instant lastAt = candidate.getLastParseAt() == null ? candidate.getTimeModified() : candidate.getLastParseAt();
            if (lastAt == null) {
                continue;
            }
            // 最近处理过的文档，则跳过此次处理
            if (lastAt.isAfter(minBefore)) {
                continue;
            }
            // 超时任务，释放锁并重试
            candidate.setLastParseError("解析超时，触发重试");
            candidate.setLastParseAt(now.atZone(this.appTimeZone).toInstant());
            candidate.setParseWorkerId(null);
            this.globalDocumentDAO.save(candidate);

            PARSE_GLOBAL_DOCUMENT_THREAD_POOL.submit(() -> this.parseGlobalDocumentWithRetry(candidate.getId()));
        }
    }

    /**
     * 清理所有解析失败的用户文档
     */
    public int cleanupFailedUserDocuments() {
        Instant before = LocalDateTime.now().minusHours(this.parseFailedUserDocRetainHours).atZone(this.appTimeZone).toInstant();
        return this.userDocumentDAO.deleteAllByStatusAndTimeModifiedBefore(DocumentStatus.PARSE_FAILED.intValue(), before);
    }

    /**
     * 清理长时间卡在上传中的全局文档及其关联用户文档
     */
    public int cleanupStuckUploadingGlobalDocuments() {
        Instant before = LocalDateTime.now().minusHours(this.parseRetryIntervalMinutes).atZone(this.appTimeZone).toInstant();
        List<GlobalDocumentDO> candidates = this.globalDocumentDAO.findAllByStatusAndTimeModifiedBefore(
                DocumentStatus.UPLOADING.intValue(), before);
        int cleaned = 0;

        for (GlobalDocumentDO candidate : candidates) {
            this.userDocumentDAO.deleteAllByGlobalDocId(candidate.getId());
            this.globalDocumentDAO.deleteById(candidate.getId());
            cleaned++;
        }
        return cleaned;
    }

    private Path downloadPdf(GlobalDocumentDO globalDoc, String filePathBody) {
        String storagePath = DIR_DOC + "/" + globalDoc.getHash() + ".pdf";
        String downloadUrl = this.storageProxy.buildFileDownloadUrl(storagePath);

        log.info("gDoc [{}]({}) downloading from {}...", globalDoc.getId(), globalDoc.getHash(), downloadUrl);

        Path pdfFilePath;
        try (InputStream is = this.storageProxy.downloadFile(downloadUrl)) {
            pdfFilePath = Path.of(filePathBody + ".pdf");
            Files.copy(is, pdfFilePath, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception ex) {
            throw new YiReadException(ErrCodes.GLOBAL_DOCUMENT_DOWNLOAD_FAIL, globalDoc.getId(), ex);
        }
        log.info("gDoc [{}]({}) downloaded to {}", globalDoc.getId(), globalDoc.getHash(), pdfFilePath);

        return pdfFilePath;
    }

    private Void saveHtml(GlobalDocumentDO globalDoc, Path pdfFilePath) {
        log.info("gDoc [{}]({}) converting to html...", globalDoc.getId(), globalDoc.getHash());
        long t = System.currentTimeMillis();
        String storageDir = DIR_DOC + "/" + globalDoc.getHash();
        String downloadDir = this.storageProxy.buildFileDownloadUrl(storageDir);

        // 转 html
        Map<String, byte[]> htmlFiles;
        try {
            byte[] pdfBytes = Files.readAllBytes(pdfFilePath);
            log.info("gDoc [{}]({}) convert to html: load done, {}ms", globalDoc.getId(), globalDoc.getHash(), System.currentTimeMillis() - t);
            htmlFiles = this.pdf2HtmlProxy.convert(downloadDir + "/", pdfBytes);
        } catch (Exception ex) {
            log.error("gDoc [{}]({}) convert to html fail.", globalDoc.getId(), globalDoc.getHash(), ex);
            throw new YiReadException(ErrCodes.GLOBAL_DOCUMENT_PARSE_FAIL, globalDoc.getId(), ex.getMessage(), ex);
        }

        // html 上传
        log.info("gDoc [{}]({}) html converted, uploading...", globalDoc.getId(), globalDoc.getHash());
        long t2 = System.currentTimeMillis();
        for (var entry : htmlFiles.entrySet()) {
            String fileName = entry.getKey();
            byte[] fileBytes = entry.getValue();

            String storagePath = storageDir + "/" + fileName;
            log.info("gDoc [{}]({}) uploading... {}", globalDoc.getId(), globalDoc.getHash(), storagePath);
            this.storageProxy.uploadFile(storagePath, fileBytes, this.probeContentType(fileName));
        }

        globalDoc.setDocUrl(this.storageProxy.buildFileDownloadUrl(storageDir + "/index.html"));
        log.info("gDoc [{}]({}) converting to html done. convert: {}ms, upload: {}ms", globalDoc.getId(), globalDoc.getHash(), t2 - t, System.currentTimeMillis() - t2);
        return null;
    }

    private String probeContentType(String fileName) {
        if (fileName.endsWith(".js")) {
            return "application/javascript";
        }
        if (fileName.endsWith(".css")) {
            return "text/css";
        }
        if (fileName.endsWith(".png")) {
            return "image/png";
        }
        return "text/html";
    }

    private Void saveCover(GlobalDocumentDO globalDoc, Path pdfFilePath) throws IOException {
        log.info("gDoc [{}]({}) cover extracting...", globalDoc.getId(), globalDoc.getHash());
        long t = System.currentTimeMillis();

        try (PDDocument document = Loader.loadPDF(pdfFilePath.toFile());
             ByteArrayOutputStream os = new ByteArrayOutputStream()) {
            int totalPages = document.getNumberOfPages();
            if (totalPages <= 0) {
                log.warn("gDoc [{}]({}) cover skipped, pdf has no pages.", globalDoc.getId(), globalDoc.getHash());
                return null;
            }

            PDFRenderer renderer = new PDFRenderer(document);
            int scanPages = Math.min(totalPages, COVER_SCAN_MAX_PAGES);
            BufferedImage chosen = null;
            int chosenPage = 0;
            float chosenDpi = COVER_MAX_DPI;

            // 优先扫描前几页，跳过纯白/几乎纯白页面
            for (int page = 0; page < scanPages; page++) {
                float widthPoints = document.getPage(page).getMediaBox().getWidth();
                float dpi = this.computeCoverDpi(widthPoints);
                BufferedImage candidate = renderer.renderImageWithDPI(page, dpi, ImageType.RGB);
                if (candidate == null) {
                    continue;
                }
                chosen = candidate;
                chosenPage = page;
                chosenDpi = dpi;
                if (!this.isMostlyBlankImage(candidate)) {
                    break;
                }
            }

            if (chosen == null) {
                log.warn("gDoc [{}]({}) cover skipped, renderer produced no image.", globalDoc.getId(), globalDoc.getHash());
                return null;
            }

            boolean written = ImageIO.write(chosen, "png", os);
            if (!written) {
                throw new YiReadException(ErrCodes.GLOBAL_DOCUMENT_PARSE_FAIL, globalDoc.getId(), "cover image write failed");
            }
            byte[] coverBytes = os.toByteArray();

            String coverStoragePath = DIR_COVER + "/" + globalDoc.getHash() + ".png";
            String coverUrl = this.storageProxy.uploadFile(coverStoragePath, coverBytes, "image/png");
            globalDoc.setCoverUrl(coverUrl);
            log.info("gDoc [{}]({}) cover done. page={}, dpi={}, {}ms", globalDoc.getId(), globalDoc.getHash(), chosenPage + 1, chosenDpi, System.currentTimeMillis() - t);
        }
        return null;
    }

    private float computeCoverDpi(float widthPoints) {
        if (widthPoints <= 0) {
            return COVER_MAX_DPI;
        }
        float widthInches = widthPoints / 72f;
        float widthAtMaxDpi = widthInches * COVER_MAX_DPI;
        if (widthAtMaxDpi < COVER_TARGET_WIDTH_PX) {
            return COVER_MAX_DPI;
        }
        return COVER_TARGET_WIDTH_PX * 72f / widthPoints;
    }

    private boolean isMostlyBlankImage(BufferedImage image) {
        int w = image.getWidth();
        int h = image.getHeight();
        if (w <= 0 || h <= 0) {
            return true;
        }
        int step = Math.max(1, Math.min(w, h) / 300);
        long total = 0;
        long nonWhite = 0;
        for (int y = 0; y < h; y += step) {
            for (int x = 0; x < w; x += step) {
                int rgb = image.getRGB(x, y);
                int r = (rgb >> 16) & 0xFF;
                int g = (rgb >> 8) & 0xFF;
                int b = rgb & 0xFF;
                if (r < COVER_WHITE_THRESHOLD || g < COVER_WHITE_THRESHOLD || b < COVER_WHITE_THRESHOLD) {
                    nonWhite++;
                }
                total++;
            }
        }
        if (total <= 0) {
            return true;
        }
        double nonWhiteRatio = (double) nonWhite / total;
        return nonWhiteRatio < COVER_MIN_NON_WHITE_RATIO;
    }

    private Void saveSummary(GlobalDocumentDO globalDoc, Path pdfFilePath) throws IOException {
        log.info("gDoc [{}]({}) summarying...", globalDoc.getId(), globalDoc.getHash());
        long t = System.currentTimeMillis();
        String summaryInput;
        try (PDDocument document = Loader.loadPDF(pdfFilePath.toFile())) {
            summaryInput = buildSummaryOutline(document);
        }
        if (summaryInput.isBlank()) {
            log.warn("gDoc [{}]({}) summary fail, no text found.", globalDoc.getId(), globalDoc.getHash());
            globalDoc.setSummary("");
            return null;
        }
        String summary = generateSummary(summaryInput);
        log.info("gDoc [{}]({}) summary done. {}ms", globalDoc.getId(), globalDoc.getHash(), System.currentTimeMillis() - t);
        globalDoc.setSummary(summary);
        return null;
    }

    private String generateSummary(String summaryInput) {
        String systemPrompt = PromptUtils.getPrompt(PromptType.SUMMARY);
        SystemMessage systemMessage = new SystemMessage(systemPrompt);
        UserMessage userMessage = new UserMessage(summaryInput);
        AiOutput output = this.aiProxy.callAiAndWait(LlmType.GEMINI_25_FLASH, systemMessage, userMessage);
        return output.text();
    }

    private String buildSummaryOutline(PDDocument document) throws IOException {
        // 从PDF的文档目录中获取根大纲项
        List<String> outline = extractOutlineTitles(document);
        if (outline.size() < FAST_SUMMARY_MIN_OUTLINE_ITEMS) {
            // 没有大纲项，尝试从文档中提取标题
            outline = extractFallbackOutline(document);
        }
        if (outline.isEmpty()) {
            return "";
        }
        String joined = String.join("\n", outline);
        if (joined.length() > FAST_SUMMARY_MAX_OUTLINE_CHARS) {
            return joined.substring(0, FAST_SUMMARY_MAX_OUTLINE_CHARS);
        }
        return joined;
    }

    private List<String> extractOutlineTitles(PDDocument document) {
        PDDocumentOutline outline = document.getDocumentCatalog().getDocumentOutline();
        if (outline == null) {
            return List.of();
        }
        Set<String> titles = new LinkedHashSet<>();
        collectOutlineTitles(outline.getFirstChild(), titles, 0);
        if (titles.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(titles);
    }

    private void collectOutlineTitles(PDOutlineItem item, Set<String> titles, int depth) {
        if (item == null || titles.size() >= FAST_SUMMARY_MAX_OUTLINE_ITEMS || depth > 4) {
            return;
        }
        PDOutlineItem current = item;
        while (current != null && titles.size() < FAST_SUMMARY_MAX_OUTLINE_ITEMS) {
            String normalized = normalizeOutlineTitle(current.getTitle());
            if (!normalized.isBlank()) {
                titles.add(normalized);
            }
            collectOutlineTitles(current.getFirstChild(), titles, depth + 1);
            current = current.getNextSibling();
        }
    }

    private List<String> extractFallbackOutline(PDDocument document) throws IOException {
        int totalPages = document.getNumberOfPages();
        if (totalPages <= 0) {
            return List.of();
        }
        int samplePages = Math.min(totalPages, FAST_SUMMARY_FALLBACK_SAMPLE_PAGES);
        int step = Math.max(1, totalPages / samplePages);
        PDFTextStripper textStripper = new PDFTextStripper();
        textStripper.setSortByPosition(true);

        Set<String> paragraphs = new LinkedHashSet<>();
        for (int page = 1; page <= totalPages && paragraphs.size() < FAST_SUMMARY_MAX_OUTLINE_ITEMS; page += step) {
            textStripper.setStartPage(page);
            textStripper.setEndPage(page);
            String text = textStripper.getText(document);
            String paragraph = extractFirstMeaningfulParagraph(text);
            if (!paragraph.isBlank()) {
                paragraphs.add(paragraph);
            }
        }
        if (paragraphs.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(paragraphs);
    }

    private String extractFirstMeaningfulParagraph(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String[] blocks = text.split("\\R\\s*\\R+");
        for (String block : blocks) {
            String paragraph = block.replaceAll("\\s+", " ").trim();
            if (paragraph.length() > FAST_SUMMARY_FALLBACK_MIN_PARAGRAPH_CHARS) {
                if (paragraph.length() > FAST_SUMMARY_FALLBACK_MAX_PARAGRAPH_CHARS) {
                    paragraph = paragraph.substring(0, FAST_SUMMARY_FALLBACK_MAX_PARAGRAPH_CHARS);
                }
                return paragraph;
            }
        }
        return "";
    }

    private String normalizeOutlineTitle(String title) {
        if (title == null) {
            return "";
        }
        String normalized = title.replaceAll("\\s+", " ").trim();
        if (normalized.isBlank()) {
            return "";
        }
        normalized = OUTLINE_LEADING_NUMBER_PATTERN.matcher(normalized).replaceAll("");
        normalized = OUTLINE_TRAILING_PAGE_PATTERN.matcher(normalized).replaceAll("");
        if (normalized.length() > FAST_SUMMARY_MAX_LINE_LENGTH) {
            normalized = normalized.substring(0, FAST_SUMMARY_MAX_LINE_LENGTH);
        }
        return normalized.trim();
    }

    private Void saveRAG(GlobalDocumentDO globalDoc, Path pdfFilePath) {
        log.info("gDoc [{}]({}) doclib building...", globalDoc.getId(), globalDoc.getHash());
        long t = System.currentTimeMillis();

        // 抽文本
        String fileName = pdfFilePath.getFileName() == null ? "" : pdfFilePath.getFileName().toString();
        List<Document> documents;
        try (PDDocument document = Loader.loadPDF(pdfFilePath.toFile())) {
            documents = this.extractPdfWithPdfBox(document, fileName);
        } catch (IOException ex) {
            throw new YiReadException(ErrCodes.GLOBAL_DOCUMENT_PARSE_FAIL, globalDoc.getId(), ex.getMessage(), ex);
        }
        if (documents.isEmpty()) {
            log.warn("gDoc [{}]({}) doclib build fail. no text found.", globalDoc.getId(), globalDoc.getHash());
            return null;
        }

        // 过滤空值
        List<Document> nonEmptyDocs = documents.stream()
                .filter(doc -> doc.getText() != null && !doc.getText().isBlank())
                .toList();
        if (nonEmptyDocs.isEmpty()) {
            log.warn("gDoc [{}]({}) doclib build fail. extracted text is empty.", globalDoc.getId(), globalDoc.getHash());
            return null;
        }

        // 加入gDocId
        for (Document doc : nonEmptyDocs) {
            doc.getMetadata().put("globalDocId", String.valueOf(globalDoc.getId()));
        }

        // 拆分成 chunk
        TokenTextSplitter splitter = new TokenTextSplitter();
        List<Document> chunkDocs = splitter.apply(nonEmptyDocs);
        if (chunkDocs.isEmpty()) {
            log.warn("gDoc [{}]({}) doclib build fail. chunk result is empty.", globalDoc.getId(), globalDoc.getHash());
            return null;
        }
        log.info("gDoc [{}]({}) text extraction and chunking done. chunks={}, {}ms", globalDoc.getId(), globalDoc.getHash(), chunkDocs.size(), System.currentTimeMillis() - t);

        // 批量 embedding, 入库
        FastVectorIndexer.IndexResult indexResult = this.fastVectorIndexer.addDocumentsFast(globalDoc, chunkDocs).block();
        // 打印结果
        if (indexResult != null && !indexResult.failedChunkIds().isEmpty()) {
            log.warn("gDoc [{}]({}) fast index partial failure. failedChunkIds={}", globalDoc.getId(), globalDoc.getHash(), indexResult.failedChunkIds());
        }
        log.info("gDoc [{}]({}) doclib build done. totalElapsed={}ms, indexElapsed={}ms, success={}, failed={}",
                globalDoc.getId(),
                globalDoc.getHash(),
                System.currentTimeMillis() - t,
                indexResult == null ? -1 : indexResult.elapsedMs(),
                indexResult == null ? 0 : indexResult.successCount(),
                indexResult == null ? chunkDocs.size() : indexResult.failedChunkIds().size());
        return null;
    }

    private Void saveParagraphs(GlobalDocumentDO globalDoc, Path pdfFilePath) {
        long t = System.currentTimeMillis();
        try {
            this.pdfParagraphService.rebuildParagraphs(globalDoc.getId(), pdfFilePath);
            log.info("gDoc [{}]({}) paragraph extraction done. {}ms", globalDoc.getId(), globalDoc.getHash(), System.currentTimeMillis() - t);
        } catch (Exception ex) {
            log.warn("gDoc [{}]({}) paragraph extraction failed, annotation aggregate will degrade. reason={}",
                    globalDoc.getId(), globalDoc.getHash(), ex, ex);
        }
        return null;
    }

    private List<Document> extractPdfWithPdfBox(PDDocument document, String fileName) {
        List<Document> documents = new ArrayList<>();
        try {
            PDFTextStripper textStripper = new PDFTextStripper();
            textStripper.setSortByPosition(true);
            int totalPages = document.getNumberOfPages();
            for (int page = 1; page <= totalPages; page++) {
                textStripper.setStartPage(page);
                textStripper.setEndPage(page);
                String text = textStripper.getText(document);
                String normalizedText = normalizePdfTextForRag(text);
                if (normalizedText.isBlank()) {
                    continue;
                }
                Map<String, Object> metadata = new HashMap<>();
                metadata.put("page_number", page);
                metadata.put("file_name", fileName);
                documents.add(new Document(normalizedText, metadata));
            }
        } catch (Exception ex) {
            log.warn("pdfbox fallback failed. file={}, reason={}", fileName, ex.toString());
        }
        return documents;
    }

    private String normalizePdfTextForRag(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        normalized = normalized.replaceAll("[ \\t]+(?=\\n)", "");
        normalized = normalized.replaceAll("\\n\\s*\\n\\s*\\n+", "\n\n");
        return normalized.trim();
    }
}
