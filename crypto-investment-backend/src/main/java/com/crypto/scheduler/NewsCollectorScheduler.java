package com.crypto.scheduler;

import com.crypto.entity.News;
import com.crypto.service.DifyService;
import com.crypto.service.NewsService;
import com.crypto.service.RssService;
import com.crypto.service.RssService.RssNewsItem;
import com.crypto.service.model.AnalysisModels.NewsAnalysisResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 新闻采集定时任务
 * 
 * 每10分钟从RSS源获取新闻，去重后调用Dify Workflow进行AI分析，
 * 并将结果保存到数据库。
 * 
 * Requirements: 1.1, 1.2, 1.3, 1.4, 2.4, 2.5
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class NewsCollectorScheduler {

    private static final int MAX_RETRY = 3;

    private final RssService rssService;
    private final NewsService newsService;
    private final DifyService difyService;

    /**
     * 每10分钟执行一次新闻采集和分析
     * Requirements: 1.1
     */
    @Scheduled(fixedRate = 600000)
    public void collectAndAnalyzeNews() {
        log.info("开始执行定时新闻采集任务...");
        executeCollectAndAnalyze();
    }

    /**
     * 手动触发新闻采集
     */
    public void manualCollect() {
        log.info("手动触发新闻采集...");
        executeCollectAndAnalyze();
    }

    /**
     * 执行新闻采集和分析的完整流程
     * 
     * 流程：
     * 1. 从RSS源获取新闻列表
     * 2. 对每条新闻进行去重检查
     * 3. 新URL创建PENDING状态的News实体
     * 4. 调用Dify Workflow进行AI分析
     * 5. 更新News实体状态为ANALYZED或FAILED
     */
    private void executeCollectAndAnalyze() {
        try {
            // Step 1: 从所有RSS源获取新闻
            List<RssNewsItem> rssItems = rssService.fetchAllNews();
            log.info("从RSS源获取了 {} 条新闻", rssItems.size());

            if (rssItems.isEmpty()) {
                log.info("无新闻需要处理");
                return;
            }

            int savedCount = 0;
            int analyzedCount = 0;
            int failedCount = 0;

            // Step 2-5: 处理每条新闻
            for (RssNewsItem item : rssItems) {
                try {
                    // Step 2 & 3: 去重并保存（如果URL已存在则返回null）
                    News news = newsService.saveIfNotExists(item);
                    
                    if (news == null) {
                        // URL已存在，跳过
                        log.debug("新闻URL已存在，跳过: {}", item.getUrl());
                        continue;
                    }
                    
                    savedCount++;
                    log.info("保存新新闻: {} - {}", news.getId(), news.getTitle());

                    // Step 4 & 5: 调用Dify分析并更新状态
                    analyzeNewsWithRetry(news);
                    analyzedCount++;

                } catch (Exception e) {
                    failedCount++;
                    log.error("处理新闻失败: {} - {}", item.getUrl(), e.getMessage());
                }
            }

            log.info("新闻采集完成: 新增 {} 条, 分析成功 {} 条, 失败 {} 条", 
                    savedCount, analyzedCount, failedCount);

        } catch (Exception e) {
            log.error("新闻采集任务执行失败", e);
        }
    }

    /**
     * 带重试的新闻分析
     * 
     * @param news 待分析的新闻实体
     */
    private void analyzeNewsWithRetry(News news) {
        int retryCount = 0;
        boolean success = false;

        while (retryCount < MAX_RETRY && !success) {
            try {
                // 调用Dify Workflow API分析新闻
                NewsAnalysisResult result = difyService.analyzeNewsUrl(news.getUrl());
                
                // 更新新闻实体，状态变为ANALYZED
                newsService.updateAnalysisResult(news.getId(), result);
                
                log.info("新闻分析成功: {} - 情感分数: {}", 
                        news.getId(), result.getSentimentScore());
                success = true;

            } catch (Exception e) {
                retryCount++;
                log.warn("新闻分析失败，第 {} 次重试: {} - {}", 
                        retryCount, news.getId(), e.getMessage());
                
                if (retryCount >= MAX_RETRY) {
                    // 达到最大重试次数，标记为失败
                    log.error("新闻分析最终失败: {} - {}", news.getId(), e.getMessage());
                    newsService.markAsFailed(news.getId(), e.getMessage());
                }
            }
        }
    }
}
