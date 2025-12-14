package com.crypto.controller;

import com.crypto.common.Result;
import com.crypto.dto.PortfolioDtos.PortfolioForAIDTO;
import com.crypto.dto.PortfolioDtos.PortfolioLogVO;
import com.crypto.dto.PortfolioDtos.PortfolioUpdateDTO;
import com.crypto.dto.PortfolioDtos.PortfolioVO;
import com.crypto.service.PortfolioService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/portfolio")
@CrossOrigin
@RequiredArgsConstructor
public class PortfolioController {

    private final PortfolioService portfolioService;

    /** 获取当前持仓列表 */
    @GetMapping
    public Result<List<PortfolioVO>> getCurrentPortfolio() {
        return Result.success(portfolioService.getCurrentPortfolio());
    }

    /** 获取指定币种持仓 */
    @GetMapping("/{coinType}")
    public Result<PortfolioVO> getByCoinType(@PathVariable String coinType) {
        return Result.success(portfolioService.getByCoinType(coinType));
    }

    /** 获取历史持仓变更记录（近 N 天） */
    @GetMapping("/history")
    public Result<List<PortfolioLogVO>> getHistory(@RequestParam(defaultValue = "7") Integer days) {
        return Result.success(portfolioService.getHistory(days));
    }

    /** 更新持仓（审核通过后调用） */
    @PostMapping("/update")
    public Result<Void> updatePortfolio(@RequestBody PortfolioUpdateDTO dto) {
        portfolioService.updatePortfolio(dto);
        return Result.success();
    }

    /** AI 专用持仓查询接口 */
    @GetMapping("/ai-query")
    public Result<PortfolioForAIDTO> getPortfolioForAI() {
        return Result.success(portfolioService.getPortfolioForAI());
    }
}
