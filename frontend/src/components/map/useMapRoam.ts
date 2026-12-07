/* eslint-disable react-hooks/refs -- countryFocusRef 在渲染期同步最新聚焦请求，effect 内读取以避免闭包过期。 */
/**
 * 视角相关副作用：
 * 1) georoam（滚轮缩放）监听：记录用户实际 zoom/center → 推导 LOD 与筹码条大洲；
 * 2) 外部聚焦请求（底部新闻条/搜索）：直接 setOption 覆盖视角，并同步 viewRef。
 * 滚轮 georoam 高频触发，getOption() 全量读取成本高，统一用 rAF 合帧（每帧最多处理一次）。
 */
import { useEffect, useRef, type Dispatch, type RefObject, type SetStateAction } from 'react';
import type { ECharts } from 'echarts/core';
import type { CountryFocusRequest } from '@/stores/mapStore';
import type { MapView, PopupData, PopupPos } from './worldMapTypes';
import {
  DEFAULT_CENTER,
  DEFAULT_ZOOM,
  lodFromZoom,
  nearestContinentKey,
  type LodLevel,
} from './worldMapUtils';

interface UseMapRoamParams {
  chartInstance: ECharts | null;
  viewRef: RefObject<MapView | null>;
  lodRef: RefObject<LodLevel>;
  popupCountryRef: RefObject<string | null>;
  setLod: Dispatch<SetStateAction<LodLevel>>;
  setRoamContinent: Dispatch<SetStateAction<string | null>>;
  setPopupPos: Dispatch<SetStateAction<PopupPos | null>>;
  setPopupData: Dispatch<SetStateAction<PopupData | null>>;
  countryFocus: CountryFocusRequest | null;
}

export function useMapRoam({
  chartInstance,
  viewRef,
  lodRef,
  popupCountryRef,
  setLod,
  setRoamContinent,
  setPopupPos,
  setPopupData,
  countryFocus,
}: UseMapRoamParams): void {
  // 滚轮 georoam 合帧句柄
  const roamRafRef = useRef<number | null>(null);

  // 聚焦请求引用：effect 依赖 countryFocus，但处理器统一从 ref 读取最新值
  const countryFocusRef = useRef(countryFocus);
  countryFocusRef.current = countryFocus;

  // 监听缩放/平移：记录实际视角 + 推导 LOD 与筹码条大洲
  useEffect(() => {
    if (!chartInstance) return;

    const handleRoam = () => {
      // 滚轮缩放高频触发 georoam，getOption() 全量读取成本高：rAF 合帧，每帧最多处理一次
      if (roamRafRef.current != null) return;
      roamRafRef.current = requestAnimationFrame(() => {
        roamRafRef.current = null;
        try {
          const opt = chartInstance.getOption() as unknown as {
            geo?: { zoom?: number; center?: [number, number] }[];
          };
          const geo0 = opt.geo?.[0];
          if (!geo0) return;
          const zoom = geo0.zoom ?? DEFAULT_ZOOM;
          const center: [number, number] = geo0.center ?? [DEFAULT_CENTER[0], DEFAULT_CENTER[1]];
          viewRef.current = { zoom, center };
          const nextLod: LodLevel = lodFromZoom(zoom);
          // 层级回落到 world 时清除情报框（WORLD 层级不显示国家情报）
          if (nextLod === 'world' && lodRef.current !== 'world') {
            popupCountryRef.current = null;
            setPopupPos(null);
            setPopupData(null);
          }
          setLod((prev) => (prev === nextLod ? prev : nextLod));
          const contKey = nearestContinentKey(center);
          setRoamContinent((prev) => (prev === contKey ? prev : contKey));
        } catch (e) {
          console.warn('[WorldMap] handleRoam error:', e);
        }
      });
    };

    try {
      chartInstance.on('georoam', handleRoam);
    } catch (e) {
      console.warn('[WorldMap] Failed to register georoam:', e);
    }

    return () => {
      try {
        chartInstance.off('georoam', handleRoam);
      } catch (e) {
        console.warn('[WorldMap] roam cleanup error:', e);
      }
      if (roamRafRef.current != null) {
        cancelAnimationFrame(roamRafRef.current);
        roamRafRef.current = null;
      }
    };
  }, [chartInstance, viewRef, lodRef, popupCountryRef, setLod, setRoamContinent, setPopupPos, setPopupData]);

  // 外部入口（底部新闻条 / 搜索）请求聚焦到国家：以国家级缩放直达该国中心。
  // 直接 setOption 覆盖当前视角，并同步 viewRef（regions 刷新等重建 option 时保持该视角）；
  // seq 递增保证重复聚焦同一国家也能再次触发。LOD/筹码条由 georoam 监听器在渲染后统一回读，
  // 避免在 effect 内同步 setState 造成级联渲染。
  useEffect(() => {
    if (!chartInstance || !countryFocusRef.current) return;
    const focus = countryFocusRef.current;
    try {
      viewRef.current = { zoom: focus.zoom, center: focus.center };
      chartInstance.setOption({ geo: { zoom: focus.zoom, center: focus.center } });
      requestAnimationFrame(() => {
        setLod('country');
        setRoamContinent(nearestContinentKey(focus.center));
      });
    } catch (e) {
      console.warn('[WorldMap] countryFocus error:', e);
    }
  }, [chartInstance, countryFocus, viewRef, setLod, setRoamContinent]);
}
