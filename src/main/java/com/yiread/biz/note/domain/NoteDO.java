package com.yiread.biz.note.domain;

import com.yiread.base.infra.domain.CommonStatus;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;

/**
 * 便签
 */
@Data
@Entity
@Table(name = "t_note")
public class NoteDO {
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
    private CommonStatus status;

    @Column(nullable = false)
    private String userId;
    @Column(nullable = false)
    private long annotationId;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;
}
