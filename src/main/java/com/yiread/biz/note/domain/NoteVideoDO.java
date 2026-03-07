package com.yiread.biz.note.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;

/**
 * 便签-视频关联
 */
@Data
@Entity
@Table(name = "t_note_video")
public class NoteVideoDO {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;
    @Column(insertable = false, updatable = false)
    @Generated(event = EventType.INSERT)
    private Instant timeCreated;

    @Column(nullable = false)
    private long noteId;
    @Column(nullable = false)
    private long videoId;
}
