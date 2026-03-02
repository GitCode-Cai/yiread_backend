package com.yiread.biz.user.domain;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;
import java.time.LocalDate;

@Data
@Entity
@Table(name = "t_user_study_daily")
@IdClass(UserStudyDailyId.class)
public class UserStudyDailyDO {

    @Id
    @Column(nullable = false)
    private String userId;

    @Id
    @Column(nullable = false)
    private LocalDate studyDate;

    @Column(nullable = false)
    private long studySeconds;

    @Column(insertable = false, updatable = false)
    @Generated(event = EventType.INSERT)
    private Instant timeCreated;

    @Column(insertable = false, updatable = false)
    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    private Instant timeModified;
}
