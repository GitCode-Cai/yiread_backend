package com.yiread.biz.friend.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;

@Data
@Entity
@Table(
        name = "t_friend_relation",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_friend_relation_ab", columnNames = {"user_a_id", "user_b_id"})
        },
        indexes = {
                @Index(name = "idx_friend_relation_user_a", columnList = "user_a_id"),
                @Index(name = "idx_friend_relation_user_b", columnList = "user_b_id")
        }
)
public class FriendRelationDO {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;

    @Column(name = "time_created", insertable = false, updatable = false)
    @Generated(event = EventType.INSERT)
    private Instant timeCreated;

    @Column(name = "time_modified", insertable = false, updatable = false)
    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    private Instant timeModified;

    @Column(name = "user_a_id", nullable = false)
    private String userAId;

    @Column(name = "user_b_id", nullable = false)
    private String userBId;
}
