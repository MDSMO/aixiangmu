package com.crypto.dto;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class ReportDtos {

    @Data
    public static class ReportVO {
        private Long id;
        private LocalDate reportDate;
        private String status;
        private String messageSummary; // 简要描述，例如关联消息数量
        private LocalDateTime createdAt;
    }

    @Data
    public static class ReportDetailVO {
        private Long id;
        private LocalDate reportDate;
        private String status;
        private String messageIds;
        private String portfolioSnapshot;
        private String firstAnalysis;
        private String secondAnalysis;
        private String suggestion;
        private String reviewer;
        private LocalDateTime reviewTime;
        private String rejectReason;
        private LocalDateTime createdAt;
    }

    @Data
    public static class ApproveDTO {
        private String reviewer;
    }

    @Data
    public static class RejectDTO {
        private String reviewer;
        private String reason;
    }

    /**
     * AI 调整建议，用于后续更新持仓
     */
    @Data
    public static class AdjustmentSuggestion {
        private String coinType;
        private Double currentPercentage;
        private Double suggestedPercentage;
        private String action; // INCREASE / DECREASE / HOLD
        private String reason;
        private String priority; // HIGH / MEDIUM / LOW
    }
}
