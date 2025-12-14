package com.crypto.controller;

import com.crypto.common.Result;
import com.crypto.service.BinanceService;
import com.crypto.service.BinanceService.KlineData;
import com.crypto.service.BinanceService.Ticker24h;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 市场数据控制器 - 提供实时价格和行情数据
 */
@RestController
@RequestMapping("/api/market")
@RequiredArgsConstructor
@Slf4j
public class MarketController {

    private final BinanceService binanceService;

    /**
     * 获取单个币种价格
     */
    @GetMapping("/price/{symbol}")
    public Result<BigDecimal> getPrice(@PathVariable String symbol) {
        BigDecimal price = binanceService.getPrice(symbol.toUpperCase());
        if (price != null) {
            return Result.success(price);
        }
        return Result.fail("获取价格失败");
    }

    /**
     * 批量获取多个币种价格
     */
    @GetMapping("/prices")
    public Result<Map<String, BigDecimal>> getPrices(@RequestParam List<String> symbols) {
        Map<String, BigDecimal> prices = binanceService.getPrices(symbols);
        return Result.success(prices);
    }

    /**
     * 获取K线数据
     * @param symbol 币种符号 (如 BTC, ETH)
     * @param interval K线间隔 (1m, 5m, 15m, 1h, 4h, 1d, 1w)
     * @param limit 数据条数 (默认100, 最大1000)
     */
    @GetMapping("/klines/{symbol}")
    public Result<List<KlineData>> getKlines(
            @PathVariable String symbol,
            @RequestParam(defaultValue = "1d") String interval,
            @RequestParam(defaultValue = "30") int limit) {
        List<KlineData> klines = binanceService.getKlines(symbol.toUpperCase(), interval, limit);
        return Result.success(klines);
    }

    /**
     * 获取24小时行情
     */
    @GetMapping("/ticker/{symbol}")
    public Result<Ticker24h> get24hTicker(@PathVariable String symbol) {
        Ticker24h ticker = binanceService.get24hTicker(symbol.toUpperCase());
        if (ticker != null) {
            return Result.success(ticker);
        }
        return Result.fail("获取行情失败");
    }

    /**
     * 批量获取24小时行情
     */
    @GetMapping("/tickers")
    public Result<Map<String, Ticker24h>> get24hTickers(@RequestParam List<String> symbols) {
        Map<String, Ticker24h> tickers = binanceService.get24hTickers(symbols);
        return Result.success(tickers);
    }
}
