package com.crypto.service.model;

import com.alibaba.fastjson2.annotation.JSONField;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 一些与 Dify 交互使用的简单模型类。
 */
public class DifyModels {

    // ==================== Workflow API DTOs ====================

    /**
     * Dify Workflow API 请求体
     * 用于调用 /workflows/run 端点
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DifyWorkflowRequest {
        /** 输入参数，如 {"url": "https://..."} */
        private Map<String, Object> inputs;
        
        /** 响应模式: blocking 或 streaming */
        @com.fasterxml.jackson.annotation.JsonProperty("response_mode")
        @JSONField(name = "response_mode")
        @Builder.Default
        private String responseMode = "blocking";
        
        /** 用户标识 */
        @Builder.Default
        private String user = "system";
    }

    /**
     * Dify Workflow API 响应体
     * 对应 /workflows/run 端点的返回结构
     */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DifyWorkflowResponse {
        @JSONField(name = "workflow_run_id")
        private String workflowRunId;
        
        @JSONField(name = "task_id")
        private String taskId;
        
        private WorkflowData data;

        @Data
        @NoArgsConstructor
        @AllArgsConstructor
        public static class WorkflowData {
            private String id;
            
            @JSONField(name = "workflow_id")
            private String workflowId;
            
            /** 状态: succeeded, failed, stopped */
            private String status;
            
            /** 输出结果，包含 AI 分析的各字段 */
            private Map<String, Object> outputs;
            
            /** 错误信息（如果失败） */
            private String error;
            
            @JSONField(name = "elapsed_time")
            private Double elapsedTime;
            
            @JSONField(name = "total_tokens")
            private Long totalTokens;
            
            @JSONField(name = "finished_at")
            private String finishedAt;
        }
    }

    /** 通用请求体 */
    @Data
    public static class DifyRequest {
        /** 输入参数，会作为 variables 传给 Dify 智能体 */
        private Map<String, Object> inputs = new HashMap<>();

        /**
         * Dify 要求的自然语言 query，用来触发智能体逻辑，可以写成一句说明性的英文/中文。
         * 例如："collect latest crypto news"、"analyze crypto news sentiment" 等。
         */
        private String query;

        /**
         * Dify 的响应模式字段，必须是 "blocking" 或 "streaming" 之一。
         * 这里固定使用 "blocking"，方便后端一次性拿到完整结果。
         */
        private String response_mode;

        /** 用户标识，用于区分不同调用方 */
        private String user;
    }

    /** 消息采集返回结果（根据我们在 Dify 中约定的 JSON 格式设计） */
    @Data
    public static class DifyCollectResponse {
        private boolean success = true;
        private List<CollectedMessage> messages = new ArrayList<>();
        private String collectTime;
        private String errorMsg;
    }

    @Data
    public static class CollectedMessage {
        private String coinType;
        private String title;
        private String content;
        private String source;
        private String sourceUrl;
        private String publishTime; // "yyyy-MM-dd HH:mm:ss"
    }
}
