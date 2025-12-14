package com.crypto.service;

import com.crypto.entity.News;
import com.crypto.repository.NewsRepository;
import com.crypto.service.RssService.RssNewsItem;
import net.jqwik.api.*;
import net.jqwik.api.constraints.StringLength;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Property-Based Tests for NewsService
 * 
 * Tests the following correctness properties:
 * - Property 2: URL Deduplication Invariant
 * - Property 3: New URL Creates PENDING News
 * - Property 8: Today Sentiment Average Calculation
 */
@SpringBootTest
@ActiveProfiles("test")
public class NewsServicePropertyTest {

    @Autowired
    private NewsService newsService;

    @Autowired
    private NewsRepository newsRepository;

    @BeforeEach
    void setUp() {
        newsRepository.deleteAll();
    }

    /**
     * **Feature: news-rss-dify-integration, Property 2: URL Deduplication Invariant**
     * 
     * *For any* news URL that already exists in the database, attempting to save it again 
     * SHALL NOT create a duplicate entry, and the total count of news with that URL SHALL remain exactly 1.
     * 
     * **Validates: Requirements 1.3**
     */
    @Property(tries = 100)
    @Label("Property 2: URL Deduplication Invariant")
    void urlDeduplicationInvariant(@ForAll("validUrls") String url) {
        // Given: create an RSS news item with the URL
        RssNewsItem item = createRssItem(url, "Test Title", "test-source");
        
        // When: save the news item first time
        News firstSave = newsService.saveIfNotExists(item);
        assertThat(firstSave).isNotNull();
        
        // And: try to save the same URL again
        News secondSave = newsService.saveIfNotExists(item);
        
        // Then: second save should return null (indicating duplicate)
        assertThat(secondSave).isNull();
        
        // And: count of news with this URL should be exactly 1
        long count = newsRepository.findAll().stream()
                .filter(n -> n.getUrl().equals(url))
                .count();
        assertThat(count).isEqualTo(1);
        
        // Cleanup for next iteration
        newsRepository.deleteAll();
    }

    /**
     * **Feature: news-rss-dify-integration, Property 3: New URL Creates PENDING News**
     * 
     * *For any* news URL that does not exist in the database, saving it SHALL create 
     * a News entity with status equal to "PENDING".
     * 
     * **Validates: Requirements 1.4**
     */
    @Property(tries = 100)
    @Label("Property 3: New URL Creates PENDING News")
    void newUrlCreatesPendingNews(@ForAll("validUrls") String url, 
                                   @ForAll @StringLength(min = 1, max = 100) String title) {
        // Given: ensure URL does not exist
        assertThat(newsRepository.existsByUrl(url)).isFalse();
        
        // When: save a new news item
        RssNewsItem item = createRssItem(url, title, "test-source");
        News saved = newsService.saveIfNotExists(item);
        
        // Then: a News entity should be created with status PENDING
        assertThat(saved).isNotNull();
        assertThat(saved.getStatus()).isEqualTo("PENDING");
        assertThat(saved.getUrl()).isEqualTo(url);
        
        // Cleanup for next iteration
        newsRepository.deleteAll();
    }

    /**
     * **Feature: news-rss-dify-integration, Property 8: Today Sentiment Average Calculation**
     * 
     * *For any* set of today's news items with non-null sentiment scores, 
     * the getTodaySentiment endpoint SHALL return the arithmetic mean of all sentiment scores.
     * 
     * **Validates: Requirements 3.3**
     */
    @Property(tries = 100)
    @Label("Property 8: Today Sentiment Average Calculation")
    void todaySentimentAverageCalculation(@ForAll("sentimentScoreLists") List<Integer> scores) {
        // Skip empty lists - no meaningful average to calculate
        Assume.that(!scores.isEmpty());
        
        // Given: create news items with the given sentiment scores for today
        for (int i = 0; i < scores.size(); i++) {
            News news = News.builder()
                    .title("Test News " + i)
                    .url("https://test.com/news/" + System.nanoTime() + "/" + i)
                    .source("test-source")
                    .status("ANALYZED")
                    .sentimentScore(scores.get(i))
                    .sentimentLabel(scores.get(i) > 0 ? "BULLISH" : (scores.get(i) < 0 ? "BEARISH" : "NEUTRAL"))
                    .build();
            newsRepository.save(news);
        }
        
        // Calculate expected average
        double expectedAverage = scores.stream()
                .mapToInt(Integer::intValue)
                .average()
                .orElse(0.0);
        
        // When: get today's sentiment index
        var sentimentIndex = newsService.getTodaySentimentIndex();
        
        // Then: the index should equal the arithmetic mean
        assertThat(sentimentIndex.getIndex()).isNotNull();
        assertThat(sentimentIndex.getIndex()).isCloseTo(expectedAverage, org.assertj.core.api.Assertions.within(0.001));
        assertThat(sentimentIndex.getTotalNews()).isEqualTo(scores.size());
        
        // Cleanup for next iteration
        newsRepository.deleteAll();
    }

    // ==================== Arbitrary Providers ====================

    @Provide
    Arbitrary<String> validUrls() {
        // Generate valid HTTP/HTTPS URLs with unique paths
        return Arbitraries.of("https://", "http://")
                .flatMap(protocol -> 
                    Arbitraries.strings()
                        .alpha()
                        .ofMinLength(3)
                        .ofMaxLength(20)
                        .map(domain -> protocol + domain + ".com/news/" + System.nanoTime())
                );
    }

    @Provide
    Arbitrary<List<Integer>> sentimentScoreLists() {
        // Generate lists of sentiment scores between -5 and +5
        return Arbitraries.integers()
                .between(-5, 5)
                .list()
                .ofMinSize(1)
                .ofMaxSize(20);
    }

    // ==================== Helper Methods ====================

    private RssNewsItem createRssItem(String url, String title, String source) {
        RssNewsItem item = new RssNewsItem();
        item.setUrl(url);
        item.setTitle(title);
        item.setSource(source);
        item.setPublishTime(LocalDateTime.now());
        return item;
    }
}
