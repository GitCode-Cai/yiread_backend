package com.yiread.biz.document.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;

@Data
@Entity
@Table(name = "t_global_document")
public class GlobalDocumentDO {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;
    @Column(insertable = false, updatable = false)
    @Generated(event = EventType.INSERT)
    private Instant timeCreated;
    @Column(insertable = false, updatable = false)
    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    private Instant timeModified;

    @Column(nullable = false)
    private int status;
//    private DocumentStatus status;

    @Column(unique = true, nullable = false)
    private String hash;
    @Column(nullable = false)
    private String docUrl;
    @Column(nullable = false)
    private String coverUrl;
    @Column(nullable = false)
    private String summary;
    @Column(nullable = false)
    private String uploadUserId;
    //文档解析失败重试用的字段
    @Column
    private Integer parseRetryCount;
    @Column
    private Instant lastParseAt;
    @Column(length = 1024)
    private String lastParseError;
    @Column(length = 32)
    private String parseWorkerId;
}
