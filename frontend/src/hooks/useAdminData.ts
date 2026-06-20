import { useQuery } from '@tanstack/react-query';
import { adminApi } from '@/api/admin';

export function useAdminPagedNews(page: number, size: number) {
  return useQuery({
    queryKey: ['admin', 'news', 'paged', page, size],
    queryFn: async () => {
      const res = await adminApi.getPagedNews(page, size);
      return res.data;
    },
  });
}

export function useAdminNews() {
  return useQuery({
    queryKey: ['admin', 'news', 'all'],
    queryFn: async () => {
      const res = await adminApi.getNews();
      return res.data;
    },
  });
}

export function useAdminUsers() {
  return useQuery({
    queryKey: ['admin', 'users'],
    queryFn: async () => {
      const res = await adminApi.getUsers();
      return res.data;
    },
  });
}
