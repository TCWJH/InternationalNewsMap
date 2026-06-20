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
  getNews: () => apiClient.get<NewsItemDTO[]>('/admin/news'),

  getPagedNews: (page = 0, size = 20) =>
    apiClient.get<PagedNewsResponse>('/admin/news/paged', { params: { page, size } }),

  createNews: (data: CreateNewsRequest) => apiClient.post<NewsItemDTO>('/admin/news', data),

  updateNews: (id: number, data: UpdateNewsRequest) =>
    apiClient.put<NewsItemDTO>(`/admin/news/${id}`, data),

  deleteNews: (id: number) => apiClient.delete(`/admin/news/${id}`),

  // 用户管理
  getUsers: () => apiClient.get<AdminUserDTO[]>('/admin/users'),

  getUser: (id: number) => apiClient.get<AdminUserDTO>(`/admin/users/${id}`),

  updateUser: (id: number, data: Partial<AdminUserDTO>) =>
    apiClient.put<AdminUserDTO>(`/admin/users/${id}`, data),

  resetPassword: (id: number, newPassword: string) =>
    apiClient.put(`/admin/users/${id}/password`, { newPassword }),

  getUserStats: () => apiClient.get<UserStatsDTO>('/admin/users/stats'),
};
