package com.crypto.service;

import com.crypto.dto.NewsDtos.NewsDTO;
import com.crypto.dto.NewsDtos.SentimentIndexDTO;
import com.crypto.entity.News;
import com.crypto.service.RssService.RssNewsItem;
import com.crypto.service.model.AnalysisModels.NewsAnalysisResult;

import java.util.List;

/**
 * 新闻业务逻辑服务接口
 */
public interface NewsService {

    /**
     * 保存新闻（去重），如果URL已存在则跳过
     * @param item RSS新闻条目
     * @return 保存的News实体，如果已存在则返回null
     */
    News saveIfNotExists(RssNewsItem item);

    /**
     * 更新新闻的AI分析结果
     * @param newsId 新闻ID
     * @param result AI分析结果
     */
    void updateAnalysisResult(Long newsId, NewsAnalysisResult result);

    /**
     * 将新闻标记为分析失败
     * @param newsId 新闻ID
     * @param errorMessage 错误信息
     */
    void markAsFailed(Long newsId, String errorMessage);

    /**
     * 获取最新新闻列表
     * @param limit 返回数量限制
     * @return 新闻DTO列表
     */
    List<NewsDTO> getLatestNews(int limit);

    /**
     * 获取今日情绪指数
     * @return 情绪指数DTO
     */
    SentimentIndexDTO getTodaySentimentIndex();

    /**
     * 获取待处理的新闻列表
     * @return 状态为PENDING的新闻列表
     */
    List<News> getPendingNews();

    /**
     * 获取今日已分析的新闻列表
     * @return 状态为ANALYZED的今日新闻列表
     */
    List<News> getTodayAnalyzedNews();
}
