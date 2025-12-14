import { useEffect, useState } from 'react';
import { Spin, Button, message, Table, Progress } from 'antd';
import { DownloadOutlined } from '@ant-design/icons';
import { Pie } from '@ant-design/charts';
import { getPortfolio } from '../../api/portfolio';
import './index.css';

const PortfolioPage = () => {
  const [portfolio, setPortfolio] = useState([]);
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    fetchData();
  }, []);

  const fetchData = async () => {
    setLoading(true);
    try {
      const data = await getPortfolio();
      setPortfolio(data || []);
    } catch (e) {
      console.error(e);
      message.error('获取持仓数据失败');
    } finally {
      setLoading(false);
    }
  };

  const handleExport = () => {
    if (!portfolio.length) {
      message.warning('暂无数据可导出');
      return;
    }
    const header = ['币种', '数量', '占比(%)', '美元价值', '更新时间'];
    const rows = portfolio.map((p) => [p.coinType, p.amount, p.percentage, p.usdValue, p.updatedAt]);
    const csvContent = [header, ...rows].map((row) => row.map((cell) => `"${cell ?? ''}"`).join(',')).join('\n');
    const blob = new Blob(["\ufeff" + csvContent], { type: 'text/csv;charset=utf-8;' });
    const url = window.URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'portfolio.csv';
    a.click();
    window.URL.revokeObjectURL(url);
  };

  const totalValue = portfolio.reduce((sum, p) => sum + (p.usdValue || 0), 0);

  const pieData = portfolio.map((item) => ({
    type: item.coinType,
    value: Number(item.percentage || 0),
  }));

  const pieConfig = {
    data: pieData,
    angleField: 'value',
    colorField: 'type',
    radius: 0.9,
    innerRadius: 0.65,
    label: false,
    legend: false,
    statistic: {
      title: {
        content: '总计',
        style: { color: '#555', fontSize: '12px' },
      },
      content: {
        content: `$${totalValue.toLocaleString()}`,
        style: { color: '#fff', fontSize: '20px', fontWeight: '600' },
      },
    },
    color: ['#ff6b00', '#4a9eff', '#00c853', '#ffab00'],
  };

  if (loading) {
    return <div className="page-loading"><Spin size="large" /></div>;
  }

  return (
    <div className="portfolio-page fade-in">
      <div className="page-header">
        <h1 className="page-title">持仓统计</h1>
        <Button icon={<DownloadOutlined />} onClick={handleExport}>导出</Button>
      </div>

      <div className="portfolio-grid">
        <div className="chart-card">
          <h3>持仓分布</h3>
          <div className="pie-container">
            <Pie {...pieConfig} />
          </div>
          <div className="legend-list">
            {portfolio.map((item, i) => (
              <div key={item.id || i} className="legend-item">
                <span className="legend-dot" style={{ background: ['#ff6b00', '#4a9eff', '#00c853', '#ffab00'][i % 4] }}></span>
                <span className="legend-name">{item.coinType}</span>
                <span className="legend-value">{item.percentage}%</span>
              </div>
            ))}
          </div>
        </div>

        <div className="holdings-card">
          <h3>持仓明细</h3>
          <div className="holdings-list">
            {portfolio.map((item, index) => {
              const profitRate = parseFloat(item.profitRate) || 0;
              return (
                <div key={item.id || index} className="holding-item">
                  <div className="holding-info">
                    <div className="coin-icon">{item.coinType?.charAt(0)}</div>
                    <div>
                      <div className="coin-name">{item.coinType}</div>
                      <div className="coin-amount">{item.amount?.toLocaleString()} 枚</div>
                    </div>
                  </div>
                  <div className="holding-value">
                    <div className="value-usd">${(item.usdValue || 0).toLocaleString()}</div>
                    <div className={`value-percent ${profitRate >= 0 ? 'positive' : 'negative'}`}>
                      {profitRate >= 0 ? '+' : ''}{profitRate.toFixed(2)}%
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      </div>

      <div className="table-card">
        <h3>持仓记录</h3>
        <Table
          dataSource={portfolio}
          rowKey={(record) => record.id || record.coinType}
          pagination={false}
          columns={[
            {
              title: '资产',
              dataIndex: 'coinType',
              key: 'coinType',
              render: (text, record) => (
                <div className="asset-cell">
                  <div className="coin-icon small">{text?.charAt(0)}</div>
                  <div>
                    <div>{text}</div>
                    <div className="price-small">${record.currentPrice?.toLocaleString() || '-'}</div>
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
              title: '数量',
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
              render: (val) => `${val}%`,
            },
          ]}
        />
      </div>
    </div>
  );
};

export default PortfolioPage;
