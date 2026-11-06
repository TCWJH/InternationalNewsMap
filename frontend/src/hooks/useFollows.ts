import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { followApi } from '@/api/follows';
import type { FollowType } from '@/types';
import { useAuthStore } from '@/stores/authStore';

/**
 * 关注订阅 hook。未登录时 enabled=false，返回空列表由调用方引导登录。
 */
export function useFollows() {
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  return useQuery({
    queryKey: ['follows'],
    queryFn: async () => {
      const res = await followApi.list();
      return Array.isArray(res.data) ? res.data : [];
    },
    enabled: isAuthenticated,
    staleTime: 30_000,
  });
}

export function useFollowMutations() {
  const queryClient = useQueryClient();
  const invalidate = () => queryClient.invalidateQueries({ queryKey: ['follows'] });

  const add = useMutation({
    mutationFn: ({ type, targetValue }: { type: FollowType; targetValue: string }) =>
      followApi.add(type, targetValue),
    onSuccess: invalidate,
  });

  const remove = useMutation({
    mutationFn: (id: number) => followApi.remove(id),
    onSuccess: invalidate,
  });

  const markSeen = useMutation({
    mutationFn: (id: number) => followApi.markSeen(id),
    onSuccess: invalidate,
  });

  const markAllSeen = useMutation({
    mutationFn: () => followApi.markAllSeen(),
    onSuccess: invalidate,
  });

  return { add, remove, markSeen, markAllSeen };
}
