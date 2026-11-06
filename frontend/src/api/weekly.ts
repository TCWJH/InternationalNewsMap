import apiClient from './client';
import type { WeeklyData } from '@/types';

// ==================
// 周报 API（公开读取）
// ==================

export const weeklyApi = {
  get: (weekStart?: string) =>
    apiClient.get<WeeklyData>('/weekly', {
      params: weekStart ? { weekStart } : undefined,
    }),

  weeks: () => apiClient.get<{ weekStart: string; generatedAt: string }[]>('/weekly/weeks'),
};
