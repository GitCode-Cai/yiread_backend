package com.yiread.biz.user.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "t_user_study_visibility")
public class UserStudyVisibilityDO {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String userId;

    @Column(name = "stat_scope", nullable = false)
    private String statScope;

    @Column(nullable = false)
    private boolean isPublic;

    
    @Column
    private LocalDateTime timeSetPublic;

    @Column(insertable = false, updatable = false)
    @Generated(event = EventType.INSERT)
    private Instant timeCreated;

    @Column(insertable = false, updatable = false)
    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    private Instant timeModified;
}
