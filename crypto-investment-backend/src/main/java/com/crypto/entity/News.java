package com.crypto.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "news", indexes = {
        @Index(name = "idx_url", columnList = "url", unique = true),
        @Index(name = "idx_publish_time", columnList = "publishTime"),
        @Index(name = "idx_sentiment", columnList = "sentimentScore")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class News {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 500)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String summary;

    @Column(nullable = false, length = 1000, unique = true)
    private String url;

    @Column(length = 50)
    private String source; // blockbeats, foresight

    /**
     * 情感分数: -5(极度利空) 到 +5(极度利好)
     */
    private Integer sentimentScore;

    /**
     * 情感标签: BULLISH(利好), BEARISH(利空), NEUTRAL(中性)
     */
    @Column(length = 20)
    private String sentimentLabel;

    /**
     * 涉及的币种，逗号分隔，如: BTC,ETH,SOL
     */
    @Column(length = 200)
    private String relatedCoins;

    /**
     * AI给出的投资建议
     */
    @Column(columnDefinition = "TEXT")
    private String suggestion;

    /**
     * AI分析的原始JSON响应
     */
    @Column(columnDefinition = "TEXT")
    private String rawAnalysis;

    /**
     * 新闻发布时间
     */
    private LocalDateTime publishTime;

    /**
     * 入库时间
     */
    @CreationTimestamp
    private LocalDateTime createdAt;

    /**
     * 处理状态: PENDING, ANALYZED, FAILED
     */
    @Column(length = 20)
    @Builder.Default
    private String status = "PENDING";
}
