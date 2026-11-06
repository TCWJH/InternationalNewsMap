import apiClient from './client';
import type {
  NewsItemDTO,
  CreateNewsRequest,
  UpdateNewsRequest,
  AdminUserDTO,
  UserStatsDTO,
  PagedNewsResponse,
} from '@/types';

export const adminApi = {
  // 新闻管理
  getPagedNews: (page = 0, size = 20) =>
    apiClient.get<PagedNewsResponse>('/admin/news/paged', { params: { page, size } }),

  createNews: (data: CreateNewsRequest) => apiClient.post<NewsItemDTO>('/admin/news', data),

  updateNews: (id: number, data: UpdateNewsRequest) =>
    apiClient.put<NewsItemDTO>(`/admin/news/${id}`, data),

  deleteNews: (id: number) => apiClient.delete(`/admin/news/${id}`),

  // 用户管理
  getUsers: () => apiClient.get<AdminUserDTO[]>('/admin/users'),

  updateUser: (id: number, data: Partial<AdminUserDTO>) =>
    apiClient.put<AdminUserDTO>(`/admin/users/${id}`, data),

  resetPassword: (id: number, newPassword: string) =>
    apiClient.put(`/admin/users/${id}/password`, { newPassword }),

  getUserStats: () => apiClient.get<UserStatsDTO>('/admin/users/stats'),

  // 聚类质检：随机抽活跃事件，含成员标题与归并得分
  getClusterAudit: (limit = 8) =>
    apiClient.get<ClusterAuditEvent[]>('/admin/cluster/audit', { params: { limit } }),
};

export interface ClusterAuditMember {
  title: string;
  publishedAt: string;
  severity: string;
  score: number;
}

export interface ClusterAuditEvent {
  eventId: number;
  title: string;
  latestTitle: string;
  tag: string;
  newsCount: number;
  keywordCount: number;
  members: ClusterAuditMember[];
}
