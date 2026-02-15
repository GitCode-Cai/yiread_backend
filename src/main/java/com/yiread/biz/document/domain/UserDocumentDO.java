package com.yiread.biz.document.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;

@Data
@Entity
@Table(name = "t_user_document")
public class UserDocumentDO {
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

    @Column(nullable = false)
    private String userId;
    @Column(nullable = false)
    private long globalDocId;
    @Column(nullable = false)
    private String title;
    @Column(nullable = false)
    private String docUrl;
    @Column(nullable = false)
    private String coverUrl;
}
