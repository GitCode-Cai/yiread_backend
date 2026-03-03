package com.yiread.biz.user.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;

@Data
@Entity
@Table(name = "t_user_study_visibility")
@IdClass(UserStudyVisibilityId.class)
public class UserStudyVisibilityDO {

    @Id
    @Column(nullable = false)
    private String userId;

    @Id
    @Column(nullable = false)
    private String period;

    @Column(nullable = false)
    private boolean isPublic;

    @Column(insertable = false, updatable = false)
    @Generated(event = EventType.INSERT)
    private Instant timeCreated;

    @Column(insertable = false, updatable = false)
    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    private Instant timeModified;
}
