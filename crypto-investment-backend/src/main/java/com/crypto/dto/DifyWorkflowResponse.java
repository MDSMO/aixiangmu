package com.crypto.dto;

import lombok.Data;

/**
 * Dify Workflow API 返回结构
 * 
 * 注意：NewsAnalysisResult 已在 com.crypto.service.model.AnalysisModels 中定义
 */
@Data
public class DifyWorkflowResponse {
    private String workflow_run_id;
    private String task_id;
    private Data data;

    @lombok.Data
    public static class Data {
        private String id;
        private String workflow_id;
        private String status;
        private Outputs outputs;
        private Integer elapsed_time;
        private Integer total_tokens;
    }

    @lombok.Data
    public static class Outputs {
        private String result; // AI返回的JSON字符串
    }
}
