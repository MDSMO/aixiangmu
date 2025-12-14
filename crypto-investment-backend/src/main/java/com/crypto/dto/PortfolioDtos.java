package com.crypto.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO/VO classes for portfolio module.
 */
public class PortfolioDtos {

    @Data
    public static class PortfolioVO {
        private Long id;
        private String coinType;
        private BigDecimal amount;
        private BigDecimal percentage;
        private BigDecimal usdValue;
        private BigDecimal currentPrice;  // 当前价格
        private BigDecimal costPrice;     // 成本价
        private BigDecimal profitRate;    // 收益率 (%)
        private BigDecimal profitAmount;  // 收益金额 (USD)
        private LocalDateTime updatedAt;
    }

    @Data
    public static class PortfolioLogVO {
        private Long id;
        private String coinType;
        private BigDecimal oldAmount;
        private BigDecimal newAmount;
        private BigDecimal oldPercentage;
        private BigDecimal newPercentage;
        private LocalDateTime createdAt;
    }

    @Data
    public static class PortfolioUpdateDTO {
        /** 报告ID，可选，用于审核通过后更新持仓时关联 */
        private Long reportId;
        /** 变更原因描述 */
        private String changeReason;
        /** 多个币种的更新 */
        private List<CoinUpdate> updates;
    }

    @Data
    public static class CoinUpdate {
        private String coinType;
        private BigDecimal newAmount;
        private BigDecimal newPercentage;
        private BigDecimal newUsdValue;
    }

    @Data
    public static class PortfolioForAIDTO {
        private BigDecimal totalUsdValue;  // 总资产价值
        private LocalDateTime queryTime;    // 查询时间
        private List<CoinHolding> holdings; // 持仓明细
    }

    @Data
    public static class CoinHolding {
        private String coinType;        // 币种
        private BigDecimal amount;      // 数量
        private BigDecimal percentage;  // 占比
        private BigDecimal usdValue;    // 美元价值
    }
}
