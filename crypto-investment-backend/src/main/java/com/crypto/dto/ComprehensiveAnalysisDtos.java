package com.crypto.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 综合分析相关DTO类
 */
public class ComprehensiveAnalysisDtos {

    /**
     * 币种分析结果
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CoinAnalysis {
        private String coinType;
        private Double averageSentiment;
        private Integer newsCount;
        private List<String> newsSummaries;
        private BigDecimal currentHolding;
        private BigDecimal currentPercentage;
        private boolean hasRisk;
    }

    /**
     * 新币推荐
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CoinRecommendation {
        private String coinType;
        private Double sentimentScore;
        private String reason;
        private List<String> relatedNews;
    }

    /**
     * 调整建议
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AdjustmentSuggestion {
        private String coinType;
        /** INCREASE, DECREASE, HOLD, NEW */
        private String action;
        private String reason;
        /** 置信度 0.0 - 1.0 */
        private Double confidence;
    }

    /**
     * 风险预警
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RiskWarning {
        private String coinType;
        /** HIGH, MEDIUM, LOW */
        private String level;
        private String description;
        private Double sentimentScore;
    }

    /**
     * 综合报告DTO
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ComprehensiveReportDTO {
        private Long id;
        private LocalDateTime createdAt;
        /** 健康评分 0-100 */
        private Integer healthScore;
        /** PENDING, APPROVED, REJECTED */
        private String status;
        private List<CoinAnalysis> holdingAnalyses;
        private List<CoinRecommendation> recommendations;
        private List<AdjustmentSuggestion> suggestions;
        private List<RiskWarning> riskWarnings;
        private String summary;
    }
}
