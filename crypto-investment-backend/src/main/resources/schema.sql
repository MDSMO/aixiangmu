-- 1. 消息表
CREATE TABLE IF NOT EXISTS t_message (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    coin_type VARCHAR(20) NOT NULL COMMENT '币种：BTC/ETH/SOL等',
    title VARCHAR(500) NOT NULL COMMENT '消息标题',
    content TEXT COMMENT '消息详情',
    source VARCHAR(100) COMMENT '来源：CoinGecko/Binance等',
    source_url VARCHAR(500) COMMENT '原始链接',
    sentiment VARCHAR(20) DEFAULT 'NEUTRAL' COMMENT '情感：POSITIVE/NEGATIVE/NEUTRAL',
    sentiment_score DECIMAL(3,2) COMMENT '情感分数：-1到1',
    ai_analysis TEXT COMMENT 'AI第一次分析结果',
    publish_time DATETIME COMMENT '消息发布时间',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_coin_type (coin_type),
    INDEX idx_sentiment (sentiment),
    INDEX idx_created_at (created_at)
) COMMENT '消息表';

-- 2. 持仓表
CREATE TABLE IF NOT EXISTS t_portfolio (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    coin_type VARCHAR(20) NOT NULL UNIQUE COMMENT '币种',
    amount DECIMAL(20,8) NOT NULL COMMENT '持有数量',
    percentage DECIMAL(5,2) NOT NULL COMMENT '占比百分比',
    usd_value DECIMAL(20,2) COMMENT '美元估值',
    cost_price DECIMAL(20,8) COMMENT '成本价（买入均价）',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) COMMENT '当前持仓表';


-- 3. 持仓变更日志表
CREATE TABLE IF NOT EXISTS t_portfolio_log (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    coin_type VARCHAR(20) NOT NULL,
    old_amount DECIMAL(20,8),
    new_amount DECIMAL(20,8),
    old_percentage DECIMAL(5,2),
    new_percentage DECIMAL(5,2),
    change_reason VARCHAR(500) COMMENT '变更原因',
    report_id BIGINT COMMENT '关联报告ID',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_coin_type (coin_type),
    INDEX idx_created_at (created_at)
) COMMENT '持仓变更日志';

-- 4. AI建议报告表
CREATE TABLE IF NOT EXISTS t_report (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    report_date DATE NOT NULL COMMENT '报告日期',
    message_ids VARCHAR(500) COMMENT '关联消息ID列表',
    portfolio_snapshot TEXT COMMENT '生成时持仓快照JSON',
    first_analysis TEXT COMMENT 'AI第一次分析汇总',
    second_analysis TEXT COMMENT 'AI第二次分析（持仓建议）',
    suggestion TEXT COMMENT '调整建议JSON',
    status VARCHAR(20) DEFAULT 'PENDING' COMMENT '状态：PENDING/APPROVED/REJECTED',
    reviewer VARCHAR(50) COMMENT '审核人',
    review_time DATETIME COMMENT '审核时间',
    reject_reason VARCHAR(500) COMMENT '驳回原因',
    created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_status (status),
    INDEX idx_report_date (report_date)
) COMMENT 'AI建议报告表';

-- 5. 初始化持仓数据（1000万美元）- 包含成本价
INSERT INTO t_portfolio (coin_type, amount, percentage, usd_value, cost_price)
SELECT * FROM (
    SELECT 'BTC' AS coin_type, 40.00 AS amount, 40.00 AS percentage, 4000000.00 AS usd_value, 100000.00 AS cost_price
    UNION ALL
    SELECT 'ETH', 1000.00, 35.00, 3500000.00, 3500.00
    UNION ALL
    SELECT 'SOL', 10000.00, 15.00, 1500000.00, 150.00
    UNION ALL
    SELECT 'USDT', 1000000.00, 10.00, 1000000.00, 1.00
) AS tmp
WHERE NOT EXISTS (SELECT 1 FROM t_portfolio);
