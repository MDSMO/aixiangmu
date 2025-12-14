import axios from 'axios';

const instance = axios.create({
  baseURL: process.env.REACT_APP_API_BASE || 'http://localhost:8080/api',
  timeout: 30000, // 默认30秒超时
});

instance.interceptors.response.use(
  (response) => {
    const res = response.data;
    if (res && typeof res === 'object') {
      if (res.success) {
        return res.data;
      }
      return Promise.reject(new Error(res.message || '请求失败'));
    }
    return response.data;
  },
  (error) => Promise.reject(error)
);

export default instance;
