package com.yiread.biz.notification.domain;

import jakarta.persistence.*;
import lombok.Data;

import java.time.Instant;

@Data
@Entity
@Table(
        name = "t_notification",
        indexes = {
                @Index(name = "idx_notification_to_user_time", columnList = "to_user_id,time_created DESC")
        }
)
public class NotificationDO {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @Column(name = "to_user_id", nullable = false)
    private String toUserId;

    @Column(name = "from_user_id", nullable = false)
    private String fromUserId;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private NotificationType type;

    @Column(name = "ref_id")
    private Long refId;

    @Column(name = "is_read", nullable = false)
    private boolean isRead = false;

    @Column(name = "time_created", nullable = false)
    private Instant timeCreated;

    @Column(name = "time_modified", nullable = false)
    private Instant timeModified;

    @PrePersist
    public void prePersist() {
        Instant now = Instant.now();
        if (this.timeCreated == null) {
            this.timeCreated = now;
        }
        if (this.timeModified == null) {
            this.timeModified = now;
        }
    }

    @PreUpdate
    public void preUpdate() {
        this.timeModified = Instant.now();
    }
}
