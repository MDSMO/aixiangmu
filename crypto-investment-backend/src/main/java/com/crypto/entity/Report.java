package com.crypto.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "t_report")
public class Report {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "report_date", nullable = false)
    private LocalDate reportDate;

    @Column(name = "message_ids", length = 500)
    private String messageIds;

    @Column(name = "portfolio_snapshot", columnDefinition = "TEXT")
    private String portfolioSnapshot;

    @Column(name = "first_analysis", columnDefinition = "TEXT")
    private String firstAnalysis;

    @Column(name = "second_analysis", columnDefinition = "TEXT")
    private String secondAnalysis;

    @Column(name = "suggestion", columnDefinition = "TEXT")
    private String suggestion;

    @Column(length = 20)
    private String status; // PENDING / APPROVED / REJECTED

    @Column(length = 50)
    private String reviewer;

    @Column(name = "review_time")
    private LocalDateTime reviewTime;

    @Column(name = "reject_reason", length = 500)
    private String rejectReason;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;
}
