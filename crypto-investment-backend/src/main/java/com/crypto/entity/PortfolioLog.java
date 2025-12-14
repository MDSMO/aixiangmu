package com.crypto.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "t_portfolio_log")
public class PortfolioLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "coin_type", nullable = false)
    private String coinType;

    @Column(name = "old_amount")
    private BigDecimal oldAmount;

    @Column(name = "new_amount")
    private BigDecimal newAmount;

    @Column(name = "old_percentage")
    private BigDecimal oldPercentage;

    @Column(name = "new_percentage")
    private BigDecimal newPercentage;

    @Column(name = "change_reason")
    private String changeReason;

    @Column(name = "report_id")
    private Long reportId;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;
}
