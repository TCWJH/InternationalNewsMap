import { useQuery } from '@tanstack/react-query';
import { useMemo } from 'react';
import { newsApi } from '@/api/news';
import { useNewsStore } from '@/stores/newsStore';
import type { Tag, Severity, NewsItemDTO } from '@/types';

/**
 * 首页时间窗（天）：与后端 NewsService.DEFAULT_WINDOW_DAYS 保持一致。
 * 地图/侧栏/底栏只看最近 7 天，避免把整表（只增不减）每次全量拉下来。
 */
export const NEWS_WINDOW_DAYS = 7;

/**
 * 首页数据（实时/历史快照）的 query key。
 * 单独抽出来是为了让 SSE 推送只需失效这一个 key，不必 `['news']` 全军覆没。
 */
export function allNewsKey(playbackDate: string | null) {
  return ['news', playbackDate ? 'history' : 'all', playbackDate ?? NEWS_WINDOW_DAYS] as const;
}

export function useAllNews() {
  const playbackDate = useNewsStore((s) => s.playbackDate);
  return useQuery({
    queryKey: allNewsKey(playbackDate),
    queryFn: async () => {
      if (playbackDate) {
        const res = await newsApi.getHistory(playbackDate);
        return res.data;
      }
      const res = await newsApi.getAll(NEWS_WINDOW_DAYS);
      return res.data;
    },
    staleTime: playbackDate ? 0 : 5 * 60 * 1000,
  });
}

export function useCountryNews(countryCode: string | null, tag?: Tag, severity?: Severity) {
  const playbackDate = useNewsStore((s) => s.playbackDate);
  // 历史回放时 useAllNews 已加载按国家分组的快照；右侧新闻列表必须复用同一份快照，
  // 否则地图切到历史、列表仍是实时数据（回放数据不一致的根因）。
  const historyQ = useQuery({
    queryKey: allNewsKey(playbackDate),
    queryFn: async () => {
      if (playbackDate) return (await newsApi.getHistory(playbackDate)).data;
      return (await newsApi.getAll(NEWS_WINDOW_DAYS)).data;
    },
    staleTime: playbackDate ? 0 : 5 * 60 * 1000,
    enabled: !!playbackDate && !!countryCode, // 仅回放且有目标国家时复用，避免日常多一次请求
  });

  // 回放态：从快照里按国家 + 标签 + 严重度派生，保持与地图/侧栏同源。
  const historyItems = useMemo(() => {
    if (!playbackDate || !countryCode) return null;
    const items = (historyQ.data?.[countryCode] ?? []) as NewsItemDTO[];
    return items.filter(
      (n) => (!tag || n.tag === tag) && (!severity || n.severity === severity)
    );
  }, [playbackDate, countryCode, tag, severity, historyQ.data]);

  const liveQ = useQuery({
    queryKey: ['news', 'country', countryCode, tag, severity],
    queryFn: async () => {
      if (!countryCode) return [];
      const res = await newsApi.getByCountry(countryCode, tag, severity);
      return res.data;
    },
    enabled: !!countryCode && !playbackDate,
    staleTime: 2 * 60 * 1000,
  });

  if (playbackDate) {
    return {
      data: historyItems ?? [],
      isLoading: historyQ.isLoading,
      isError: historyQ.isError,
    };
  }
  return liveQ;
}

export function useNewsItem(id: number | null) {
  return useQuery({
    queryKey: ['news', 'item', id],
    queryFn: async () => {
      if (!id) return null;
      const res = await newsApi.getItem(id);
      return res.data;
    },
    enabled: !!id,
  });
}

/**
 * 按 id 批量取新闻（收藏中心用）。
 * 首页只加载最近 7 天，早于此的收藏不在窗口内——不能用首页数据兜底，必须按 id 回查。
 */
export function useNewsByIds(ids: number[]) {
  const sortedIds = useMemo(() => [...new Set(ids)].sort((a, b) => a - b), [ids]);
  return useQuery({
    queryKey: ['news', 'byIds', sortedIds],
    queryFn: async () => {
      if (!sortedIds.length) return [] as NewsItemDTO[];
      const res = await newsApi.getByIds(sortedIds);
      return res.data;
    },
    enabled: sortedIds.length > 0,
    staleTime: 5 * 60 * 1000,
  });
}

export function useNewsSearch(keyword: string) {
  return useQuery({
    queryKey: ['news', 'search', keyword],
    queryFn: async () => {
      const res = await newsApi.search(keyword);
      return res.data;
    },
    enabled: !!keyword.trim(),
    staleTime: 30 * 1000,
  });
}

export function useNewsStatistics() {
  return useQuery({
    queryKey: ['news', 'statistics'],
    queryFn: async () => {
      const res = await newsApi.getStatistics();
      return res.data;
    },
    staleTime: 5 * 60 * 1000,
  });
}

export function useNewsTrends(days: number, countryCode?: string) {
  return useQuery({
    queryKey: ['news', 'trends', days, countryCode],
    queryFn: async () => {
      const res = await newsApi.getTrends(days, countryCode);
      return res.data;
    },
    staleTime: 5 * 60 * 1000,
  });
}

export function useNewsCorrelations() {
  return useQuery({
    queryKey: ['news', 'correlations'],
    queryFn: async () => {
      const res = await newsApi.getCorrelations();
      return res.data;
    },
    staleTime: 10 * 60 * 1000,
  });
}
