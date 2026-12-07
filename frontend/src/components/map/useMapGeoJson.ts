/**
 * GeoJSON 加载：按 MAP_DATA_URLS 顺序尝试（本地静态资源优先，失败回退公网 CDN），
 * 成功后写入 mapStore 并注册到 ECharts，同时维护加载中/失败状态。
 */
import { useEffect, useState } from 'react';
import { echarts } from '@/hooks/useECharts';
import { useMapStore } from '@/stores/mapStore';
import type { GeoJson } from '@/types';
import { MAP_DATA_URLS } from './worldMapUtils';

export interface UseMapGeoJsonResult {
  geoJsonLoaded: boolean;
  loadError: string | null;
}

export function useMapGeoJson(): UseMapGeoJsonResult {
  const setGeoJsonData = useMapStore((s) => s.setGeoJsonData);
  const [geoJsonLoaded, setGeoJsonLoaded] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);

  // 加载 GeoJSON
  useEffect(() => {
    let cancelled = false;
    let tryCount = 0;
    const load = async () => {
      while (tryCount < MAP_DATA_URLS.length) {
        if (cancelled) return;
        const url = MAP_DATA_URLS[tryCount];
        try {
          const res = await fetch(url);
          if (!res.ok) throw new Error(`HTTP ${res.status}`);
          const data = (await res.json()) as GeoJson;
          if (cancelled) return;
          setGeoJsonData(data);
          // GeoJson 是宽松的业务类型（geometry.type 为 string），echarts 要求 GeoJSONSourceInput，
          // 两者结构不兼容无法直接断言；此处与原实现一致：未经类型约束直接透传。
          echarts.registerMap('world', data as unknown as Parameters<typeof echarts.registerMap>[1]);
          setGeoJsonLoaded(true);
          setLoadError(null);
          console.info(`[WorldMap] GeoJSON loaded from: ${url}`);
          return;
        } catch (err) {
          console.warn(`[WorldMap] Failed to load ${url}:`, err);
          tryCount++;
        }
      }
      if (!cancelled) {
        setLoadError('地图数据加载失败，请检查网络或后端服务');
        console.error('[WorldMap] All GeoJSON sources failed');
      }
    };
    load();
    return () => {
      cancelled = true;
    };
  }, [setGeoJsonData]);

  return { geoJsonLoaded, loadError };
}
