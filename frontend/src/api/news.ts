import apiClient from './client';
import { getMockNewsByCountry, getMockAllNews } from '@/data/mockNewsData';
import type {
  NewsItemDTO,
  NewsStatisticsDTO,
  NewsTrendDTO,
  CountryCorrelationDTO,
  PagedNewsResponse,
} from '@/types';

// 是否使用模拟数据（后端不可用时）
let useMockData = false;

// 测试后端连接
async function testBackend(): Promise<boolean> {
  try {
    await apiClient.get('/news/statistics', { timeout: 3000 });
    return true;
  } catch {
    return false;
  }
}

// 初始化时检测后端状态
testBackend().then((available) => {
  useMockData = !available;
  if (useMockData) {
    console.warn('Backend API not available, using mock data');
  }
});

export const newsApi = {
  // 获取全部新闻（按国家分组）
  getAll: async () => {
    if (useMockData) {
      return { data: getMockAllNews() };
    }
    return apiClient.get<Record<string, NewsItemDTO[]>>('/news');
  },

  // 分页获取新闻
  getPaged: (page = 0, size = 20) =>
    apiClient.get<PagedNewsResponse>('/news/paged', { params: { page, size } }),

  // 获取指定国家新闻
  getByCountry: async (countryCode: string, tag?: string, severity?: string) => {
    if (useMockData) {
      return { data: getMockNewsByCountry(countryCode, tag, severity) };
    }
    return apiClient.get<NewsItemDTO[]>(`/news/${countryCode}`, { params: { tag, severity } });
  },

  // 获取新闻详情
  getItem: (id: number) => apiClient.get<NewsItemDTO>(`/news/item/${id}`),

  // 搜索新闻
  search: (keyword: string) =>
    apiClient.get<NewsItemDTO[]>('/news/search', { params: { keyword } }),

  // 获取统计数据
  getStatistics: () => apiClient.get<NewsStatisticsDTO>('/news/statistics'),

  // 获取趋势数据
  getTrends: (days = 7, countryCode?: string) =>
    apiClient.get<NewsTrendDTO>('/news/trends', { params: { days, countryCode } }),

  // 获取国家关联数据
  getCorrelations: () => apiClient.get<CountryCorrelationDTO[]>('/news/correlations'),

  // 获取历史快照
  getHistory: (date: string) =>
    apiClient.get<Record<string, NewsItemDTO[]>>('/news/history', { params: { date } }),
};
