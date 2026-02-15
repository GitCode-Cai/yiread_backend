package com.yiread.biz.user.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;

@Data
@Entity
@Table(name = "t_user_token_quota")
public class UserTokenQuotaDO {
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
    private String userId;
    @Column(nullable = false)
    private Instant periodStart;
    @Column(nullable = false)
    private Instant periodEnd;
    @Column(nullable = false)
    private int tokenQuota;
    @Column(nullable = false)
    private int tokenUsed;
}
