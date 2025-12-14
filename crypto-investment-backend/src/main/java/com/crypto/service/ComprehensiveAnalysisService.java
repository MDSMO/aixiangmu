package com.crypto.service;

import com.crypto.dto.ComprehensiveAnalysisDtos.*;
import com.crypto.dto.PortfolioDtos.CoinHolding;
import com.crypto.entity.ComprehensiveReport;
import com.crypto.entity.News;

import java.util.List;
import java.util.Set;

/**
 * 综合分析服务接口
 */
public interface ComprehensiveAnalysisService {

    /**
     * 执行综合分析
     * @return 生成的综合报告
     */
    ComprehensiveReport executeAnalysis();

    /**
     * 过滤持仓相关新闻
     * @param newsList 新闻列表
     * @param holdings 持仓列表
     * @return 与持仓相关的新闻
     */
    List<News> filterHoldingRelatedNews(List<News> newsList, List<CoinHolding> holdings);

    /**
     * 计算币种情感均值
     * @param newsList 新闻列表
     * @param coinType 币种
     * @return 平均情感分数
     */
    Double calculateCoinSentiment(List<News> newsList, String coinType);

    /**
     * 生成风险预警
     * @param coinAnalyses 币种分析列表
     * @return 风险预警列表
     */
    List<RiskWarning> generateRiskWarnings(List<CoinAnalysis> coinAnalyses);

    /**
     * 识别新币推荐
     * @param newsList 新闻列表
     * @param holdingCoins 当前持仓币种集合
     * @return 新币推荐列表（最多3个）
     */
    List<CoinRecommendation> identifyNewCoinRecommendations(List<News> newsList, Set<String> holdingCoins);

    /**
     * 生成调整建议
     * @param coinAnalyses 币种分析列表
     * @param recommendations 新币推荐列表
     * @return 调整建议列表
     */
    List<AdjustmentSuggestion> generateAdjustmentSuggestions(List<CoinAnalysis> coinAnalyses, List<CoinRecommendation> recommendations);

    /**
     * 计算健康评分
     * @param coinAnalyses 币种分析列表
     * @param riskWarnings 风险预警列表
     * @return 健康评分 0-100
     */
    int calculateHealthScore(List<CoinAnalysis> coinAnalyses, List<RiskWarning> riskWarnings);

    /**
     * 获取最新报告
     * @return 最新的综合报告DTO
     */
    ComprehensiveReportDTO getLatestReport();

    /**
     * 根据ID获取报告
     * @param id 报告ID
     * @return 综合报告DTO
     */
    ComprehensiveReportDTO getReportById(Long id);

    /**
     * 获取报告列表
     * @param limit 数量限制
     * @return 报告列表
     */
    List<ComprehensiveReportDTO> getReportList(int limit);
}
