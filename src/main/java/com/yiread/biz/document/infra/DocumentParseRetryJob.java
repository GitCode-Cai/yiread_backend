package com.yiread.biz.document.infra;

import com.yiread.biz.document.biz.DocumentManager;
import lombok.extern.slf4j.Slf4j;
import org.quartz.DisallowConcurrentExecution;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDateTime;

@Slf4j
@Component
@DisallowConcurrentExecution
public class DocumentParseRetryJob implements Job {
    private final DocumentManager documentManager;

    public DocumentParseRetryJob(DocumentManager documentManager) {
        this.documentManager = documentManager;
    }

    @Override
    public void execute(JobExecutionContext context) throws JobExecutionException {
        try {
            this.documentManager.retryStuckParsingDocuments();
            int cleaned = this.documentManager.cleanupFailedUserDocuments();
            if (cleaned > 0) {
                log.info("清理了失效的用户文档: {}", cleaned);
            }
            int cleanedUploading = this.documentManager.cleanupStuckUploadingGlobalDocuments();
            if (cleanedUploading > 0) {
                log.info("清理了卡在上传中的全局文档: {}", cleanedUploading);
            }
        } catch (Exception ex) {
            log.error("文档重解析任务 失败", ex);
        }
    }
}
