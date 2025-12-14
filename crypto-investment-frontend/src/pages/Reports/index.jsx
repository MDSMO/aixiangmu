import { useState, useEffect } from 'react';
import { Button, Spin, Empty, message } from 'antd';
import { ReloadOutlined, FileTextOutlined } from '@ant-design/icons';
import { getLatestReport, generateReport, getReportList } from '../../api/report';
import './index.css';

const Reports = () => {
  const [report, setReport] = useState(null);
  const [reportList, setReportList] = useState([]);
  const [loading, setLoading] = useState(false);
  const [generating, setGenerating] = useState(false);

  useEffect(() => {
    fetchLatestReport();
    fetchReportList();
  }, []);

  const fetchLatestReport = async () => {
    setLoading(true);
    try {
      const data = await getLatestReport();
      setReport(data);
    } catch (err) {
      if (!err.message?.includes('暂无')) {
        message.error('获取报告失败');
      }
    } finally {
      setLoading(false);
    }
  };

  const fetchReportList = async () => {
    try {
      const data = await getReportList(5);
      setReportList(data || []);
    } catch (err) {
      console.error('获取报告列表失败', err);
    }
  };

  const handleGenerate = async () => {
    setGenerating(true);
    try {
      const data = await generateReport();
      setReport(data);
      fetchReportList();
      message.success('报告生成成功');
    } catch (err) {
      message.error('生成报告失败: ' + err.message);
    } finally {
      setGenerating(false);
    }
  };

  const getScoreColor = (score) => {
    if (score >= 70) return 'var(--accent-green)';
    if (score >= 50) return 'var(--accent-orange)';
    return 'var(--accent-red)';
  };

  if (loading) {
    return <div className="page-loading"><Spin size="large" /></div>;
  }

  return (
    <div className="reports-page fade-in">
      <div className="page-header">
        <h1 className="page-title">AI分析报告</h1>
        <div className="header-actions">
          <Button icon={<ReloadOutlined />} onClick={fetchLatestReport}>刷新</Button>
          <Button type="primary" icon={<FileTextOutlined />} onClick={handleGenerate} loading={generating}>
            {generating ? '生成中...' : '生成报告'}
          </Button>
        </div>
      </div>

      {!report ? (
        <div className="empty-state">
          <Empty description="暂无报告" />
          <p>点击"生成报告"开始AI分析</p>
        </div>
      ) : (
        <>
          <div className="report-header">
            <div className="score-card">
              <div className="score-ring" style={{ '--score-color': getScoreColor(report.healthScore) }}>
                <svg viewBox="0 0 100 100">
                  <circle cx="50" cy="50" r="42" className="ring-bg" />
                  <circle 
                    cx="50" cy="50" r="42" 
                    className="ring-progress"
                    style={{ strokeDasharray: `${report.healthScore * 2.64} 264` }}
                  />
                </svg>
                <div className="score-value">{report.healthScore}</div>
              </div>
              <div className="score-info">
                <div className="score-label">健康评分</div>
                <div className="score-date">{report.createdAt ? new Date(report.createdAt).toLocaleString('zh-CN') : ''}</div>
              </div>
            </div>
          </div>

          <div className="report-grid">
            {report.riskWarnings?.length > 0 && (
              <div className="report-card">
                <h3>风险预警</h3>
                <div className="warning-list">
                  {report.riskWarnings.map((w, i) => (
                    <div key={i} className={`warning-item ${w.level?.toLowerCase()}`}>
                      <div className="warning-header">
                        <span className="warning-coin">{w.coinType}</span>
                        <span className="warning-level">{w.level}</span>
                      </div>
                      <p>{w.description}</p>
                    </div>
                  ))}
                </div>
              </div>
            )}

            {report.suggestions?.length > 0 && (
              <div className="report-card">
                <h3>调整建议</h3>
                <div className="suggestion-list">
                  {report.suggestions.map((s, i) => (
                    <div key={i} className="suggestion-item">
                      <div className="suggestion-header">
                        <span className="suggestion-coin">{s.coinType}</span>
                        <span className={`suggestion-action ${s.action?.toLowerCase()}`}>
                          {s.action === 'INCREASE' ? '买入' : s.action === 'DECREASE' ? '卖出' : s.action === 'NEW' ? '新增' : '持有'}
                        </span>
                      </div>
                      <p>{s.reason}</p>
                      <div className="confidence-bar">
                        <div className="bar-track">
                          <div className="bar-fill" style={{ width: `${(s.confidence || 0) * 100}%` }}></div>
                        </div>
                        <span>{((s.confidence || 0) * 100).toFixed(0)}%</span>
                      </div>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>

          {report.summary && (
            <div className="summary-card">
              <h3>分析摘要</h3>
              <pre>{report.summary}</pre>
            </div>
          )}

          {reportList.length > 0 && (
            <div className="history-card">
              <h3>历史报告</h3>
              <div className="history-list">
                {reportList.map((r) => (
                  <div 
                    key={r.id} 
                    className={`history-item ${report?.id === r.id ? 'active' : ''}`}
                    onClick={() => setReport(r)}
                  >
                    <span>{r.createdAt ? new Date(r.createdAt).toLocaleDateString() : ''}</span>
                    <span style={{ color: getScoreColor(r.healthScore) }}>{r.healthScore}</span>
                  </div>
                ))}
              </div>
            </div>
          )}
        </>
      )}
    </div>
  );
};

export default Reports;
