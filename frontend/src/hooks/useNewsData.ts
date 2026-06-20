import { useQuery } from '@tanstack/react-query';
import { newsApi } from '@/api/news';
import { useNewsStore } from '@/stores/newsStore';
import type { Tag, Severity } from '@/types';

export function useAllNews() {
  const playbackDate = useNewsStore((s) => s.playbackDate);
  return useQuery({
    queryKey: ['news', playbackDate ? 'history' : 'all', playbackDate],
    queryFn: async () => {
      if (playbackDate) {
        const res = await newsApi.getHistory(playbackDate);
        return res.data;
      }
      const res = await newsApi.getAll();
      return res.data;
    },
    staleTime: playbackDate ? 0 : 5 * 60 * 1000,
  });
}

export function usePagedNews(page: number, size: number) {
  return useQuery({
    queryKey: ['news', 'paged', page, size],
    queryFn: async () => {
      const res = await newsApi.getPaged(page, size);
      return res.data;
    },
    staleTime: 5 * 60 * 1000,
  });
}

export function useCountryNews(countryCode: string | null, tag?: Tag, severity?: Severity) {
  return useQuery({
    queryKey: ['news', 'country', countryCode, tag, severity],
    queryFn: async () => {
      if (!countryCode) return [];
      const res = await newsApi.getByCountry(countryCode, tag, severity);
      return res.data;
    },
    enabled: !!countryCode,
    staleTime: 2 * 60 * 1000,
  });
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

export function useNewsHistory(date: string | null) {
  return useQuery({
    queryKey: ['news', 'history', date],
    queryFn: async () => {
      if (!date) return null;
      const res = await newsApi.getHistory(date);
      return res.data;
    },
    enabled: !!date,
  });
}
