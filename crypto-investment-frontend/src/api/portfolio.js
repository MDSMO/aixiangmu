import request from './index';

export function getPortfolio() {
  return request.get('/portfolio');
}

export function getPortfolioHistory(days = 7) {
  return request.get('/portfolio/history', { params: { days } });
}
