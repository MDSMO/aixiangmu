package com.crypto.service.impl;

import com.crypto.dto.ComprehensiveAnalysisDtos.*;
import com.crypto.dto.PortfolioDtos.CoinHolding;
import com.crypto.dto.PortfolioDtos.PortfolioForAIDTO;
import com.crypto.entity.ComprehensiveReport;
import com.crypto.entity.News;
import com.crypto.repository.ComprehensiveReportRepository;
import com.crypto.service.ComprehensiveAnalysisService;
import com.crypto.service.NewsService;
import com.crypto.service.PortfolioService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.crypto.service.DifyService;
import com.crypto.service.model.AnalysisModels.FirstAnalysisResult;
import com.crypto.service.model.AnalysisModels.SecondAnalysisResult;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ComprehensiveAnalysisServiceImpl implements ComprehensiveAnalysisService {

    private final NewsService newsService;
    private final PortfolioService portfolioService;
    private final ComprehensiveReportRepository reportRepository;
    private final ObjectMapper objectMapper;
    private final DifyService difyService;

    @Override
    @Transactional
    public ComprehensiveReport executeAnalysis() {
        log.info("开始执行综合分析...");

        // 1. 获取今日已分析的新闻
        List<News> todayNews = newsService.getTodayAnalyzedNews();
        if (todayNews.isEmpty()) {
            log.warn("今日无已分析的新闻，跳过综合分析");
            return null;
        }
        log.info("获取到 {} 条今日已分析新闻", todayNews.size());

        // 2. 获取当前持仓
        PortfolioForAIDTO portfolio = portfolioService.getPortfolioForAI();
        List<CoinHolding> holdings = portfolio.getHoldings();
        Set<String> holdingCoins = holdings.stream()
                .map(CoinHolding::getCoinType)
                .collect(Collectors.toSet());
        log.info("当前持仓币种: {}", holdingCoins);

        // 3. 尝试调用 Dify 进行两次 AI 分析
        try {
            return executeAnalysisWithDify(todayNews, portfolio, holdings, holdingCoins);
        } catch (Exception e) {
            log.warn("Dify AI 分析失败，回退到本地算法: {}", e.getMessage());
            return executeAnalysisWithLocalAlgorithm(todayNews, portfolio, holdings, holdingCoins);
        }
    }

    /**
     * 使用 Dify AI 进行两次综合分析
     */
    private ComprehensiveReport executeAnalysisWithDify(List<News> todayNews, PortfolioForAIDTO portfolio,
                                                         List<CoinHolding> holdings, Set<String> holdingCoins) {
        log.info("=== 开始 Dify AI 两次综合分析 ===");

        // 第一次分析：对新闻做情感与影响分析
        log.info(">>> 第一次 Dify 分析：新闻情感与影响分析，新闻数量: {}", todayNews.size());
        FirstAnalysisResult firstResult = difyService.analyzeNews(todayNews);
        log.info("第一次分析完成: summary={}", 
                firstResult.getSummary() != null ? firstResult.getSummary().substring(0, Math.min(100, firstResult.getSummary().length())) + "..." : "null");

        // 第二次分析：结合持仓生成调整建议
        log.info(">>> 第二次 Dify 分析：结合持仓生成调整建议");
        SecondAnalysisResult secondResult = difyService.analyzePortfolio(firstResult, portfolio);
        log.info("第二次分析完成: conclusion={}", 
                secondResult.getConclusion() != null ? secondResult.getConclusion().substring(0, Math.min(100, secondResult.getConclusion().length())) + "..." : "null");

        // 从 Dify 结果构建报告
        return buildReportFromDifyResults(firstResult, secondResult, todayNews, holdings, holdingCoins);
    }

    /**
     * 从 Dify 分析结果构建综合报告
     */
    private ComprehensiveReport buildReportFromDifyResults(FirstAnalysisResult firstResult, 
                                                            SecondAnalysisResult secondResult,
                                                            List<News> todayNews,
                                                            List<CoinHolding> holdings,
                                                            Set<String> holdingCoins) {
        // 从第一次分析结果提取币种分析
        List<CoinAnalysis> coinAnalyses = buildCoinAnalysesFromFirstResult(firstResult, todayNews, holdings);
        
        // 从第二次分析结果提取风险预警
        List<RiskWarning> riskWarnings = buildRiskWarningsFromSecondResult(secondResult);
        
        // 从第二次分析结果提取调整建议（需要类型转换）
        List<AdjustmentSuggestion> suggestions = convertAdjustmentSuggestions(secondResult.getAdjustmentSuggestions());
        
        // 识别新币推荐（仍使用本地算法，因为 Dify 可能没有这个功能）
        List<CoinRecommendation> recommendations = identifyNewCoinRecommendations(todayNews, holdingCoins);
        
        // 健康评分：优先使用 Dify 返回的评分
        int healthScore = 70;
        if (secondResult.getPortfolioAssessment() != null && secondResult.getPortfolioAssessment().getScore() != null) {
            healthScore = secondResult.getPortfolioAssessment().getScore();
        } else {
            healthScore = calculateHealthScore(coinAnalyses, riskWarnings);
        }
        
        // 生成摘要：结合 Dify 的结论
        String summary = buildSummaryFromDifyResults(firstResult, secondResult, coinAnalyses, recommendations, riskWarnings, healthScore);

        // 保存报告
        ComprehensiveReport report = ComprehensiveReport.builder()
                .reportDate(LocalDate.now())
                .healthScore(healthScore)
                .status("PENDING")
                .holdingAnalysesJson(toJson(coinAnalyses))
                .recommendationsJson(toJson(recommendations))
                .suggestionsJson(toJson(suggestions))
                .riskWarningsJson(toJson(riskWarnings))
                .summary(summary)
                .build();

        report = reportRepository.save(report);
        log.info("Dify AI 综合分析报告已保存，ID: {}", report.getId());

        return report;
    }

    /**
     * 从第一次分析结果构建币种分析
     */
    private List<CoinAnalysis> buildCoinAnalysesFromFirstResult(FirstAnalysisResult firstResult, 
                                                                  List<News> todayNews,
                                                                  List<CoinHolding> holdings) {
        List<CoinAnalysis> analyses = new ArrayList<>();
        
        for (CoinHolding holding : holdings) {
            String coinType = holding.getCoinType().toUpperCase();
            
            // 从 Dify 的 coinSentimentSummary 获取情感数据
            Double avgSentiment = 0.0;
            if (firstResult.getCoinSentimentSummary() != null) {
                var summary = firstResult.getCoinSentimentSummary().get(coinType);
                if (summary != null) {
                    // 根据正负中性数量计算加权平均
                    int total = summary.getPositive() + summary.getNegative() + summary.getNeutral();
                    if (total > 0) {
                        avgSentiment = (summary.getPositive() * 3.0 - summary.getNegative() * 3.0) / total;
                    }
                }
            }
            
            // 获取相关新闻摘要
            List<String> summaries = todayNews.stream()
                    .filter(news -> {
                        String relatedCoins = news.getRelatedCoins();
                        if (relatedCoins == null) return false;
                        return Arrays.stream(relatedCoins.split(","))
                                .map(String::trim)
                                .map(String::toUpperCase)
                                .anyMatch(c -> c.equals(coinType));
                    })
                    .map(news -> news.getSummary() != null ? news.getSummary() : news.getTitle())
                    .limit(5)
                    .collect(Collectors.toList());
            
            int newsCount = (int) todayNews.stream()
                    .filter(news -> {
                        String relatedCoins = news.getRelatedCoins();
                        if (relatedCoins == null) return false;
                        return Arrays.stream(relatedCoins.split(","))
                                .map(String::trim)
                                .map(String::toUpperCase)
                                .anyMatch(c -> c.equals(coinType));
                    })
                    .count();
            
            analyses.add(CoinAnalysis.builder()
                    .coinType(holding.getCoinType())
                    .averageSentiment(avgSentiment)
                    .newsCount(newsCount)
                    .newsSummaries(summaries)
                    .currentHolding(holding.getAmount())
                    .currentPercentage(holding.getPercentage())
                    .hasRisk(avgSentiment < 0)
                    .build());
        }
        
        return analyses;
    }

    /**
     * 从第二次分析结果构建风险预警
     */
    private List<RiskWarning> buildRiskWarningsFromSecondResult(SecondAnalysisResult secondResult) {
        if (secondResult.getRiskWarnings() == null || secondResult.getRiskWarnings().isEmpty()) {
            return new ArrayList<>();
        }
        
        return secondResult.getRiskWarnings().stream()
                .map(difyWarning -> RiskWarning.builder()
                        .coinType("PORTFOLIO") // Dify 的风险预警可能是整体的
                        .level(difyWarning.getLevel())
                        .description(difyWarning.getDescription())
                        .sentimentScore(0.0) // Dify 可能不返回具体分数
                        .build())
                .collect(Collectors.toList());
    }

    /**
     * 将 ReportDtos.AdjustmentSuggestion 转换为 ComprehensiveAnalysisDtos.AdjustmentSuggestion
     */
    private List<AdjustmentSuggestion> convertAdjustmentSuggestions(
            List<com.crypto.dto.ReportDtos.AdjustmentSuggestion> difysuggestions) {
        if (difysuggestions == null || difysuggestions.isEmpty()) {
            return new ArrayList<>();
        }
        
        return difysuggestions.stream()
                .map(s -> AdjustmentSuggestion.builder()
                        .coinType(s.getCoinType())
                        .action(s.getAction())
                        .reason(s.getReason())
                        .confidence(priorityToConfidence(s.getPriority()))
                        .build())
                .collect(Collectors.toList());
    }

    /**
     * 将优先级转换为置信度
     */
    private Double priorityToConfidence(String priority) {
        if (priority == null) return 0.5;
        switch (priority.toUpperCase()) {
            case "HIGH": return 0.9;
            case "MEDIUM": return 0.7;
            case "LOW": return 0.5;
            default: return 0.5;
        }
    }

    /**
     * 从 Dify 结果构建摘要
     */
    private String buildSummaryFromDifyResults(FirstAnalysisResult firstResult, SecondAnalysisResult secondResult,
                                                List<CoinAnalysis> coinAnalyses, List<CoinRecommendation> recommendations,
                                                List<RiskWarning> riskWarnings, int healthScore) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("今日综合分析报告 (AI增强) - 健康评分: %d/100\n\n", healthScore));
        
        // Dify 第一次分析摘要
        if (firstResult.getSummary() != null && !firstResult.getSummary().isEmpty()) {
            sb.append("【AI 新闻分析摘要】\n");
            sb.append(firstResult.getSummary()).append("\n\n");
        }
        
        // Dify 第二次分析结论
        if (secondResult.getConclusion() != null && !secondResult.getConclusion().isEmpty()) {
            sb.append("【AI 持仓评估结论】\n");
            sb.append(secondResult.getConclusion()).append("\n\n");
        }
        
        // 持仓评估
        if (secondResult.getPortfolioAssessment() != null) {
            sb.append("【持仓评估】\n");
            sb.append(String.format("- 整体评级: %s\n", secondResult.getPortfolioAssessment().getOverallRating()));
            if (secondResult.getPortfolioAssessment().getComment() != null) {
                sb.append(String.format("- 评语: %s\n", secondResult.getPortfolioAssessment().getComment()));
            }
            sb.append("\n");
        }
        
        // 风险预警
        if (!riskWarnings.isEmpty()) {
            sb.append("【风险预警】\n");
            for (RiskWarning warning : riskWarnings) {
                sb.append(String.format("- [%s] %s\n", warning.getLevel(), warning.getDescription()));
            }
            sb.append("\n");
        }
        
        // 新币推荐
        if (!recommendations.isEmpty()) {
            sb.append("【新币推荐】\n");
            for (CoinRecommendation rec : recommendations) {
                sb.append(String.format("- %s: 情感分数 %.2f - %s\n", rec.getCoinType(), rec.getSentimentScore(), rec.getReason()));
            }
        }
        
        return sb.toString();
    }

    /**
     * 使用本地算法进行综合分析（作为 Dify 失败时的回退方案）
     */
    private ComprehensiveReport executeAnalysisWithLocalAlgorithm(List<News> todayNews, PortfolioForAIDTO portfolio,
                                                                    List<CoinHolding> holdings, Set<String> holdingCoins) {
        log.info("=== 使用本地算法进行综合分析 ===");

        // 3. 过滤持仓相关新闻并分析
        List<News> holdingRelatedNews = filterHoldingRelatedNews(todayNews, holdings);
        log.info("持仓相关新闻: {} 条", holdingRelatedNews.size());

        // 4. 生成币种分析
        List<CoinAnalysis> coinAnalyses = generateCoinAnalyses(holdingRelatedNews, holdings);

        // 5. 生成风险预警
        List<RiskWarning> riskWarnings = generateRiskWarnings(coinAnalyses);
        log.info("生成风险预警: {} 条", riskWarnings.size());

        // 6. 识别新币推荐
        List<CoinRecommendation> recommendations = identifyNewCoinRecommendations(todayNews, holdingCoins);
        log.info("新币推荐: {} 个", recommendations.size());

        // 7. 生成调整建议
        List<AdjustmentSuggestion> suggestions = generateAdjustmentSuggestions(coinAnalyses, recommendations);
        log.info("调整建议: {} 条", suggestions.size());

        // 8. 计算健康评分
        int healthScore = calculateHealthScore(coinAnalyses, riskWarnings);
        log.info("健康评分: {}", healthScore);

        // 9. 生成摘要
        String summary = generateSummary(coinAnalyses, recommendations, riskWarnings, healthScore);

        // 10. 保存报告
        ComprehensiveReport report = ComprehensiveReport.builder()
                .reportDate(LocalDate.now())
                .healthScore(healthScore)
                .status("PENDING")
                .holdingAnalysesJson(toJson(coinAnalyses))
                .recommendationsJson(toJson(recommendations))
                .suggestionsJson(toJson(suggestions))
                .riskWarningsJson(toJson(riskWarnings))
                .summary(summary)
                .build();

        report = reportRepository.save(report);
        log.info("本地算法综合分析报告已保存，ID: {}", report.getId());

        return report;
    }


    @Override
    public List<News> filterHoldingRelatedNews(List<News> newsList, List<CoinHolding> holdings) {
        if (newsList == null || newsList.isEmpty() || holdings == null || holdings.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> holdingCoins = holdings.stream()
                .map(h -> h.getCoinType().toUpperCase())
                .collect(Collectors.toSet());

        return newsList.stream()
                .filter(news -> {
                    String relatedCoins = news.getRelatedCoins();
                    if (relatedCoins == null || relatedCoins.isEmpty()) {
                        return false;
                    }
                    return Arrays.stream(relatedCoins.split(","))
                            .map(String::trim)
                            .map(String::toUpperCase)
                            .anyMatch(holdingCoins::contains);
                })
                .collect(Collectors.toList());
    }

    @Override
    public Double calculateCoinSentiment(List<News> newsList, String coinType) {
        if (newsList == null || newsList.isEmpty() || coinType == null) {
            return 0.0;
        }

        String upperCoinType = coinType.toUpperCase();
        List<Integer> scores = newsList.stream()
                .filter(news -> {
                    String relatedCoins = news.getRelatedCoins();
                    if (relatedCoins == null) return false;
                    return Arrays.stream(relatedCoins.split(","))
                            .map(String::trim)
                            .map(String::toUpperCase)
                            .anyMatch(c -> c.equals(upperCoinType));
                })
                .map(News::getSentimentScore)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

        if (scores.isEmpty()) {
            return 0.0;
        }

        return scores.stream().mapToInt(Integer::intValue).average().orElse(0.0);
    }

    @Override
    public List<RiskWarning> generateRiskWarnings(List<CoinAnalysis> coinAnalyses) {
        if (coinAnalyses == null || coinAnalyses.isEmpty()) {
            return Collections.emptyList();
        }

        return coinAnalyses.stream()
                .filter(analysis -> analysis.getAverageSentiment() != null && analysis.getAverageSentiment() < 0)
                .map(analysis -> {
                    String level;
                    if (analysis.getAverageSentiment() <= -3) {
                        level = "HIGH";
                    } else if (analysis.getAverageSentiment() <= -1) {
                        level = "MEDIUM";
                    } else {
                        level = "LOW";
                    }

                    return RiskWarning.builder()
                            .coinType(analysis.getCoinType())
                            .level(level)
                            .sentimentScore(analysis.getAverageSentiment())
                            .description(String.format("%s 近期新闻情绪偏负面，平均情感分数 %.2f，建议关注风险",
                                    analysis.getCoinType(), analysis.getAverageSentiment()))
                            .build();
                })
                .collect(Collectors.toList());
    }

    @Override
    public List<CoinRecommendation> identifyNewCoinRecommendations(List<News> newsList, Set<String> holdingCoins) {
        if (newsList == null || newsList.isEmpty()) {
            return Collections.emptyList();
        }

        Set<String> upperHoldingCoins = holdingCoins == null ? Collections.emptySet() :
                holdingCoins.stream().map(String::toUpperCase).collect(Collectors.toSet());

        // 收集所有非持仓币种及其新闻
        Map<String, List<News>> coinNewsMap = new HashMap<>();
        for (News news : newsList) {
            String relatedCoins = news.getRelatedCoins();
            if (relatedCoins == null || relatedCoins.isEmpty()) continue;

            Arrays.stream(relatedCoins.split(","))
                    .map(String::trim)
                    .map(String::toUpperCase)
                    .filter(coin -> !coin.isEmpty() && !upperHoldingCoins.contains(coin))
                    .forEach(coin -> coinNewsMap.computeIfAbsent(coin, k -> new ArrayList<>()).add(news));
        }

        // 计算每个币种的平均情感分数
        return coinNewsMap.entrySet().stream()
                .map(entry -> {
                    String coin = entry.getKey();
                    List<News> coinNews = entry.getValue();
                    double avgSentiment = coinNews.stream()
                            .map(News::getSentimentScore)
                            .filter(Objects::nonNull)
                            .mapToInt(Integer::intValue)
                            .average()
                            .orElse(0.0);

                    List<String> relatedNewsTitles = coinNews.stream()
                            .map(News::getTitle)
                            .limit(3)
                            .collect(Collectors.toList());

                    return CoinRecommendation.builder()
                            .coinType(coin)
                            .sentimentScore(avgSentiment)
                            .reason(String.format("近期 %d 条相关新闻，平均情感分数 %.2f", coinNews.size(), avgSentiment))
                            .relatedNews(relatedNewsTitles)
                            .build();
                })
                .filter(rec -> rec.getSentimentScore() > 2) // 只推荐情感分数 > 2 的
                .sorted((a, b) -> Double.compare(b.getSentimentScore(), a.getSentimentScore()))
                .limit(3) // 最多推荐3个
                .collect(Collectors.toList());
    }


    @Override
    public List<AdjustmentSuggestion> generateAdjustmentSuggestions(List<CoinAnalysis> coinAnalyses, List<CoinRecommendation> recommendations) {
        List<AdjustmentSuggestion> suggestions = new ArrayList<>();

        // 根据持仓分析生成建议
        if (coinAnalyses != null) {
            for (CoinAnalysis analysis : coinAnalyses) {
                String action;
                String reason;
                double confidence;

                Double sentiment = analysis.getAverageSentiment();
                if (sentiment == null) sentiment = 0.0;

                if (sentiment >= 3) {
                    action = "INCREASE";
                    reason = String.format("新闻情绪积极（%.2f），建议增持", sentiment);
                    confidence = Math.min(0.9, 0.5 + sentiment * 0.1);
                } else if (sentiment <= -2) {
                    action = "DECREASE";
                    reason = String.format("新闻情绪消极（%.2f），建议减持", sentiment);
                    confidence = Math.min(0.9, 0.5 + Math.abs(sentiment) * 0.1);
                } else {
                    action = "HOLD";
                    reason = String.format("新闻情绪中性（%.2f），建议持有观望", sentiment);
                    confidence = 0.6;
                }

                suggestions.add(AdjustmentSuggestion.builder()
                        .coinType(analysis.getCoinType())
                        .action(action)
                        .reason(reason)
                        .confidence(confidence)
                        .build());
            }
        }

        // 根据新币推荐生成NEW建议
        if (recommendations != null) {
            for (CoinRecommendation rec : recommendations) {
                suggestions.add(AdjustmentSuggestion.builder()
                        .coinType(rec.getCoinType())
                        .action("NEW")
                        .reason(String.format("新币推荐：%s", rec.getReason()))
                        .confidence(Math.min(0.8, 0.4 + rec.getSentimentScore() * 0.1))
                        .build());
            }
        }

        return suggestions;
    }

    @Override
    public int calculateHealthScore(List<CoinAnalysis> coinAnalyses, List<RiskWarning> riskWarnings) {
        // 基础分数 70
        int baseScore = 70;

        // 根据持仓分析调整
        if (coinAnalyses != null && !coinAnalyses.isEmpty()) {
            double avgSentiment = coinAnalyses.stream()
                    .map(CoinAnalysis::getAverageSentiment)
                    .filter(Objects::nonNull)
                    .mapToDouble(Double::doubleValue)
                    .average()
                    .orElse(0.0);

            // 情感分数影响：每1分影响3分健康分
            baseScore += (int) (avgSentiment * 3);
        }

        // 根据风险预警扣分
        if (riskWarnings != null) {
            for (RiskWarning warning : riskWarnings) {
                switch (warning.getLevel()) {
                    case "HIGH":
                        baseScore -= 10;
                        break;
                    case "MEDIUM":
                        baseScore -= 5;
                        break;
                    case "LOW":
                        baseScore -= 2;
                        break;
                }
            }
        }

        // 确保分数在 0-100 范围内
        return Math.max(0, Math.min(100, baseScore));
    }

    @Override
    public ComprehensiveReportDTO getLatestReport() {
        return reportRepository.findTopByOrderByCreatedAtDesc()
                .map(this::convertToDTO)
                .orElse(null);
    }

    @Override
    public ComprehensiveReportDTO getReportById(Long id) {
        return reportRepository.findById(id)
                .map(this::convertToDTO)
                .orElse(null);
    }

    @Override
    public List<ComprehensiveReportDTO> getReportList(int limit) {
        return reportRepository.findAllByOrderByCreatedAtDesc(PageRequest.of(0, limit))
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    // ========== 私有辅助方法 ==========

    private List<CoinAnalysis> generateCoinAnalyses(List<News> holdingRelatedNews, List<CoinHolding> holdings) {
        List<CoinAnalysis> analyses = new ArrayList<>();

        for (CoinHolding holding : holdings) {
            String coinType = holding.getCoinType();
            Double avgSentiment = calculateCoinSentiment(holdingRelatedNews, coinType);

            List<String> summaries = holdingRelatedNews.stream()
                    .filter(news -> {
                        String relatedCoins = news.getRelatedCoins();
                        if (relatedCoins == null) return false;
                        return Arrays.stream(relatedCoins.split(","))
                                .map(String::trim)
                                .map(String::toUpperCase)
                                .anyMatch(c -> c.equals(coinType.toUpperCase()));
                    })
                    .map(news -> news.getSummary() != null ? news.getSummary() : news.getTitle())
                    .limit(5)
                    .collect(Collectors.toList());

            int newsCount = (int) holdingRelatedNews.stream()
                    .filter(news -> {
                        String relatedCoins = news.getRelatedCoins();
                        if (relatedCoins == null) return false;
                        return Arrays.stream(relatedCoins.split(","))
                                .map(String::trim)
                                .map(String::toUpperCase)
                                .anyMatch(c -> c.equals(coinType.toUpperCase()));
                    })
                    .count();

            analyses.add(CoinAnalysis.builder()
                    .coinType(coinType)
                    .averageSentiment(avgSentiment)
                    .newsCount(newsCount)
                    .newsSummaries(summaries)
                    .currentHolding(holding.getAmount())
                    .currentPercentage(holding.getPercentage())
                    .hasRisk(avgSentiment < 0)
                    .build());
        }

        return analyses;
    }

    private String generateSummary(List<CoinAnalysis> coinAnalyses, List<CoinRecommendation> recommendations,
                                   List<RiskWarning> riskWarnings, int healthScore) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("今日综合分析报告 - 健康评分: %d/100\n\n", healthScore));

        if (!coinAnalyses.isEmpty()) {
            sb.append("【持仓分析】\n");
            for (CoinAnalysis analysis : coinAnalyses) {
                sb.append(String.format("- %s: 情感分数 %.2f, 相关新闻 %d 条\n",
                        analysis.getCoinType(), analysis.getAverageSentiment(), analysis.getNewsCount()));
            }
            sb.append("\n");
        }

        if (!riskWarnings.isEmpty()) {
            sb.append("【风险预警】\n");
            for (RiskWarning warning : riskWarnings) {
                sb.append(String.format("- [%s] %s: %s\n", warning.getLevel(), warning.getCoinType(), warning.getDescription()));
            }
            sb.append("\n");
        }

        if (!recommendations.isEmpty()) {
            sb.append("【新币推荐】\n");
            for (CoinRecommendation rec : recommendations) {
                sb.append(String.format("- %s: 情感分数 %.2f - %s\n", rec.getCoinType(), rec.getSentimentScore(), rec.getReason()));
            }
        }

        return sb.toString();
    }

    private ComprehensiveReportDTO convertToDTO(ComprehensiveReport report) {
        return ComprehensiveReportDTO.builder()
                .id(report.getId())
                .createdAt(report.getCreatedAt())
                .healthScore(report.getHealthScore())
                .status(report.getStatus())
                .holdingAnalyses(fromJson(report.getHoldingAnalysesJson(), new TypeReference<List<CoinAnalysis>>() {}))
                .recommendations(fromJson(report.getRecommendationsJson(), new TypeReference<List<CoinRecommendation>>() {}))
                .suggestions(fromJson(report.getSuggestionsJson(), new TypeReference<List<AdjustmentSuggestion>>() {}))
                .riskWarnings(fromJson(report.getRiskWarningsJson(), new TypeReference<List<RiskWarning>>() {}))
                .summary(report.getSummary())
                .build();
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.error("JSON序列化失败", e);
            return "[]";
        }
    }

    private <T> T fromJson(String json, TypeReference<T> typeRef) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (JsonProcessingException e) {
            log.error("JSON反序列化失败", e);
            return null;
        }
    }
}
