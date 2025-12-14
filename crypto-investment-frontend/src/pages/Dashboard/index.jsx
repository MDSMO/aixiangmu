import { useEffect, useState } from 'react';
import { Row, Col, Spin, Select, Table } from 'antd';
import ReactECharts from 'echarts-for-react';
import { getPortfolio } from '../../api/portfolio';
import { getTodaySentiment } from '../../api/news';
import { getLatestReport } from '../../api/report';
import { getKlines, get24hTickers } from '../../api/market';
import './index.css';

const DashboardPage = () => {
  const [loading, setLoading] = useState(true);
  const [portfolio, setPortfolio] = useState([]);
  const [sentiment, setSentiment] = useState(null);
  const [report, setReport] = useState(null);
  const [chartData, setChartData] = useState({ dates: [], prices: [] });
  const [tickers, setTickers] = useState({});
  const [timeRange, setTimeRange] = useState('近一周');
  const [selectedCoin, setSelectedCoin] = useState('BTC');

  useEffect(() => {
    fetchData();
    const timer = setInterval(fetchData, 120000);
    return () => clearInterval(timer);
  }, []);

  useEffect(() => {
    if (portfolio.length > 0) {
      fetchChartData();
    }
  }, [timeRange, portfolio, selectedCoin]);

  const fetchData = async () => {
    setLoading(true);
    try {
      const [portfolioData, sentimentData, reportData] = await Promise.all([
        getPortfolio().catch(() => []),
        getTodaySentiment().catch(() => null),
        getLatestReport().catch(() => null),
      ]);
      setPortfolio(portfolioData || []);
      setSentiment(sentimentData);
      setReport(reportData);

      if (portfolioData && portfolioData.length > 0) {
        const symbols = portfolioData.map(p => p.coinType);
        const tickerData = await get24hTickers(symbols).catch(() => ({}));
        setTickers(tickerData || {});
      }
    } catch (e) {
      console.error(e);
    } finally {
      setLoading(false);
    }
  };


  const fetchChartData = async () => {
    try {
      let interval = '1d';
      let limit = 7;
      switch (timeRange) {
        case '今日': interval = '1h'; limit = 24; break;
        case '近一周': interval = '1d'; limit = 7; break;
        case '近一月': interval = '1d'; limit = 30; break;
        case '近半年': interval = '1w'; limit = 26; break;
        case '全年': interval = '1w'; limit = 52; break;
        default: break;
      }

      const klines = await getKlines(selectedCoin, interval, limit).catch(() => []);
      if (klines && klines.length > 0) {
        const dates = klines.map(k => 
          new Date(k.openTime).toLocaleDateString('zh-CN', { month: '2-digit', day: '2-digit' })
        );
        const prices = klines.map(k => parseFloat(k.close));
        setChartData({ dates, prices });
      } else {
        setChartData({ dates: [], prices: [] });
      }
    } catch (e) {
      console.error('获取K线数据失败', e);
      setChartData({ dates: [], prices: [] });
    }
  };

  const totalValue = portfolio.reduce((sum, p) => sum + (p.usdValue || 0), 0);
  
  const totalChange = portfolio.reduce((sum, p) => {
    const ticker = tickers[p.coinType];
    if (ticker && p.amount) {
      return sum + (parseFloat(ticker.priceChange) * p.amount);
    }
    return sum;
  }, 0);

  const totalChangePercent = totalValue > 0 ? (totalChange / (totalValue - totalChange) * 100) : 0;

  const chartOption = {
    backgroundColor: 'transparent',
    grid: {
      left: '3%',
      right: '4%',
      bottom: '3%',
      top: '10%',
      containLabel: true
    },
    xAxis: {
      type: 'category',
      data: chartData.dates,
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { color: '#888' }
    },
    yAxis: {
      type: 'value',
      axisLine: { show: false },
      axisTick: { show: false },
      axisLabel: { 
        color: '#888',
        formatter: (v) => v >= 1000 ? (v/1000).toFixed(0) + 'k' : v
      },
      splitLine: { lineStyle: { color: '#333', type: 'dashed' } }
    },
    tooltip: {
      trigger: 'axis',
      backgroundColor: '#1a1a1a',
      borderColor: '#444',
      textStyle: { color: '#fff' },
      formatter: (params) => {
        const data = params[0];
        const price = data.value;
        const formattedPrice = price.toLocaleString(undefined, {minimumFractionDigits: 2, maximumFractionDigits: 2});
        return `<div style="padding:4px 8px">
          <div style="color:#999;margin-bottom:4px">${data.name}</div>
          <div><span style="color:#ff6b00">●</span> ${selectedCoin}: <span style="color:#00d4aa;font-weight:600">$${formattedPrice}</span></div>
        </div>`;
      }
    },
    series: [{
      data: chartData.prices,
      type: 'line',
      smooth: true,
      symbol: 'circle',
      symbolSize: 8,
      lineStyle: { color: '#ff6b00', width: 2 },
      itemStyle: { color: '#ff6b00', borderColor: '#fff', borderWidth: 1 },
      areaStyle: {
        color: {
          type: 'linear',
          x: 0, y: 0, x2: 0, y2: 1,
          colorStops: [
            { offset: 0, color: 'rgba(255,107,0,0.3)' },
            { offset: 1, color: 'rgba(255,107,0,0)' }
          ]
        }
      }
    }]
  };


  // 计算总收益
  const totalProfit = portfolio.reduce((sum, p) => sum + (p.profitAmount || 0), 0);
  const totalCost = portfolio.reduce((sum, p) => {
    if (p.costPrice && p.amount) {
      return sum + (p.costPrice * p.amount);
    }
    return sum;
  }, 0);
  const totalProfitRate = totalCost > 0 ? (totalProfit / totalCost * 100) : 0;

  const columns = [
    {
      title: '币种',
      dataIndex: 'coinType',
      key: 'coinType',
      render: (text, record) => (
        <div className="coin-cell">
          <div className="coin-icon">{text?.charAt(0)}</div>
          <div>
            <div className="coin-name">{text}</div>
            <div className="coin-price">${record.currentPrice?.toLocaleString() || '-'}</div>
          </div>
        </div>
      ),
    },
    {
      title: '成本价',
      dataIndex: 'costPrice',
      key: 'costPrice',
      render: (val) => val ? `$${parseFloat(val).toLocaleString()}` : '-',
    },
    {
      title: '持仓数量',
      dataIndex: 'amount',
      key: 'amount',
      render: (val) => val?.toLocaleString(),
    },
    {
      title: '价值 (USD)',
      dataIndex: 'usdValue',
      key: 'usdValue',
      render: (val) => <span className="value-green">${(val || 0).toLocaleString()}</span>,
    },
    {
      title: '收益率',
      dataIndex: 'profitRate',
      key: 'profitRate',
      render: (val) => {
        const rate = parseFloat(val) || 0;
        return (
          <span className={rate >= 0 ? 'positive' : 'negative'}>
            {rate >= 0 ? '+' : ''}{rate.toFixed(2)}%
          </span>
        );
      },
    },
    {
      title: '收益 (USD)',
      dataIndex: 'profitAmount',
      key: 'profitAmount',
      render: (val) => {
        const amount = parseFloat(val) || 0;
        return (
          <span className={amount >= 0 ? 'positive' : 'negative'}>
            {amount >= 0 ? '+' : ''}${Math.abs(amount).toLocaleString(undefined, { maximumFractionDigits: 2 })}
          </span>
        );
      },
    },
    {
      title: '占比',
      dataIndex: 'percentage',
      key: 'percentage',
      render: (val) => `${val || 0}%`,
    },
  ];

  if (loading) {
    return <div className="page-loading"><Spin size="large" /></div>;
  }

  return (
    <div className="dashboard-page fade-in">
      <div className="page-header">
        <div>
          <h1 className="page-title">总览</h1>
          <p className="page-date">{new Date().toLocaleDateString('zh-CN')}</p>
        </div>
        <Select
          value="all"
          className="network-select"
          options={[{ value: 'all', label: '全部网络' }]}
        />
      </div>

      <Row gutter={[16, 16]} className="stats-row">
        <Col xs={24} sm={12} md={6}>
          <div className="stat-card">
            <div className="stat-label">总资产</div>
            <div className="stat-value">${totalValue.toLocaleString(undefined, { maximumFractionDigits: 2 })}</div>
            <div className={`stat-change ${totalChange >= 0 ? 'positive' : 'negative'}`}>
              今日 {totalChange >= 0 ? '+' : ''}${Math.abs(totalChange).toLocaleString(undefined, { maximumFractionDigits: 2 })}
              <span> ({totalChangePercent >= 0 ? '+' : ''}{totalChangePercent.toFixed(2)}%)</span>
            </div>
          </div>
        </Col>
        <Col xs={24} sm={12} md={6}>
          <div className="stat-card">
            <div className="stat-label">总收益</div>
            <div className={`stat-value ${totalProfit >= 0 ? 'positive' : 'negative'}`}>
              {totalProfit >= 0 ? '+' : ''}${Math.abs(totalProfit).toLocaleString(undefined, { maximumFractionDigits: 2 })}
            </div>
            <div className={`stat-change ${totalProfitRate >= 0 ? 'positive' : 'negative'}`}>
              收益率 {totalProfitRate >= 0 ? '+' : ''}{totalProfitRate.toFixed(2)}%
            </div>
          </div>
        </Col>
        <Col xs={24} sm={12} md={6}>
          <div className="stat-card">
            <div className="stat-label">市场情绪</div>
            <div className="stat-value">
              {sentiment?.trend === 'BULLISH' ? '😊 看涨' : 
               sentiment?.trend === 'BEARISH' ? '😟 看跌' : 
               sentiment?.trend === 'NEUTRAL' ? '😐 中性' : '-'}
            </div>
            <div className="stat-change neutral">
              {sentiment?.index != null ? `评分: ${sentiment.index.toFixed(1)}` : '暂无数据'}
            </div>
          </div>
        </Col>
        <Col xs={24} sm={12} md={6}>
          <div className="stat-card">
            <div className="stat-label">健康评分</div>
            <div className="stat-value">{report?.healthScore || '-'}</div>
            <div className="stat-change neutral">/ 100</div>
          </div>
        </Col>
      </Row>


      <div className="chart-section">
        <div className="chart-header">
          <div className="chart-title-row">
            <h3>{selectedCoin} 价格走势</h3>
            <Select
              value={selectedCoin}
              onChange={setSelectedCoin}
              className="coin-select"
              options={portfolio
                .filter(p => p.coinType !== 'USDT')
                .map(p => ({ value: p.coinType, label: p.coinType }))}
            />
          </div>
          <div className="time-tabs">
            {['今日', '近一周', '近一月', '近半年', '全年'].map(t => (
              <button 
                key={t} 
                className={`time-tab ${timeRange === t ? 'active' : ''}`}
                onClick={() => setTimeRange(t)}
              >
                {t}
              </button>
            ))}
          </div>
        </div>
        <div className="chart-container">
          {chartData.prices.length > 0 ? (
            <ReactECharts option={chartOption} style={{ height: '100%', width: '100%' }} />
          ) : (
            <div className="no-data">暂无数据</div>
          )}
        </div>
      </div>

      <div className="table-section">
        <h3 className="section-title">持仓明细</h3>
        <Table
          dataSource={portfolio}
          columns={columns}
          rowKey={(record) => record.id || record.coinType}
          pagination={false}
        />
      </div>
    </div>
  );
};

export default DashboardPage;
