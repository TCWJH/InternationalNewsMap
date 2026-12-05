import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from '@/stores/toastStore';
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
    onSuccess: () => {
      invalidate();
      toast('订阅成功');
    },
    onError: () => toast('订阅失败', 'err'),
  });

  const remove = useMutation({
    mutationFn: (id: number) => followApi.remove(id),
    onSuccess: () => {
      invalidate();
      toast('已取消订阅');
    },
    onError: () => toast('取消订阅失败', 'err'),
  });

  const markSeen = useMutation({
    mutationFn: (id: number) => followApi.markSeen(id),
    onSuccess: invalidate,
  });

  const markAllSeen = useMutation({
    mutationFn: () => followApi.markAllSeen(),
    onSuccess: () => {
      invalidate();
      toast('全部标记为已读');
    },
  });

  return { add, remove, markSeen, markAllSeen };
}
