package com.crypto.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

public class NewsDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NewsDTO {
        private Long id;
        private String title;
        private String summary;
        private String url;
        private String source;
        private Integer sentimentScore;
        private String sentimentLabel;
        private List<String> relatedCoins;
        private String suggestion;
        private LocalDateTime publishTime;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SentimentIndexDTO {
        /** 平均情绪分数 */
        private Double index;
        /** 今日新闻总数 */
        private Integer totalNews;
        /** 利好新闻数 */
        private Integer bullishCount;
        /** 利空新闻数 */
        private Integer bearishCount;
        /** 中性新闻数 */
        private Integer neutralCount;
        /** 整体趋势: BULLISH, BEARISH, NEUTRAL */
        private String trend;
    }
}
