import { useQuery } from '@tanstack/react-query';
import { briefingApi } from '@/api/briefing';

/** 每日简报：当天缓存 5 分钟（后端 15 分钟刷新一次快照） */
export function useBriefing(date?: string) {
  return useQuery({
    queryKey: ['briefing', date ?? 'latest'],
    queryFn: async () => {
      const res = await briefingApi.get(date);
      return res.data;
    },
    staleTime: 5 * 60 * 1000,
  });
}

/** 可选日期（有采集数据的那些天） */
export function useBriefingDates() {
  return useQuery({
    queryKey: ['briefing', 'dates'],
    queryFn: async () => {
      const res = await briefingApi.dates(14);
      return res.data;
    },
    staleTime: 10 * 60 * 1000,
  });
}
