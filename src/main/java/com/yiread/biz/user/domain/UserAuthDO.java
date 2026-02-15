package com.yiread.biz.user.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;

@Data
@Entity
@Table(name = "t_user_auth")
public class UserAuthDO {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private long id;
    @Column(insertable = false, updatable = false, nullable = false)
    @Generated(event = EventType.INSERT)
    private Instant timeCreated;
    @Column(insertable = false, updatable = false, nullable = false)
    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    private Instant timeModified;

    @Column(nullable = false)
    private String userId;
    @Column(nullable = false)
    private UserAuthProviderType provider;
    @Column(nullable = false)
    private String outerId;
    @Column(nullable = false)
    private String accessToken;
    @Column(nullable = false)
    private Instant accessTokenDdl;
    @Column(nullable = false)
    private String refreshToken;
}
