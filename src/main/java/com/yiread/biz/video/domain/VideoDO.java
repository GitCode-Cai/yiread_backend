package com.yiread.biz.video.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;

@Data
@Entity
@Table(name = "t_video")
public class VideoDO {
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
    private VideoStatus status;

    @Column(nullable = false)
    private String userId;
    @Column(nullable = false)
    private long conversationId;

    @Column(nullable = false)
    private String progress;

    @Column(nullable = false)
    private String url;
}
