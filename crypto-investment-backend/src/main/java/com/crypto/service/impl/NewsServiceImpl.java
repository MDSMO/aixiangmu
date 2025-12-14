package com.crypto.service.impl;

import com.crypto.dto.NewsDtos.NewsDTO;
import com.crypto.dto.NewsDtos.SentimentIndexDTO;
import com.crypto.entity.News;
import com.crypto.repository.NewsRepository;
import com.crypto.service.NewsService;
import com.crypto.service.RssService.RssNewsItem;
import com.crypto.service.model.AnalysisModels.NewsAnalysisResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class NewsServiceImpl implements NewsService {

    private final NewsRepository newsRepository;

    private static final String STATUS_PENDING = "PENDING";
    private static final String STATUS_ANALYZED = "ANALYZED";
    private static final String STATUS_FAILED = "FAILED";

    @Override
    @Transactional
    public News saveIfNotExists(RssNewsItem item) {
        if (item == null || item.getUrl() == null) {
            return null;
        }

        // 检查URL是否已存在
        if (newsRepository.existsByUrl(item.getUrl())) {
            log.debug("新闻URL已存在，跳过: {}", item.getUrl());
            return null;
        }

        // 创建新的News实体
        News news = News.builder()
                .title(item.getTitle())
                .url(item.getUrl())
                .source(item.getSource())
                .publishTime(item.getPublishTime())
                .status(STATUS_PENDING)
                .build();

        News saved = newsRepository.save(news);
        log.info("保存新闻: {} - {}", saved.getId(), saved.getTitle());
        return saved;
    }

    @Override
    @Transactional
    public void updateAnalysisResult(Long newsId, NewsAnalysisResult result) {
        News news = newsRepository.findById(newsId)
                .orElseThrow(() -> new IllegalArgumentException("新闻不存在: " + newsId));

        news.setTitle(result.getTitle() != null ? result.getTitle() : news.getTitle());
        news.setSummary(result.getSummary());
        news.setSentimentScore(result.getSentimentScore());
        news.setSentimentLabel(result.getSentimentLabel());
        news.setRelatedCoins(result.getRelatedCoins());
        news.setSuggestion(result.getSuggestion());
        news.setStatus(STATUS_ANALYZED);

        newsRepository.save(news);
        log.info("更新新闻分析结果: {} - 情感分数: {}", newsId, result.getSentimentScore());
    }

    @Override
    @Transactional
    public void markAsFailed(Long newsId, String errorMessage) {
        News news = newsRepository.findById(newsId)
                .orElseThrow(() -> new IllegalArgumentException("新闻不存在: " + newsId));

        news.setStatus(STATUS_FAILED);
        news.setRawAnalysis(errorMessage);
        newsRepository.save(news);
        log.warn("新闻分析失败: {} - {}", newsId, errorMessage);
    }

    @Override
    public List<NewsDTO> getLatestNews(int limit) {
        List<News> newsList = newsRepository.findAllByOrderByCreatedAtDesc();

        return newsList.stream()
                .limit(limit)
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    @Override
    public SentimentIndexDTO getTodaySentimentIndex() {
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        List<News> todayNews = newsRepository.findTodayNews(startOfDay);

        if (todayNews.isEmpty()) {
            return SentimentIndexDTO.builder()
                    .index(null)
                    .totalNews(0)
                    .bullishCount(0)
                    .bearishCount(0)
                    .neutralCount(0)
                    .trend("NEUTRAL")
                    .build();
        }

        // 计算各类新闻数量
        int bullishCount = 0;
        int bearishCount = 0;
        int neutralCount = 0;
        double totalScore = 0;
        int scoreCount = 0;

        for (News news : todayNews) {
            String label = news.getSentimentLabel();
            if ("BULLISH".equals(label)) {
                bullishCount++;
            } else if ("BEARISH".equals(label)) {
                bearishCount++;
            } else {
                neutralCount++;
            }

            if (news.getSentimentScore() != null) {
                totalScore += news.getSentimentScore();
                scoreCount++;
            }
        }

        Double avgScore = scoreCount > 0 ? totalScore / scoreCount : null;
        String trend = determineTrend(avgScore);

        return SentimentIndexDTO.builder()
                .index(avgScore)
                .totalNews(todayNews.size())
                .bullishCount(bullishCount)
                .bearishCount(bearishCount)
                .neutralCount(neutralCount)
                .trend(trend)
                .build();
    }

    @Override
    public List<News> getPendingNews() {
        return newsRepository.findByStatusOrderByCreatedAtAsc(STATUS_PENDING);
    }

    @Override
    public List<News> getTodayAnalyzedNews() {
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        return newsRepository.findTodayNews(startOfDay).stream()
                .filter(news -> STATUS_ANALYZED.equals(news.getStatus()))
                .collect(Collectors.toList());
    }

    private NewsDTO convertToDTO(News news) {
        List<String> coins = parseRelatedCoins(news.getRelatedCoins());

        return NewsDTO.builder()
                .id(news.getId())
                .title(news.getTitle())
                .summary(news.getSummary())
                .url(news.getUrl())
                .source(news.getSource())
                .sentimentScore(news.getSentimentScore())
                .sentimentLabel(news.getSentimentLabel())
                .relatedCoins(coins)
                .suggestion(news.getSuggestion())
                .publishTime(news.getPublishTime())
                .createdAt(news.getCreatedAt())
                .build();
    }

    private List<String> parseRelatedCoins(String relatedCoins) {
        if (relatedCoins == null || relatedCoins.trim().isEmpty()) {
            return Collections.emptyList();
        }
        return Arrays.stream(relatedCoins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    private String determineTrend(Double avgScore) {
        if (avgScore == null) {
            return "NEUTRAL";
        }
        if (avgScore > 0) {
            return "BULLISH";
        } else if (avgScore < 0) {
            return "BEARISH";
        }
        return "NEUTRAL";
    }
}
