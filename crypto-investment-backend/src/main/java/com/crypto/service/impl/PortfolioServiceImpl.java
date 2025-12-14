package com.crypto.service.impl;

import com.crypto.dto.PortfolioDtos.CoinHolding;
import com.crypto.dto.PortfolioDtos.CoinUpdate;
import com.crypto.dto.PortfolioDtos.PortfolioForAIDTO;
import com.crypto.dto.PortfolioDtos.PortfolioLogVO;
import com.crypto.dto.PortfolioDtos.PortfolioUpdateDTO;
import com.crypto.dto.PortfolioDtos.PortfolioVO;
import com.crypto.entity.Portfolio;
import com.crypto.entity.PortfolioLog;
import com.crypto.repository.PortfolioLogRepository;
import com.crypto.repository.PortfolioRepository;
import com.crypto.service.BinanceService;
import com.crypto.service.PortfolioService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PortfolioServiceImpl implements PortfolioService {

    private final PortfolioRepository portfolioRepository;
    private final PortfolioLogRepository portfolioLogRepository;
    private final BinanceService binanceService;

    @Override
    public List<PortfolioVO> getCurrentPortfolio() {
        List<Portfolio> portfolios = portfolioRepository.findAll();
        
        // 获取所有币种的实时价格
        List<String> symbols = portfolios.stream()
                .map(Portfolio::getCoinType)
                .collect(Collectors.toList());
        
        Map<String, BigDecimal> prices = binanceService.getPrices(symbols);
        log.info("获取到实时价格: {}", prices);
        
        // 计算总价值用于百分比
        BigDecimal totalValue = BigDecimal.ZERO;
        for (Portfolio p : portfolios) {
            BigDecimal price = prices.getOrDefault(p.getCoinType(), BigDecimal.ZERO);
            BigDecimal value = p.getAmount().multiply(price);
            totalValue = totalValue.add(value);
        }
        
        final BigDecimal finalTotal = totalValue;
        
        return portfolios.stream()
                .map(p -> toVOWithPrice(p, prices, finalTotal))
                .collect(Collectors.toList());
    }
    
    private PortfolioVO toVOWithPrice(Portfolio p, Map<String, BigDecimal> prices, BigDecimal totalValue) {
        PortfolioVO vo = new PortfolioVO();
        vo.setId(p.getId());
        vo.setCoinType(p.getCoinType());
        vo.setAmount(p.getAmount());
        
        // 使用实时价格计算USD价值
        BigDecimal price = prices.getOrDefault(p.getCoinType(), BigDecimal.ZERO);
        BigDecimal usdValue = p.getAmount().multiply(price).setScale(2, RoundingMode.HALF_UP);
        vo.setUsdValue(usdValue);
        vo.setCurrentPrice(price);
        
        // 设置成本价
        vo.setCostPrice(p.getCostPrice());
        
        // 计算收益率和收益金额
        if (p.getCostPrice() != null && p.getCostPrice().compareTo(BigDecimal.ZERO) > 0 
                && price.compareTo(BigDecimal.ZERO) > 0) {
            // 收益率 = (当前价格 - 成本价) / 成本价 * 100
            BigDecimal profitRate = price.subtract(p.getCostPrice())
                    .divide(p.getCostPrice(), 4, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(100))
                    .setScale(2, RoundingMode.HALF_UP);
            vo.setProfitRate(profitRate);
            
            // 收益金额 = (当前价格 - 成本价) * 持有数量
            BigDecimal profitAmount = price.subtract(p.getCostPrice())
                    .multiply(p.getAmount())
                    .setScale(2, RoundingMode.HALF_UP);
            vo.setProfitAmount(profitAmount);
        } else {
            vo.setProfitRate(BigDecimal.ZERO);
            vo.setProfitAmount(BigDecimal.ZERO);
        }
        
        // 计算实时百分比
        if (totalValue.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal percentage = usdValue.multiply(BigDecimal.valueOf(100))
                    .divide(totalValue, 2, RoundingMode.HALF_UP);
            vo.setPercentage(percentage);
        } else {
            vo.setPercentage(BigDecimal.ZERO);
        }
        
        vo.setUpdatedAt(p.getUpdatedAt());
        return vo;
    }

    @Override
    public PortfolioVO getByCoinType(String coinType) {
        Optional<Portfolio> optional = portfolioRepository.findByCoinType(coinType);
        return optional.map(this::toVO).orElse(null);
    }

    @Override
    public List<PortfolioLogVO> getHistory(int days) {
        LocalDateTime from = LocalDate.now().minusDays(days).atStartOfDay();
        List<PortfolioLog> logs = portfolioLogRepository.findByCreatedAtAfter(from);
        return logs.stream().map(this::toLogVO).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void updatePortfolio(PortfolioUpdateDTO dto) {
        if (dto == null || dto.getUpdates() == null || dto.getUpdates().isEmpty()) {
            return;
        }
        for (CoinUpdate update : dto.getUpdates()) {
            if (update.getCoinType() == null) {
                continue;
            }
            Portfolio portfolio = portfolioRepository.findByCoinType(update.getCoinType())
                    .orElseGet(() -> {
                        Portfolio p = new Portfolio();
                        p.setCoinType(update.getCoinType());
                        p.setAmount(BigDecimal.ZERO);
                        p.setPercentage(BigDecimal.ZERO);
                        p.setUsdValue(BigDecimal.ZERO);
                        return p;
                    });

            BigDecimal oldAmount = portfolio.getAmount();
            BigDecimal oldPercentage = portfolio.getPercentage();

            if (update.getNewAmount() != null) {
                portfolio.setAmount(update.getNewAmount());
            }
            if (update.getNewPercentage() != null) {
                portfolio.setPercentage(update.getNewPercentage());
            }
            if (update.getNewUsdValue() != null) {
                portfolio.setUsdValue(update.getNewUsdValue());
            }

            portfolioRepository.save(portfolio);

            PortfolioLog log = new PortfolioLog();
            log.setCoinType(portfolio.getCoinType());
            log.setOldAmount(oldAmount);
            log.setNewAmount(portfolio.getAmount());
            log.setOldPercentage(oldPercentage);
            log.setNewPercentage(portfolio.getPercentage());
            log.setChangeReason(dto.getChangeReason());
            log.setReportId(dto.getReportId());
            portfolioLogRepository.save(log);
        }
    }

    @Override
    public PortfolioForAIDTO getPortfolioForAI() {
        List<Portfolio> portfolios = portfolioRepository.findAll();
        PortfolioForAIDTO dto = new PortfolioForAIDTO();
        List<CoinHolding> holdings = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Portfolio p : portfolios) {
            CoinHolding h = new CoinHolding();
            h.setCoinType(p.getCoinType());
            h.setAmount(p.getAmount());
            h.setPercentage(p.getPercentage());
            h.setUsdValue(p.getUsdValue());
            holdings.add(h);
            if (p.getUsdValue() != null) {
                total = total.add(p.getUsdValue());
            }
        }
        dto.setHoldings(holdings);
        dto.setTotalUsdValue(total);
        dto.setQueryTime(LocalDateTime.now());
        return dto;
    }

    private PortfolioVO toVO(Portfolio p) {
        PortfolioVO vo = new PortfolioVO();
        vo.setId(p.getId());
        vo.setCoinType(p.getCoinType());
        vo.setAmount(p.getAmount());
        vo.setPercentage(p.getPercentage());
        vo.setUsdValue(p.getUsdValue());
        vo.setUpdatedAt(p.getUpdatedAt());
        return vo;
    }

    private PortfolioLogVO toLogVO(PortfolioLog log) {
        PortfolioLogVO vo = new PortfolioLogVO();
        vo.setId(log.getId());
        vo.setCoinType(log.getCoinType());
        vo.setOldAmount(log.getOldAmount());
        vo.setNewAmount(log.getNewAmount());
        vo.setOldPercentage(log.getOldPercentage());
        vo.setNewPercentage(log.getNewPercentage());
        vo.setCreatedAt(log.getCreatedAt());
        return vo;
    }
}
