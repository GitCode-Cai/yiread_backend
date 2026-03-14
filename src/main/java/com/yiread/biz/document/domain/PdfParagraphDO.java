package com.yiread.biz.document.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.Instant;

@Data
@Entity
@Table(name = "t_pdf_paragraph")
public class PdfParagraphDO {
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
    private long globalDocId;
    @Column(nullable = false)
    private int pageIndex;
    @Column(nullable = false)
    private int paragraphIndex;
    @Column(nullable = false)
    private double x1;
    @Column(nullable = false)
    private double y1;
    @Column(nullable = false)
    private double x2;
    @Column(nullable = false)
    private double y2;
    @Column(columnDefinition = "TEXT", nullable = false)
    private String textContent;
    @Column(nullable = false)
    private double parseLineGapThreshold;
    @Column(nullable = false)
    private double parseParagraphGapThreshold;
}
