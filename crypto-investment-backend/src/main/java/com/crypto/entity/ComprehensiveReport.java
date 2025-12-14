package com.crypto.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "comprehensive_report", indexes = {
        @Index(name = "idx_report_date", columnList = "reportDate"),
        @Index(name = "idx_created_at", columnList = "createdAt")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ComprehensiveReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate reportDate;

    /**
     * 健康评分 0-100
     */
    private Integer healthScore;

    /**
     * 状态: PENDING, APPROVED, REJECTED
     */
    @Column(length = 20)
    @Builder.Default
    private String status = "PENDING";

    /**
     * 持仓分析JSON
     */
    @Column(columnDefinition = "TEXT")
    private String holdingAnalysesJson;

    /**
     * 新币推荐JSON
     */
    @Column(columnDefinition = "TEXT")
    private String recommendationsJson;

    /**
     * 调整建议JSON
     */
    @Column(columnDefinition = "TEXT")
    private String suggestionsJson;

    /**
     * 风险预警JSON
     */
    @Column(columnDefinition = "TEXT")
    private String riskWarningsJson;

    /**
     * 综合摘要
     */
    @Column(columnDefinition = "TEXT")
    private String summary;

    @CreationTimestamp
    private LocalDateTime createdAt;
}
