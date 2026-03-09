package com.yiread.biz.notification.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.LocalDateTime;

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
    private boolean read = false;

    @Column(name = "time_created", insertable = false, updatable = false)
    @Generated(event = EventType.INSERT)
    private LocalDateTime timeCreated;

    @Column(name = "time_modified", insertable = false, updatable = false)
    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    private LocalDateTime timeModified;

}
