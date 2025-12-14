package com.crypto.service.model;

import com.crypto.dto.ReportDtos.AdjustmentSuggestion;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 与 AI 分析结果对应的模型类，用于解析 Dify 返回的 JSON。
 */
public class AnalysisModels {

    @Data
    public static class FirstAnalysisResult {
        private String analysisTime;
        private String summary;
        private List<Detail> details;
        private Map<String, CoinSentimentSummary> coinSentimentSummary;
    }

    @Data
    public static class Detail {
        private Long messageId;
        private String sentiment;      // POSITIVE / NEGATIVE / NEUTRAL
        private String impactLevel;    // HIGH / MEDIUM / LOW
        private List<String> affectedCoins;
        private String keyPoint;
        private String reasoning;
    }

    @Data
    public static class CoinSentimentSummary {
        private int positive;
        private int negative;
        private int neutral;
        private String overall; // POSITIVE / NEGATIVE / NEUTRAL
    }

    @Data
    public static class SecondAnalysisResult {
        private String reportTime;
        private PortfolioAssessment portfolioAssessment;
        private List<AdjustmentSuggestion> adjustmentSuggestions;
        private List<RiskWarning> riskWarnings;
        private String conclusion;
    }

    @Data
    public static class PortfolioAssessment {
        private String overallRating; // REASONABLE / NEED_ADJUST / RISKY
        private Integer score;
        private String comment;
    }

    @Data
    public static class RiskWarning {
        private String level;          // HIGH / MEDIUM / LOW
        private String description;
        private String suggestedAction;
    }

    /**
     * 新闻AI分析结果，用于解析Dify Workflow返回的数据
     */
    @Data
    public static class NewsAnalysisResult {
        /** 新闻标题 */
        private String title;
        /** 新闻摘要 */
        private String summary;
        /** 情感分数: -5(极度利空) 到 +5(极度利好) */
        private Integer sentimentScore;
        /** 情感标签: BULLISH, BEARISH, NEUTRAL */
        private String sentimentLabel;
        /** 涉及的币种，逗号分隔，如: BTC,ETH,SOL */
        private String relatedCoins;
        /** AI给出的投资建议 */
        private String suggestion;
    }
}
