import { useQuery } from '@tanstack/react-query';
import { weeklyApi } from '@/api/weekly';

/** 周报内容；weekStart 为空取最新数据所在周 */
export function useWeekly(weekStart?: string) {
  return useQuery({
    queryKey: ['weekly', weekStart ?? 'latest'],
    queryFn: async () => {
      const res = await weeklyApi.get(weekStart);
      return res.data;
    },
    staleTime: 10 * 60_000,
  });
}

export function useWeeklyWeeks() {
  return useQuery({
    queryKey: ['weekly-weeks'],
    queryFn: async () => {
      const res = await weeklyApi.weeks();
      return Array.isArray(res.data) ? res.data : [];
    },
    staleTime: 10 * 60_000,
  });
}
