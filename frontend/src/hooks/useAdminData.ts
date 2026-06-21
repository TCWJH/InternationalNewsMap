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

export function useAdminUsers() {
  return useQuery({
    queryKey: ['admin', 'users'],
    queryFn: async () => {
      const res = await adminApi.getUsers();
      return res.data;
    },
  });
}

export function useUserStats() {
  return useQuery({
    queryKey: ['admin', 'users', 'stats'],
    queryFn: async () => {
      const res = await adminApi.getUserStats();
      return res.data;
    },
    refetchInterval: 30000,
  });
}
