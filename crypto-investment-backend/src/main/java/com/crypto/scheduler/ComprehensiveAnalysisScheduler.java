package com.crypto.scheduler;

import com.crypto.entity.ComprehensiveReport;
import com.crypto.service.ComprehensiveAnalysisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name = "scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class ComprehensiveAnalysisScheduler {

    private final ComprehensiveAnalysisService analysisService;

    /**
     * 每天早上9点执行综合分析
     */
    @Scheduled(cron = "0 0 9 * * ?")
    public void dailyAnalysis() {
        log.info("=== 开始执行每日综合分析定时任务 ===");
        try {
            ComprehensiveReport report = analysisService.executeAnalysis();
            if (report != null) {
                log.info("每日综合分析完成，报告ID: {}, 健康评分: {}", report.getId(), report.getHealthScore());
            } else {
                log.warn("每日综合分析跳过（无可分析数据）");
            }
        } catch (Exception e) {
            log.error("每日综合分析执行失败", e);
        }
        log.info("=== 每日综合分析定时任务结束 ===");
    }

    /**
     * 手动触发分析
     * @return 生成的报告
     */
    public ComprehensiveReport manualTrigger() {
        log.info("=== 手动触发综合分析 ===");
        try {
            ComprehensiveReport report = analysisService.executeAnalysis();
            if (report != null) {
                log.info("手动综合分析完成，报告ID: {}", report.getId());
            }
            return report;
        } catch (Exception e) {
            log.error("手动综合分析执行失败", e);
            throw new RuntimeException("综合分析执行失败: " + e.getMessage(), e);
        }
    }
}
