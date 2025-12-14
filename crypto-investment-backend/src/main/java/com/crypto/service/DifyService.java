package com.crypto.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.TypeReference;
import com.crypto.dto.ReportDtos.AdjustmentSuggestion;
import com.crypto.entity.News;
import com.crypto.dto.PortfolioDtos.PortfolioForAIDTO;
import com.crypto.service.model.AnalysisModels.FirstAnalysisResult;
import com.crypto.service.model.AnalysisModels.NewsAnalysisResult;
import com.crypto.service.model.AnalysisModels.SecondAnalysisResult;
import com.crypto.service.model.DifyModels.DifyCollectResponse;
import com.crypto.service.model.DifyModels.DifyRequest;
import com.crypto.service.model.DifyModels.DifyWorkflowRequest;
import com.crypto.service.model.DifyModels.DifyWorkflowResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class DifyService {

    private final WebClient difyWebClient;

    @Value("${dify.api-key}")
    private String apiKey;

    @Value("${dify.workflow-api-key:${dify.api-key}}")
    private String workflowApiKey;

    @Value("${dify.first-analysis-api-key:${dify.api-key}}")
    private String firstAnalysisApiKey;

    @Value("${dify.second-analysis-api-key:${dify.api-key}}")
    private String secondAnalysisApiKey;

    public DifyService(@Qualifier("difyWebClient") WebClient difyWebClient) {
        this.difyWebClient = difyWebClient;
    }

    // ==================== Workflow API Methods ====================

    /**
     * 调用 Dify Workflow API 分析新闻 URL
     * 
     * @param newsUrl 新闻URL
     * @return 新闻分析结果
     * @throws RuntimeException 如果API调用失败或响应解析失败
     */
    public NewsAnalysisResult analyzeNewsUrl(String newsUrl) {
        log.info("开始调用 Dify Workflow 分析新闻: {}", newsUrl);

        // 构建请求 - 使用 "url" 作为输入变量名（与 Dify Workflow 配置一致）
        Map<String, Object> inputs = new HashMap<>();
        inputs.put("url", newsUrl);

        DifyWorkflowRequest request = DifyWorkflowRequest.builder()
                .inputs(inputs)
                .responseMode("blocking")
                .user("system")
                .build();

        // 调用 Workflow API
        String json = postWorkflowToDify("/workflows/run", request);
        log.debug("Dify Workflow 响应: {}", json);

        // 解析响应
        DifyWorkflowResponse response = parseWorkflowResponse(json);

        // 检查执行状态
        if (response.getData() == null) {
            throw new RuntimeException("Dify Workflow 响应数据为空");
        }

        String status = response.getData().getStatus();
        if (!"succeeded".equals(status)) {
            String error = response.getData().getError();
            throw new RuntimeException("Dify Workflow 执行失败: " + (error != null ? error : status));
        }

        // 从 outputs 中提取分析结果
        return extractNewsAnalysisResult(response.getData().getOutputs());
    }

    /**
     * 解析 Dify Workflow 响应 JSON
     * 
     * @param json 响应JSON字符串
     * @return 解析后的响应对象
     * @throws RuntimeException 如果JSON格式错误
     */
    public DifyWorkflowResponse parseWorkflowResponse(String json) {
        if (json == null || json.trim().isEmpty()) {
            throw new RuntimeException("Dify Workflow 响应为空");
        }

        try {
            return JSON.parseObject(json, DifyWorkflowResponse.class);
        } catch (Exception e) {
            log.error("解析 Dify Workflow 响应失败: {}", json, e);
            throw new RuntimeException("Dify Workflow 响应JSON格式错误: " + e.getMessage(), e);
        }
    }

    /**
     * 从 Workflow outputs 中提取新闻分析结果
     * 对于缺失的字段使用默认值
     * 
     * 支持多种格式：
     * 1. outputs 直接包含字段
     * 2. outputs 包含 text/result/output 字段，值是 JSON 字符串
     * 3. outputs 的某个字段值是包含分析结果的 JSON 字符串
     * 
     * @param outputs Workflow 输出的 Map
     * @return 新闻分析结果
     */
    public NewsAnalysisResult extractNewsAnalysisResult(Map<String, Object> outputs) {
        if (outputs == null || outputs.isEmpty()) {
            log.warn("Dify outputs 为空，使用默认值");
            return createDefaultResult();
        }

        log.info("Dify outputs 原始数据: {}", JSON.toJSONString(outputs));
        log.info("Dify outputs 字段列表: {}", outputs.keySet());

        // 常见的输出字段名列表
        String[] possibleFields = {"text", "result", "output", "answer", "response", "data", "content"};
        
        // 1. 尝试从常见字段解析 JSON
        for (String fieldName : possibleFields) {
            Object fieldValue = outputs.get(fieldName);
            if (fieldValue != null) {
                String valueStr = fieldValue.toString().trim();
                log.info("检查字段 '{}': {}", fieldName, valueStr.length() > 200 ? valueStr.substring(0, 200) + "..." : valueStr);
                
                if (looksLikeJson(valueStr)) {
                    log.info("从 '{}' 字段解析 JSON", fieldName);
                    NewsAnalysisResult parsed = parseFromJsonString(valueStr);
                    if (isValidResult(parsed)) {
                        return parsed;
                    }
                }
            }
        }

        // 2. 遍历所有字段，找到包含 JSON 的字段
        for (Map.Entry<String, Object> entry : outputs.entrySet()) {
            String key = entry.getKey();
            Object value = entry.getValue();
            if (value != null) {
                String valueStr = value.toString().trim();
                log.debug("检查字段 '{}' (类型: {}): {}", key, value.getClass().getSimpleName(), 
                        valueStr.length() > 100 ? valueStr.substring(0, 100) + "..." : valueStr);
                
                if (looksLikeJson(valueStr)) {
                    log.info("从 '{}' 字段解析 JSON", key);
                    NewsAnalysisResult parsed = parseFromJsonString(valueStr);
                    if (isValidResult(parsed)) {
                        return parsed;
                    }
                }
            }
        }

        // 3. 尝试直接从 outputs Map 解析（如果 outputs 本身就是结果）
        log.info("尝试直接从 outputs Map 解析");
        NewsAnalysisResult directResult = parseFromMap(outputs);
        if (isValidResult(directResult)) {
            return directResult;
        }

        log.warn("无法从 Dify outputs 解析有效结果，使用默认值");
        return createDefaultResult();
    }

    /**
     * 检查字符串是否看起来像 JSON
     */
    private boolean looksLikeJson(String str) {
        if (str == null || str.isEmpty()) {
            return false;
        }
        str = str.trim();
        return (str.startsWith("{") && str.endsWith("}")) || 
               (str.startsWith("[") && str.endsWith("]"));
    }

    /**
     * 检查解析结果是否有效（至少有一个非空字段）
     */
    private boolean isValidResult(NewsAnalysisResult result) {
        if (result == null) {
            return false;
        }
        // 检查是否有有效的标题或摘要或非零分数
        boolean hasTitle = result.getTitle() != null && !result.getTitle().isEmpty();
        boolean hasSummary = result.getSummary() != null && !result.getSummary().isEmpty();
        boolean hasScore = result.getSentimentScore() != null && result.getSentimentScore() != 0;
        return hasTitle || hasSummary || hasScore;
    }

    /**
     * 从 JSON 字符串解析分析结果
     * 适配 Dify LLM 输出格式：
     * {"title": "...", "summary": "...", "coins": [...], "sentiment_score": N, "risk_level": "...", "advice": "..."}
     */
    private NewsAnalysisResult parseFromJsonString(String jsonStr) {
        try {
            // 清理可能的 markdown 标记
            String originalStr = jsonStr;
            jsonStr = jsonStr.trim();
            if (jsonStr.startsWith("```json")) {
                jsonStr = jsonStr.substring(7);
            }
            if (jsonStr.startsWith("```")) {
                jsonStr = jsonStr.substring(3);
            }
            if (jsonStr.endsWith("```")) {
                jsonStr = jsonStr.substring(0, jsonStr.length() - 3);
            }
            jsonStr = jsonStr.trim();

            log.debug("清理后的 JSON: {}", jsonStr);

            Map<String, Object> map = JSON.parseObject(jsonStr);
            if (map == null || map.isEmpty()) {
                log.warn("JSON 解析结果为空 Map: {}", jsonStr);
                return createDefaultResult();
            }
            
            log.info("JSON 解析成功，字段: {}", map.keySet());
            return parseFromMap(map);
        } catch (Exception e) {
            log.error("解析 JSON 字符串失败: {}, 错误: {}", jsonStr, e.getMessage());
            return createDefaultResult();
        }
    }

    /**
     * 从 Map 解析分析结果，适配多种字段名格式
     */
    private NewsAnalysisResult parseFromMap(Map<String, Object> map) {
        NewsAnalysisResult result = new NewsAnalysisResult();

        log.debug("parseFromMap 输入: {}", map);

        // title
        String title = getStringOrDefault(map, "title", "");
        result.setTitle(title);
        log.debug("解析 title: '{}'", title);

        // summary
        String summary = getStringOrDefault(map, "summary", "");
        result.setSummary(summary);
        log.debug("解析 summary: '{}'", summary);

        // sentimentScore - 支持 sentiment_score 和 sentimentScore
        Integer score = getIntegerOrDefault(map, "sentiment_score", null);
        log.debug("尝试 sentiment_score: {}", score);
        if (score == null) {
            score = getIntegerOrDefault(map, "sentimentScore", null);
            log.debug("尝试 sentimentScore: {}", score);
        }
        if (score == null) {
            score = getIntegerOrDefault(map, "score", 0);
            log.debug("尝试 score: {}", score);
        }
        result.setSentimentScore(score);

        // sentimentLabel - 从 risk_level 或 sentiment_score 推断
        String label = getStringOrDefault(map, "sentimentLabel", null);
        if (label == null) {
            // 根据 sentiment_score 推断 label
            if (score != null && score > 0) {
                label = "BULLISH";
            } else if (score != null && score < 0) {
                label = "BEARISH";
            } else {
                label = "NEUTRAL";
            }
        }
        result.setSentimentLabel(label);
        log.debug("解析 sentimentLabel: '{}'", label);

        // relatedCoins - 支持 coins 数组和 relatedCoins 字符串
        Object coinsObj = map.get("coins");
        log.debug("coins 字段值: {} (类型: {})", coinsObj, coinsObj != null ? coinsObj.getClass().getSimpleName() : "null");
        if (coinsObj != null) {
            if (coinsObj instanceof List) {
                List<?> coinsList = (List<?>) coinsObj;
                String coinsStr = String.join(",", coinsList.stream()
                        .map(Object::toString)
                        .toArray(String[]::new));
                result.setRelatedCoins(coinsStr);
                log.debug("解析 coins 数组: '{}'", coinsStr);
            } else {
                result.setRelatedCoins(coinsObj.toString());
            }
        } else {
            result.setRelatedCoins(getStringOrDefault(map, "relatedCoins", ""));
        }

        // suggestion - 支持 advice 和 suggestion
        String suggestion = getStringOrDefault(map, "advice", null);
        log.debug("尝试 advice: '{}'", suggestion);
        if (suggestion == null) {
            suggestion = getStringOrDefault(map, "suggestion", "");
            log.debug("尝试 suggestion: '{}'", suggestion);
        }
        result.setSuggestion(suggestion);

        log.info("最终解析结果: title='{}', score={}, label='{}', coins='{}', suggestion='{}'", 
                result.getTitle(), result.getSentimentScore(), 
                result.getSentimentLabel(), result.getRelatedCoins(),
                result.getSuggestion() != null && result.getSuggestion().length() > 50 
                    ? result.getSuggestion().substring(0, 50) + "..." : result.getSuggestion());

        return result;
    }

    private NewsAnalysisResult createDefaultResult() {
        NewsAnalysisResult result = new NewsAnalysisResult();
        result.setTitle("");
        result.setSummary("");
        result.setSentimentScore(0);
        result.setSentimentLabel("NEUTRAL");
        result.setRelatedCoins("");
        result.setSuggestion("");
        return result;
    }

    private String getStringOrDefault(Map<String, Object> map, String key, String defaultValue) {
        Object value = map.get(key);
        if (value == null) {
            return defaultValue;
        }
        return value.toString();
    }

    private Integer getIntegerOrDefault(Map<String, Object> map, String key, Integer defaultValue) {
        Object value = map.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    private String postWorkflowToDify(String path, DifyWorkflowRequest request) {
        // 打印请求内容用于调试
        String requestJson = JSON.toJSONString(request);
        log.info("Dify Workflow 请求: {}", requestJson);
        
        return difyWebClient.post()
                .uri(path)
                .header("Authorization", "Bearer " + workflowApiKey)
                .header("Content-Type", "application/json")
                .bodyValue(request)
                .retrieve()
                .onStatus(status -> status.is4xxClientError() || status.is5xxServerError(),
                        response -> response.bodyToMono(String.class)
                                .map(body -> {
                                    log.error("Dify API 错误响应: status={}, body={}", response.statusCode(), body);
                                    return new RuntimeException("Dify API 错误: " + response.statusCode() + " - " + body);
                                }))
                .bodyToMono(String.class)
                .block();
    }

    /**
     * 调用 Dify 智能体执行消息采集，返回结构化结果。
     * 这里假设 Dify 已配置好返回 DifyCollectResponse 结构。
     */
    public DifyCollectResponse collectMessages() {
        DifyRequest request = new DifyRequest();
        request.getInputs().put("action", "collect_messages");
        // 简单的自然语言 query，用于触发消息采集逻辑
        request.setQuery("collect latest crypto news for BTC, ETH, SOL");
        request.setResponse_mode("blocking");
        request.setUser("system");

        String json = postToDify("/chat-messages", request);
        log.debug("Dify collect response: {}", json);
        try {
            return JSON.parseObject(json, DifyCollectResponse.class);
        } catch (Exception e) {
            log.error("解析 Dify 响应失败", e);
            DifyCollectResponse failed = new DifyCollectResponse();
            failed.setSuccess(false);
            failed.setErrorMsg("解析 Dify 响应失败: " + e.getMessage());
            return failed;
        }
    }

    /**
     * 第一次分析：对新闻做情感与影响分析（使用 Workflow API）
     */
    public FirstAnalysisResult analyzeNews(List<News> newsList) {
        log.info("开始第一次 Dify Workflow 分析：新闻情感分析，新闻数量: {}", newsList.size());
        log.info("使用 API Key: {}...", firstAnalysisApiKey != null ? firstAnalysisApiKey.substring(0, Math.min(20, firstAnalysisApiKey.length())) : "null");

        // 构建请求 - 将新闻转换为精简格式（只保留关键字段，减少数据量）
        StringBuilder messagesBuilder = new StringBuilder();
        for (int i = 0; i < newsList.size(); i++) {
            News news = newsList.get(i);
            if (i > 0) messagesBuilder.append("\n---\n");
            messagesBuilder.append(String.format("[%d] %s\n币种: %s | 情感: %s(%d)\n%s",
                    news.getId(),
                    news.getTitle() != null ? news.getTitle() : "",
                    news.getRelatedCoins() != null ? news.getRelatedCoins() : "",
                    news.getSentimentLabel() != null ? news.getSentimentLabel() : "NEUTRAL",
                    news.getSentimentScore() != null ? news.getSentimentScore() : 0,
                    news.getSummary() != null ? news.getSummary() : ""));
        }

        Map<String, Object> inputs = new HashMap<>();
        inputs.put("messages", messagesBuilder.toString());

        DifyWorkflowRequest request = DifyWorkflowRequest.builder()
                .inputs(inputs)
                .responseMode("blocking")
                .user("system")
                .build();

        // 调用 Workflow API
        String json = postWorkflowWithApiKey("/workflows/run", request, firstAnalysisApiKey);
        log.debug("Dify 第一次分析响应: {}", json);

        // 解析响应
        DifyWorkflowResponse response = parseWorkflowResponse(json);

        if (response.getData() == null) {
            throw new RuntimeException("Dify 第一次分析响应数据为空");
        }

        String status = response.getData().getStatus();
        if (!"succeeded".equals(status)) {
            String error = response.getData().getError();
            throw new RuntimeException("Dify 第一次分析执行失败: " + (error != null ? error : status));
        }

        // 从 outputs 中提取结果
        return extractFirstAnalysisResult(response.getData().getOutputs());
    }

    /**
     * 第二次分析：结合持仓生成调整建议（使用 Workflow API）
     */
    public SecondAnalysisResult analyzePortfolio(FirstAnalysisResult firstResult, PortfolioForAIDTO portfolio) {
        log.info("开始第二次 Dify Workflow 分析：持仓调整建议");

        // 构建请求
        Map<String, Object> inputs = new HashMap<>();
        inputs.put("first_analysis", JSON.toJSONString(firstResult));
        inputs.put("portfolio", JSON.toJSONString(portfolio));

        DifyWorkflowRequest request = DifyWorkflowRequest.builder()
                .inputs(inputs)
                .responseMode("blocking")
                .user("system")
                .build();

        // 调用 Workflow API
        String json = postWorkflowWithApiKey("/workflows/run", request, secondAnalysisApiKey);
        log.debug("Dify 第二次分析响应: {}", json);

        // 解析响应
        DifyWorkflowResponse response = parseWorkflowResponse(json);

        if (response.getData() == null) {
            throw new RuntimeException("Dify 第二次分析响应数据为空");
        }

        String status = response.getData().getStatus();
        if (!"succeeded".equals(status)) {
            String error = response.getData().getError();
            throw new RuntimeException("Dify 第二次分析执行失败: " + (error != null ? error : status));
        }

        // 从 outputs 中提取结果
        return extractSecondAnalysisResult(response.getData().getOutputs());
    }

    /**
     * 从 Workflow outputs 中提取第一次分析结果
     */
    private FirstAnalysisResult extractFirstAnalysisResult(Map<String, Object> outputs) {
        if (outputs == null || outputs.isEmpty()) {
            log.warn("第一次分析 outputs 为空");
            return new FirstAnalysisResult();
        }

        log.info("第一次分析 outputs: {}", outputs.keySet());

        // 尝试从 result 字段获取 JSON
        String jsonStr = getResultJsonFromOutputs(outputs);
        if (jsonStr != null) {
            try {
                return JSON.parseObject(jsonStr, FirstAnalysisResult.class);
            } catch (Exception e) {
                log.error("解析第一次分析结果失败: {}", e.getMessage());
            }
        }

        return new FirstAnalysisResult();
    }

    /**
     * 从 Workflow outputs 中提取第二次分析结果
     */
    private SecondAnalysisResult extractSecondAnalysisResult(Map<String, Object> outputs) {
        if (outputs == null || outputs.isEmpty()) {
            log.warn("第二次分析 outputs 为空");
            return new SecondAnalysisResult();
        }

        log.info("第二次分析 outputs: {}", outputs.keySet());

        // 尝试从 result 字段获取 JSON
        String jsonStr = getResultJsonFromOutputs(outputs);
        if (jsonStr != null) {
            try {
                return JSON.parseObject(jsonStr, SecondAnalysisResult.class);
            } catch (Exception e) {
                log.error("解析第二次分析结果失败: {}", e.getMessage());
            }
        }

        return new SecondAnalysisResult();
    }

    /**
     * 从 outputs 中获取 result JSON 字符串
     */
    private String getResultJsonFromOutputs(Map<String, Object> outputs) {
        // 常见的输出字段名
        String[] possibleFields = {"result", "text", "output", "answer", "response", "data", "content"};
        
        for (String fieldName : possibleFields) {
            Object fieldValue = outputs.get(fieldName);
            if (fieldValue != null) {
                String valueStr = fieldValue.toString().trim();
                // 清理 markdown 标记
                valueStr = cleanJsonString(valueStr);
                if (looksLikeJson(valueStr)) {
                    log.info("从 '{}' 字段获取 JSON", fieldName);
                    return valueStr;
                }
            }
        }

        return null;
    }

    /**
     * 清理 JSON 字符串中的 markdown 标记
     */
    private String cleanJsonString(String jsonStr) {
        if (jsonStr == null) return null;
        jsonStr = jsonStr.trim();
        if (jsonStr.startsWith("```json")) {
            jsonStr = jsonStr.substring(7);
        }
        if (jsonStr.startsWith("```")) {
            jsonStr = jsonStr.substring(3);
        }
        if (jsonStr.endsWith("```")) {
            jsonStr = jsonStr.substring(0, jsonStr.length() - 3);
        }
        return jsonStr.trim();
    }

    /**
     * 使用指定 API Key 调用 Workflow API
     */
    private String postWorkflowWithApiKey(String path, DifyWorkflowRequest request, String apiKeyToUse) {
        String requestJson = JSON.toJSONString(request);
        log.info("Dify Workflow 请求: {}", requestJson.length() > 500 ? requestJson.substring(0, 500) + "..." : requestJson);
        
        return difyWebClient.post()
                .uri(path)
                .header("Authorization", "Bearer " + apiKeyToUse)
                .header("Content-Type", "application/json")
                .bodyValue(request)
                .retrieve()
                .onStatus(status -> status.is4xxClientError() || status.is5xxServerError(),
                        response -> response.bodyToMono(String.class)
                                .map(body -> {
                                    log.error("Dify API 错误响应: status={}, body={}", response.statusCode(), body);
                                    return new RuntimeException("Dify API 错误: " + response.statusCode() + " - " + body);
                                }))
                .bodyToMono(String.class)
                .block();
    }

    private String postToDify(String path, DifyRequest request) {
        return difyWebClient.post()
                .uri(path)
                .header("Authorization", "Bearer " + apiKey)
                .bodyValue(request)
                .retrieve()
                .bodyToMono(String.class)
                .block();
    }
}
