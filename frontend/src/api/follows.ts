import apiClient from './client';
import type { FollowItem, FollowType } from '@/types';

// ==================
// 关注订阅 API（需登录）
// ==================

export const followApi = {
  list: () => apiClient.get<FollowItem[]>('/follows'),

  add: (type: FollowType, targetValue: string) =>
    apiClient.post<FollowItem>('/follows', { type, targetValue }),

  remove: (id: number) => apiClient.delete(`/follows/${id}`),

  markSeen: (id: number) => apiClient.post(`/follows/${id}/seen`),

  markAllSeen: () => apiClient.post('/follows/seen-all'),
};
