package com.crypto.controller;

import com.crypto.common.Result;
import com.crypto.dto.ComprehensiveAnalysisDtos.ComprehensiveReportDTO;
import com.crypto.entity.ComprehensiveReport;
import com.crypto.scheduler.ComprehensiveAnalysisScheduler;
import com.crypto.service.ComprehensiveAnalysisService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Lazy;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
@Slf4j
public class ReportController {

    private final ComprehensiveAnalysisService analysisService;
    
    @Lazy
    private final ComprehensiveAnalysisScheduler scheduler;

    /**
     * 获取最新报告
     */
    @GetMapping("/latest")
    public Result<ComprehensiveReportDTO> getLatestReport() {
        log.info("获取最新综合分析报告");
        ComprehensiveReportDTO report = analysisService.getLatestReport();
        if (report == null) {
            return Result.fail("暂无分析报告");
        }
        return Result.success(report);
    }

    /**
     * 根据ID获取报告
     */
    @GetMapping("/{id}")
    public Result<ComprehensiveReportDTO> getReportById(@PathVariable Long id) {
        log.info("获取报告详情，ID: {}", id);
        ComprehensiveReportDTO report = analysisService.getReportById(id);
        if (report == null) {
            return Result.fail("报告不存在");
        }
        return Result.success(report);
    }

    /**
     * 手动触发综合分析
     */
    @PostMapping("/generate")
    public Result<ComprehensiveReportDTO> generateReport() {
        log.info("手动触发综合分析");
        try {
            ComprehensiveReport report = scheduler.manualTrigger();
            if (report == null) {
                return Result.fail("分析失败：今日无可分析的新闻数据");
            }
            ComprehensiveReportDTO dto = analysisService.getReportById(report.getId());
            return Result.success(dto);
        } catch (Exception e) {
            log.error("手动触发分析失败", e);
            return Result.fail("分析失败: " + e.getMessage());
        }
    }

    /**
     * 获取报告列表
     */
    @GetMapping("/list")
    public Result<List<ComprehensiveReportDTO>> getReportList(
            @RequestParam(defaultValue = "10") int limit) {
        log.info("获取报告列表，limit: {}", limit);
        List<ComprehensiveReportDTO> reports = analysisService.getReportList(limit);
        return Result.success(reports);
    }
}
