package com.yiread.biz.friend.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;
import java.time.LocalDateTime;

@Data
@Entity
@Table(
        name = "t_friend_apply",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_friend_apply_from_to", columnNames = {"from_user_id", "to_user_id"})
        },
        indexes = {
                @Index(name = "idx_friend_apply_to_status_id", columnList = "to_user_id,status,id"),
                @Index(name = "idx_friend_apply_from_to", columnList = "from_user_id,to_user_id")
        }
)
public class FriendApplyDO {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @Column(name = "time_created", insertable = false, updatable = false)
    @Generated(event = EventType.INSERT)
    private Instant timeCreated;

    @Column(name = "time_modified", insertable = false, updatable = false)
    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    private Instant timeModified;

    @Column(name = "from_user_id", nullable = false)
    private String fromUserId;

    @Column(name = "to_user_id", nullable = false)
    private String toUserId;

    @Column(nullable = false)
    private FriendApplyStatus status;

    @Column(length = 500)
    private String remark;

    @Column(name = "time_decided")
    private LocalDateTime timeDecided;
}
