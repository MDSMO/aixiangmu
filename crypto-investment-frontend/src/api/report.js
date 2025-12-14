import request from './index';

/**
 * 获取最新综合分析报告
 */
export const getLatestReport = () => {
  return request.get('/reports/latest');
};

/**
 * 根据ID获取报告
 * @param {number} id 报告ID
 */
export const getReportById = (id) => {
  return request.get(`/reports/${id}`);
};

/**
 * 手动触发综合分析
 * 由于 Dify AI 分析需要较长时间，设置 120 秒超时
 */
export const generateReport = () => {
  return request.post('/reports/generate', null, { timeout: 120000 });
};

/**
 * 获取报告列表
 * @param {number} limit 数量限制
 */
export const getReportList = (limit = 10) => {
  return request.get('/reports/list', { params: { limit } });
};
