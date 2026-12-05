import axios from 'axios';

const API_BASE = '/InternationalNewsMap/api';

/** 收藏同步 API（需要登录，withCredentials + CSRF 由全局拦截器处理不了——这里单独建实例） */
const bookmarkClient = axios.create({
  baseURL: API_BASE,
  timeout: 15000,
  withCredentials: true,
  headers: { 'Content-Type': 'application/json' },
});

// CSRF Token 注入（与全局 apiClient 同款逻辑）
bookmarkClient.interceptors.request.use((config) => {
  const csrfToken = localStorage.getItem('csrfToken');
  if (csrfToken && ['post', 'put', 'delete'].includes(config.method?.toLowerCase() || '')) {
    config.headers['X-CSRF-TOKEN'] = csrfToken;
  }
  return config;
});

export const bookmarkApi = {
  /** 服务端收藏的新闻 id 列表 */
  list: async () => (await bookmarkClient.get<number[]>('/bookmarks')).data,
  add: async (newsId: number) => (await bookmarkClient.post(`/bookmarks/${newsId}`)).data,
  remove: async (newsId: number) => (await bookmarkClient.delete(`/bookmarks/${newsId}`)).data,
};
