package com.yiread.biz.annotation.domain;

import com.alibaba.fastjson.JSONObject;
import com.yiread.base.infra.domain.CommonStatus;
import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;

@Data
@Entity
@Table(name = "t_annotation")
public class AnnotationDO {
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
    private CommonStatus status;

    @Column(nullable = false)
    private String userId;
    @Column(nullable = false)
    private long userDocId;

    @Column(nullable = false)
    private AnnotationType type;
    @Column(nullable = false)
    private Integer pageIndex;
    @Column
    private String color;
    @Column(columnDefinition = "TEXT")
    private String selectedText;

    @Column
    private JSONObject underlineData;
    @Column
    private JSONObject highlightData;
    @Column
    private JSONObject lineData;
    @Column
    private JSONObject rectangleData;
}
