/**
 * 地图点击：
 * - WORLD 层级（只见大洲名）：点击国家 = 选中所属大洲（按映射或坐标就近归属），不移动视角；
 * - 放大层级：点击国家 = 直接选中并打开该国新闻面板（无滑动动画，保证切换流畅）。
 */
import { useEffect } from 'react';
import type { ECharts } from 'echarts/core';
import { normalizeCountryName } from '@/data/countryAliases';
import type { CountryCenterMap } from '@/types';
import { nearestContinentKey, type LodLevel } from './worldMapUtils';

interface UseMapClickParams {
  chartInstance: ECharts | null;
  lod: LodLevel;
  countryCenters: CountryCenterMap;
  countryToContinentMap: Record<string, string>;
  selectCountry: (country: string | null) => void;
  selectContinent: (key: string | null) => void;
  openNewsPanel: () => void;
}

export function useMapClick({
  chartInstance,
  lod,
  countryCenters,
  countryToContinentMap,
  selectCountry,
  selectContinent,
  openNewsPanel,
}: UseMapClickParams): void {
  useEffect(() => {
    if (!chartInstance) return;

    const handleClick = (params: unknown) => {
      try {
        const p = params as { componentType?: string; name?: string };
        // 大洲标签仅作视觉标识：scatter 已全局 silent，不响应点击、不跳转、无位移动画
        if (p.componentType !== 'geo' || !p.name) return;

        const normalized = normalizeCountryName(p.name);
        // WORLD 层级（只见大洲名）：点击国家 = 选中所属大洲，右侧新闻面板显示该大洲全部新闻；
        // 不移动视角、不播放任何动画
        if (lod === 'world') {
          // 有映射直接用；未覆盖国家（后端无该大洲数据）按坐标就近归属大洲，保证点击总有响应
          const center = countryCenters[normalized];
          const contKey = countryToContinentMap[normalized] ?? (center ? nearestContinentKey(center) : null);
          if (!contKey) return;
          selectContinent(contKey);
          openNewsPanel();
          return;
        }

        // 放大层级：点击国家 = 直接选中并打开该国新闻面板（无滑动动画，保证切换流畅）
        selectCountry(normalized);
        openNewsPanel();
      } catch (e) {
        console.warn('[WorldMap] handleClick error:', e);
      }
    };

    try {
      chartInstance.on('click', handleClick);
    } catch (e) {
      console.warn('[WorldMap] Failed to register click:', e);
    }

    return () => {
      try {
        if (chartInstance) chartInstance.off('click', handleClick);
      } catch (e) {
        console.warn('[WorldMap] Cleanup error:', e);
      }
    };
  }, [chartInstance, countryToContinentMap, countryCenters, selectCountry, selectContinent, openNewsPanel, lod]);
}
