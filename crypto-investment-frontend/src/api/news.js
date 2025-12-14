import request from './index';

/**
 * 获取最新新闻列表
 * @param {number} limit - 返回数量限制，默认20
 * @returns {Promise<Array>} 新闻列表
 */
export function getLatestNews(limit = 20) {
  return request.get('/news/latest', { params: { limit } });
}

/**
 * 获取今日情绪指数
 * @returns {Promise<Object>} 情绪指数数据
 */
export function getTodaySentiment() {
  return request.get('/news/today-sentiment');
}

/**
 * 手动触发新闻采集
 * @returns {Promise<string>} 触发结果消息
 */
export function triggerCollect() {
  return request.post('/news/collect');
}
