/**
 * 鼠标悬浮情报框：
 * - 仅在放大到国家名显现的层级（CONTINENT/COUNTRY）显示国家情报；
 * - WORLD 层级显示大洲情报框 + 整洲高亮描边；
 * - 跟随鼠标实时像素位置，靠近右/下边缘时翻转到鼠标另一侧；
 * - 拖拽平移期间跳过（避免与每帧 setOption 平移渲染叠加造成卡顿）。
 */
import { useEffect, type Dispatch, type RefObject, type SetStateAction } from 'react';
import type { ECharts } from 'echarts/core';
import { continentColors, continentScatterData, continents } from '@/data/continents';
import { normalizeCountryName } from '@/data/countryAliases';
import type { TFunc } from '@/i18n';
import type { RiskMapMode } from '@/stores/mapStore';
import type { CountryLayerDTO, CountryRiskDTO, NewsItemDTO } from '@/types';
import type { PopupData, PopupPos } from './worldMapTypes';
import type { LodLevel } from './worldMapUtils';

interface UseMapHoverParams {
  chartInstance: ECharts | null;
  containerRef: RefObject<HTMLDivElement | null>;
  lodRef: RefObject<LodLevel>;
  draggingRef: RefObject<boolean>;
  popupCountryRef: RefObject<string | null>;
  hoverContRef: RefObject<string | null>;
  setHoverContinent: Dispatch<SetStateAction<string | null>>;
  setPopupPos: Dispatch<SetStateAction<PopupPos | null>>;
  setPopupData: Dispatch<SetStateAction<PopupData | null>>;
  riskMapData: Record<string, CountryRiskDTO>;
  layerData: Record<string, CountryLayerDTO>;
  riskMapMode: RiskMapMode;
  newsMap: Record<string, NewsItemDTO[]> | undefined;
  countryToContinentMap: Record<string, string>;
  t: TFunc;
}

export function useMapHover({
  chartInstance,
  containerRef,
  lodRef,
  draggingRef,
  popupCountryRef,
  hoverContRef,
  setHoverContinent,
  setPopupPos,
  setPopupData,
  riskMapData,
  layerData,
  riskMapMode,
  newsMap,
  countryToContinentMap,
  t,
}: UseMapHoverParams): void {
  useEffect(() => {
    if (!chartInstance) return;

    // 当前着色模式下该国的数值说明（随界面语言切换）
    const buildModeLine = (
      riskData: { riskScore: number; newsCount: number } | undefined,
      layer: { population?: number; gdpBillions?: number } | undefined,
    ): string => {
      switch (riskMapMode) {
        case 'heatmap':
          return riskData && riskData.riskScore > 0 ? t('modeRisk', { v: Math.round(riskData.riskScore) }) : t('modeRisk', { v: '--' });
        case 'density':
          return t('modeDensity', { v: riskData?.newsCount ?? 0 });
        case 'population': {
          const pop = layer?.population;
          if (!pop) return t('modePopulation', { v: '--' });
          return pop >= 1e8 ? t('modePopulation', { v: `${(pop / 1e8).toFixed(1)}亿` }) : t('modePopulation', { v: `${(pop / 1e4).toFixed(0)}万` });
        }
        case 'gdp': {
          const gdp = layer?.gdpBillions;
          if (!gdp) return t('modeGdp', { v: '--' });
          return gdp >= 1000 ? t('modeGdp', { v: `$${(gdp / 1000).toFixed(1)}T` }) : t('modeGdp', { v: `$${Math.round(gdp)}B` });
        }
        default:
          return '';
      }
    };

    // 悬浮数据（国家情报）：跟随鼠标移动时只更新坐标，数据只在跨越到新国家时更新，避免每帧重算。
    const setDataForCountry = (name: string) => {
      const normalized = normalizeCountryName(name);
      if (popupCountryRef.current === normalized) return;
      popupCountryRef.current = normalized;
      const riskData = riskMapData[normalized];
      const layer = layerData[normalized];
      setPopupData({
        name: normalized,
        nameCn: riskData?.nameCn || layer?.nameCn || '',
        count: riskData?.newsCount ?? 0,
        modeLine: buildModeLine(riskData, layer),
        isContinent: false,
      });
    };

    // WORLD 层级（只见大洲名）：悬浮国家归属到大洲，弹"大洲情报框"——
    // 大洲名 + 覆盖国家数 + 大洲新闻总量，边框用大洲主色；同时地图上整洲高亮描边。
    const nameEnByKey = new Map<string, string>(
      continentScatterData.map((c): [string, string] => [c.key, c.nameEn]),
    );
    const setDataForContinent = (contKey: string) => {
      if (popupCountryRef.current === contKey) return;
      popupCountryRef.current = contKey;
      let total = 0;
      let covered = 0;
      if (newsMap) {
        Object.entries(newsMap).forEach(([country, items]) => {
          if (countryToContinentMap[normalizeCountryName(country)] === contKey) {
            covered++;
            total += items.length;
          }
        });
      }
      setPopupData({
        name: nameEnByKey.get(contKey) ?? contKey.toUpperCase(),
        nameCn: continents[contKey]?.name ?? contKey,
        count: total,
        modeLine: t('modeRegions', { v: covered }),
        color: continentColors[contKey],
        isContinent: true,
      });
    };

    // 信息框跟随鼠标实时像素位置（不再钉在首都坐标）。event.offsetX/Y 是相对 canvas 的像素。
    // 靠近右/下边缘时翻转到鼠标另一侧，避免信息框溢出容器。
    const handleMouseMove = (params: unknown) => {
      try {
        // 拖拽平移期间跳过悬浮处理：情报框 setState + regions 高亮刷新
        // 会与每帧的 setOption 平移渲染叠加，是拖拽卡顿的主要来源之一
        if (draggingRef.current) return;
        const p = params as {
          componentType?: string; name?: string;
          event?: { offsetX?: number; offsetY?: number };
        };
        if (p.componentType !== 'geo' || !p.name) return;
        const ev = p.event;
        if (!containerRef.current) return;

        if (lodRef.current === 'world') {
          // WORLD 层级：大洲情报框 + 整洲高亮（跨大洲才更新数据/regions，mousemove 只更新坐标）
          const contKey = countryToContinentMap[normalizeCountryName(p.name)] ?? null;
          if (!contKey) return;
          if (hoverContRef.current !== contKey) {
            hoverContRef.current = contKey;
            setHoverContinent(contKey);
          }
          setDataForContinent(contKey);
          if (ev?.offsetX == null || ev.offsetY == null) return;
          const w = containerRef.current.clientWidth;
          const h = containerRef.current.clientHeight;
          setPopupPos({
            x: ev.offsetX,
            y: ev.offsetY,
            flipX: ev.offsetX > w - 200,
            flipY: ev.offsetY > h - 140,
          });
          return;
        }

        // 放大层级：国家情报框；清除可能残留的整洲高亮
        if (hoverContRef.current !== null) {
          hoverContRef.current = null;
          setHoverContinent(null);
        }
        setDataForCountry(p.name);
        if (ev?.offsetX == null || ev.offsetY == null) return;
        const w = containerRef.current.clientWidth;
        const h = containerRef.current.clientHeight;
        setPopupPos({
          x: ev.offsetX,
          y: ev.offsetY,
          flipX: ev.offsetX > w - 200,
          flipY: ev.offsetY > h - 140,
        });
      } catch (e) {
        console.warn('[WorldMap] handleMouseMove error:', e);
      }
    };

    const handleMouseOut = () => {
      popupCountryRef.current = null;
      hoverContRef.current = null;
      setHoverContinent(null);
      setPopupPos(null);
      setPopupData(null);
    };

    try {
      // mousemove 持续跟随；mouseover 补首帧（鼠标静止进入时 mousemove 可能不触发）
      chartInstance.on('mouseover', handleMouseMove);
      chartInstance.on('mousemove', handleMouseMove);
      chartInstance.on('globalout', handleMouseOut);
    } catch (e) {
      console.warn('[WorldMap] Failed to register hover:', e);
    }

    return () => {
      try {
        if (chartInstance) {
          chartInstance.off('mouseover', handleMouseMove);
          chartInstance.off('mousemove', handleMouseMove);
          chartInstance.off('globalout', handleMouseOut);
        }
      } catch (e) {
        console.warn('[WorldMap] Hover cleanup error:', e);
      }
    };
  }, [
    chartInstance,
    containerRef,
    lodRef,
    draggingRef,
    popupCountryRef,
    hoverContRef,
    setHoverContinent,
    setPopupPos,
    setPopupData,
    riskMapData,
    layerData,
    riskMapMode,
    newsMap,
    countryToContinentMap,
    t,
  ]);
}
