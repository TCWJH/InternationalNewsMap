import apiClient from './client';
import {
  getMockCountry,
  getMockAllCountries,
  getMockContinents,
  getMockRiskMap,
  getMockLayers,
} from '@/data/mockCountryData';
import type {
  CountryDTO,
  CountryRiskDTO,
  CountryLayerDTO,
  ContinentDTO,
} from '@/types';

// 是否使用模拟数据（后端不可用时）
let useMockData = false;

// 测试后端连接
async function testBackend(): Promise<boolean> {
  try {
    await apiClient.get('/countries', { timeout: 3000 });
    return true;
  } catch {
    return false;
  }
}

// 初始化时检测后端状态
testBackend().then((available) => {
  useMockData = !available;
  if (useMockData) {
    console.warn('Backend API not available, using mock country data');
  }
});

export const countryApi = {
  // 获取所有国家
  getAll: async () => {
    if (useMockData) {
      return { data: getMockAllCountries() };
    }
    return apiClient.get<CountryDTO[]>('/countries');
  },

  // 获取单个国家
  get: async (code: string) => {
    if (useMockData) {
      return { data: getMockCountry(code) };
    }
    return apiClient.get<CountryDTO>(`/countries/${code}`);
  },

  // 获取所有大洲
  getContinents: async () => {
    if (useMockData) {
      return { data: getMockContinents() };
    }
    return apiClient.get<ContinentDTO[]>('/countries/continents');
  },

  // 解析国家别名
  resolve: (name: string) =>
    apiClient.get<string>('/countries/resolve', { params: { name } }),

  // 获取风险地图数据
  getRiskMap: async () => {
    if (useMockData) {
      return { data: Object.values(getMockRiskMap()) };
    }
    return apiClient.get<CountryRiskDTO[]>('/countries/risk-map');
  },

  // 获取图层数据
  getLayers: async (): Promise<{ data: CountryLayerDTO[] }> => {
    if (useMockData) {
      return { data: Object.values(getMockLayers()) };
    }
    const res = await apiClient.get<CountryLayerDTO[]>('/countries/layers');
    return { data: res.data };
  },
};
