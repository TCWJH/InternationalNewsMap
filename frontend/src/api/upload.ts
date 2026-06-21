import apiClient from './client';
import type { UploadResultDTO } from '@/types';

export const uploadApi = {
  // 头像上传
  uploadAvatar: (file: File) => {
    const formData = new FormData();
    formData.append('file', file);
    return apiClient.post<UploadResultDTO>('/upload/image/avatar', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
  },

  // 通用图片上传
  uploadImage: (file: File) => {
    const formData = new FormData();
    formData.append('file', file);
    return apiClient.post<UploadResultDTO>('/upload/image', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
  },

  // 新闻图片上传
  uploadNewsImage: (file: File) => {
    const formData = new FormData();
    formData.append('file', file);
    return apiClient.post<UploadResultDTO>('/upload/image/news', formData, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
  },
};
