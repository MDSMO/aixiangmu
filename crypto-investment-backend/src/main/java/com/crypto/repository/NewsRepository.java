package com.crypto.repository;

import com.crypto.entity.News;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface NewsRepository extends JpaRepository<News, Long> {

    /**
     * 根据URL查找（去重用）
     */
    Optional<News> findByUrl(String url);

    /**
     * 检查URL是否存在
     */
    boolean existsByUrl(String url);

    /**
     * 获取最新10条新闻
     */
    List<News> findTop10ByOrderByPublishTimeDesc();

    /**
     * 按时间倒序获取所有新闻
     */
    List<News> findAllByOrderByCreatedAtDesc();

    /**
     * 获取今日新闻
     */
    @Query("SELECT n FROM News n WHERE n.createdAt >= :startOfDay ORDER BY n.createdAt DESC")
    List<News> findTodayNews(@Param("startOfDay") LocalDateTime startOfDay);

    /**
     * 计算今日平均情感分
     */
    @Query("SELECT AVG(n.sentimentScore) FROM News n WHERE n.createdAt >= :startOfDay AND n.sentimentScore IS NOT NULL")
    Double calculateTodayAverageSentiment(@Param("startOfDay") LocalDateTime startOfDay);

    /**
     * 按情感标签筛选
     */
    List<News> findBySentimentLabelOrderByCreatedAtDesc(String sentimentLabel);

    /**
     * 按币种筛选（模糊匹配）
     */
    @Query("SELECT n FROM News n WHERE n.relatedCoins LIKE %:coin% ORDER BY n.createdAt DESC")
    List<News> findByRelatedCoin(@Param("coin") String coin);

    /**
     * 获取待处理的新闻
     */
    List<News> findByStatusOrderByCreatedAtAsc(String status);
}
