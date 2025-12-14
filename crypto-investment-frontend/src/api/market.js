import request from './index';

/**
 * 获取单个币种价格
 */
export const getPrice = (symbol) => {
  return request.get(`/market/price/${symbol}`);
};

/**
 * 批量获取多个币种价格
 */
export const getPrices = (symbols) => {
  return request.get('/market/prices', { params: { symbols } });
};

/**
 * 获取K线数据
 * @param {string} symbol - 币种符号
 * @param {string} interval - K线间隔 (1m, 5m, 15m, 1h, 4h, 1d, 1w)
 * @param {number} limit - 数据条数
 */
export const getKlines = (symbol, interval = '1d', limit = 30) => {
  return request.get(`/market/klines/${symbol}`, { params: { interval, limit } });
};

/**
 * 获取24小时行情
 */
export const get24hTicker = (symbol) => {
  return request.get(`/market/ticker/${symbol}`);
};

/**
 * 批量获取24小时行情
 */
export const get24hTickers = (symbols) => {
  return request.get('/market/tickers', { params: { symbols } });
};
