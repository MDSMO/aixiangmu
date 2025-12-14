import { useEffect, useState } from 'react';
import { Button, message, Spin, Empty } from 'antd';
import { ReloadOutlined, ThunderboltOutlined } from '@ant-design/icons';
import { getLatestNews, getTodaySentiment, triggerCollect } from '../../api/news';
import './index.css';

const NewsPage = () => {
  const [newsList, setNewsList] = useState([]);
  const [sentiment, setSentiment] = useState(null);
  const [loading, setLoading] = useState(false);
  const [collectLoading, setCollectLoading] = useState(false);

  useEffect(() => {
    fetchData();
    const timer = setInterval(fetchData, 60000);
    return () => clearInterval(timer);
  }, []);

  const fetchData = async () => {
    setLoading(true);
    try {
      const [newsData, sentimentData] = await Promise.all([
        getLatestNews(20),
        getTodaySentiment(),
      ]);
      setNewsList(newsData || []);
      setSentiment(sentimentData);
    } catch (e) {
      console.error(e);
      message.error('获取新闻数据失败');
    } finally {
      setLoading(false);
    }
  };

  const handleCollect = async () => {
    setCollectLoading(true);
    try {
      await triggerCollect();
      message.success('新闻采集已触发');
      setTimeout(fetchData, 2000);
    } catch (e) {
      console.error(e);
      message.error('触发采集失败');
    } finally {
      setCollectLoading(false);
    }
  };

  const index = sentiment?.index || 0;

  return (
    <div className="news-page fade-in">
      <div className="page-header">
        <h1 className="page-title">市场资讯</h1>
        <div className="header-actions">
          <Button icon={<ReloadOutlined />} onClick={fetchData} loading={loading}>刷新</Button>
          <Button type="primary" icon={<ThunderboltOutlined />} onClick={handleCollect} loading={collectLoading}>
            采集新闻
          </Button>
        </div>
      </div>

      <div className="sentiment-section">
        <div className="sentiment-card main">
          <div className="sentiment-label">市场情绪指数</div>
          <div className={`sentiment-value ${index > 0 ? 'positive' : index < 0 ? 'negative' : ''}`}>
            {index.toFixed(2)}
          </div>
          <div className="sentiment-trend">
            {index > 0 ? '↑ 看涨' : index < 0 ? '↓ 看跌' : '→ 中性'}
          </div>
        </div>
        <div className="sentiment-card">
          <div className="sentiment-label">新闻总数</div>
          <div className="sentiment-value">{sentiment?.totalNews || 0}</div>
        </div>
        <div className="sentiment-card">
          <div className="sentiment-label">看涨</div>
          <div className="sentiment-value positive">{sentiment?.bullishCount || 0}</div>
        </div>
        <div className="sentiment-card">
          <div className="sentiment-label">看跌</div>
          <div className="sentiment-value negative">{sentiment?.bearishCount || 0}</div>
        </div>
      </div>

      <div className="news-section">
        <h3>最新资讯</h3>
        {loading ? (
          <div className="news-loading"><Spin size="large" /></div>
        ) : newsList.length === 0 ? (
          <Empty description="暂无新闻" />
        ) : (
          <div className="news-list">
            {newsList.map((news) => (
              <div key={news.id} className="news-item">
                <div className="news-content">
                  <a href={news.url} target="_blank" rel="noopener noreferrer" className="news-title">
                    {news.title}
                  </a>
                  <p className="news-summary">{news.summary}</p>
                  <div className="news-meta">
                    <span className="news-source">{news.source}</span>
                    <span className="news-time">{news.createdAt ? new Date(news.createdAt).toLocaleString() : ''}</span>
                  </div>
                </div>
                <div className={`news-score ${news.sentimentScore > 0 ? 'positive' : news.sentimentScore < 0 ? 'negative' : ''}`}>
                  {news.sentimentScore > 0 ? '+' : ''}{news.sentimentScore || 0}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};

export default NewsPage;
