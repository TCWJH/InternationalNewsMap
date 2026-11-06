import apiClient from './client';
import type { BriefingDTO, BriefingDateOption } from '@/types';

export const briefingApi = {
  /** 每日简报：不传 date 时返回最近有数据的一天 */
  get: (date?: string) =>
    apiClient.get<BriefingDTO>('/briefing', { params: date ? { date } : undefined }),

  /** 最近有数据的日期列表 */
  dates: (limit = 14) =>
    apiClient.get<BriefingDateOption[]>('/briefing/dates', { params: { limit } }),
};
