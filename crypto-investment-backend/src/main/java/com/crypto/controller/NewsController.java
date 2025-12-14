package com.crypto.controller;

import com.crypto.common.Result;
import com.crypto.dto.NewsDtos.NewsDTO;
import com.crypto.dto.NewsDtos.SentimentIndexDTO;
import com.crypto.scheduler.NewsCollectorScheduler;
import com.crypto.service.NewsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 新闻 REST API 控制器
 * 
 * 提供新闻列表、情绪指数和手动采集触发接口
 * 
 * Requirements: 3.1, 3.2, 3.3
 */
@RestController
@RequestMapping("/api/news")
@CrossOrigin
@Slf4j
public class NewsController {

    private final NewsService newsService;
    private final NewsCollectorScheduler newsCollectorScheduler;

    public NewsController(NewsService newsService, @Lazy NewsCollectorScheduler newsCollectorScheduler) {
        this.newsService = newsService;
        this.newsCollectorScheduler = newsCollectorScheduler;
    }

    /**
     * 获取最新新闻列表
     * 
     * @param limit 返回数量限制，默认20
     * @return 新闻DTO列表，按创建时间降序排列
     * 
     * Requirements: 3.1, 3.2
     */
    @GetMapping("/latest")
    public Result<List<NewsDTO>> getLatestNews(
            @RequestParam(defaultValue = "20") int limit) {
        log.info("获取最新新闻列表, limit={}", limit);
        List<NewsDTO> newsList = newsService.getLatestNews(limit);
        return Result.success(newsList);
    }

    /**
     * 获取今日情绪指数
     * 
     * @return 情绪指数DTO，包含平均分数和统计信息
     * 
     * Requirements: 3.3
     */
    @GetMapping("/today-sentiment")
    public Result<SentimentIndexDTO> getTodaySentiment() {
        log.info("获取今日情绪指数");
        SentimentIndexDTO sentimentIndex = newsService.getTodaySentimentIndex();
        return Result.success(sentimentIndex);
    }

    /**
     * 手动触发新闻采集
     * 
     * @return 触发结果消息
     */
    @PostMapping("/collect")
    public Result<String> triggerCollect() {
        log.info("手动触发新闻采集");
        try {
            newsCollectorScheduler.manualCollect();
            return Result.success("新闻采集任务已触发");
        } catch (Exception e) {
            log.error("触发新闻采集失败", e);
            return Result.fail("触发新闻采集失败: " + e.getMessage());
        }
    }
}
