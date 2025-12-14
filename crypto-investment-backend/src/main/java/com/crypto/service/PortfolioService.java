package com.crypto.service;

import com.crypto.dto.PortfolioDtos.CoinUpdate;
import com.crypto.dto.PortfolioDtos.PortfolioForAIDTO;
import com.crypto.dto.PortfolioDtos.PortfolioLogVO;
import com.crypto.dto.PortfolioDtos.PortfolioUpdateDTO;
import com.crypto.dto.PortfolioDtos.PortfolioVO;

import java.util.List;

public interface PortfolioService {

    /** 获取当前全部持仓 */
    List<PortfolioVO> getCurrentPortfolio();

    /** 获取指定币种持仓 */
    PortfolioVO getByCoinType(String coinType);

    /** 获取近几天的持仓变更记录 */
    List<PortfolioLogVO> getHistory(int days);

    /** 更新持仓（审核通过后调用，也可用于手工调整） */
    void updatePortfolio(PortfolioUpdateDTO dto);

    /** AI 专用的简化持仓查询接口数据 */
    PortfolioForAIDTO getPortfolioForAI();
}
