package com.yiread.biz.document.infra;

import org.quartz.JobDetail;
import org.quartz.SimpleScheduleBuilder;
import org.quartz.Trigger;
import org.quartz.TriggerBuilder;
import org.quartz.JobBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DocumentParseQuartzConfig {
    @Bean
    public JobDetail documentParseRetryJobDetail() {
        return JobBuilder.newJob(DocumentParseRetryJob.class)
                .withIdentity("documentParseRetryJob")
                .storeDurably()
                .build();
    }

    @Bean
    public Trigger documentParseRetryJobTrigger(
            JobDetail documentParseRetryJobDetail,
            @Value("${doc.parse.quartz.scan-interval-seconds:60}") int scanIntervalSeconds) {
        return TriggerBuilder.newTrigger()
                .forJob(documentParseRetryJobDetail)
                .withIdentity("documentParseRetryTrigger")
                .withSchedule(SimpleScheduleBuilder.simpleSchedule()
                        .withIntervalInSeconds(scanIntervalSeconds)
                        .repeatForever())
                .build();
    }
}
