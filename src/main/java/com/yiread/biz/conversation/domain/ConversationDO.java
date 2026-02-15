package com.yiread.biz.conversation.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;

@Data
@Entity
@Table(name = "t_conversation")
public class ConversationDO {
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
    private ConversationStatus status;

    @Column(nullable = false)
    private String userId;
    @Column(nullable = false)
    private long userDocId;
    @Column(nullable = false)
    private int tokenUsed;
    @Column
    private String title;
    @Column
    private String chatHistorySummary;
}
