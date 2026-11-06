import apiClient from './client';
import type { EventSummary } from '@/types';

export const eventApi = {
  /** 活跃事件列表（按最近活动时间倒序） */
  list: (days = 14, limit = 50) =>
    apiClient.get<EventSummary[]>('/events', { params: { days, limit } }),

  /** 事件详情：含按时间升序的报道链 */
  detail: (id: number) => apiClient.get<EventSummary>(`/events/${id}`),
};
