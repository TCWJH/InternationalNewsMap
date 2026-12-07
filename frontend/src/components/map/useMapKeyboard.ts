/**
 * 键盘平移（默认 WASD，可切方向键）与键盘缩放（加减键，缩放方式偏好默认滚轮）：
 * 持续按住平滑移动（30ms 步进），视角中心钳制在经纬度边界内；输入框聚焦时不响应。
 */
import { useEffect, type Dispatch, type RefObject, type SetStateAction } from 'react';
import type { ECharts } from 'echarts/core';
import type { PanKeyMode, ZoomMode } from '@/stores/settingsStore';
import type { MapView, PopupData, PopupPos } from './worldMapTypes';
import {
  BOUND_LAT,
  BOUND_LON,
  DEFAULT_CENTER,
  DEFAULT_ZOOM,
  clamp,
  lodFromZoom,
  nearestContinentKey,
  type LodLevel,
} from './worldMapUtils';

interface UseMapKeyboardParams {
  chartInstance: ECharts | null;
  containerRef: RefObject<HTMLDivElement | null>;
  viewRef: RefObject<MapView | null>;
  panKeys: PanKeyMode;
  zoomMode: ZoomMode;
  popupCountryRef: RefObject<string | null>;
  setLod: Dispatch<SetStateAction<LodLevel>>;
  setRoamContinent: Dispatch<SetStateAction<string | null>>;
  setPopupPos: Dispatch<SetStateAction<PopupPos | null>>;
  setPopupData: Dispatch<SetStateAction<PopupData | null>>;
}

export function useMapKeyboard({
  chartInstance,
  containerRef,
  viewRef,
  panKeys,
  zoomMode,
  popupCountryRef,
  setLod,
  setRoamContinent,
  setPopupPos,
  setPopupData,
}: UseMapKeyboardParams): void {
  useEffect(() => {
    if (!chartInstance) return;
    const PAN_PX = 12; // 每步移动等效像素
    const pressed = new Set<'n' | 's' | 'w' | 'e'>();
    let timer: ReturnType<typeof setInterval> | null = null;
    // 每像素经纬度增量缓存：按住期间 zoom 不变，无需每步（30ms）都做 3 次 convertFromPixel；
    // 缩放变化（zoom 值不同）时自动失效重算
    let rateCache: { zoom: number; lonPerPx: number; latPerPx: number } | null = null;

    const getRates = (): { lonPerPx: number; latPerPx: number } | null => {
      const rect = containerRef.current?.getBoundingClientRect();
      if (!rect) return null;
      const zoom = viewRef.current?.zoom ?? DEFAULT_ZOOM;
      if (rateCache && rateCache.zoom === zoom) return rateCache;
      const cx = rect.width / 2;
      const cy = rect.height / 2;
      const g0 = chartInstance.convertFromPixel('geo', [cx, cy]);
      const gx = chartInstance.convertFromPixel('geo', [cx + 10, cy]);
      const gy = chartInstance.convertFromPixel('geo', [cx, cy + 10]);
      if (!Array.isArray(g0) || !Array.isArray(gx) || !Array.isArray(gy)) return null;
      const lonPerPx = (gx[0] - g0[0]) / 10;
      const latPerPx = (g0[1] - gy[1]) / 10;
      if (!Number.isFinite(lonPerPx) || !Number.isFinite(latPerPx)) return null;
      rateCache = { zoom, lonPerPx, latPerPx };
      return rateCache;
    };

    const isTypingTarget = (e: KeyboardEvent) => {
      const t = e.target as HTMLElement | null;
      return !!t && (t instanceof HTMLInputElement || t instanceof HTMLTextAreaElement || t.isContentEditable);
    };

    const dirOf = (code: string): 'n' | 's' | 'w' | 'e' | null => {
      if (panKeys === 'wasd') {
        if (code === 'KeyW') return 'n';
        if (code === 'KeyS') return 's';
        if (code === 'KeyA') return 'w';
        if (code === 'KeyD') return 'e';
        return null;
      }
      if (code === 'ArrowUp') return 'n';
      if (code === 'ArrowDown') return 's';
      if (code === 'ArrowLeft') return 'w';
      if (code === 'ArrowRight') return 'e';
      return null;
    };

    const moveOnce = () => {
      try {
        const rates = getRates();
        if (!rates) return;
        const [baseLon, baseLat] = viewRef.current?.center ?? [DEFAULT_CENTER[0], DEFAULT_CENTER[1]];
        let lon = baseLon;
        let lat = baseLat;
        if (pressed.has('n')) lat += rates.latPerPx * PAN_PX;
        if (pressed.has('s')) lat -= rates.latPerPx * PAN_PX;
        if (pressed.has('e')) lon += rates.lonPerPx * PAN_PX;
        if (pressed.has('w')) lon -= rates.lonPerPx * PAN_PX;
        lon = clamp(lon, BOUND_LON[0], BOUND_LON[1]);
        lat = clamp(lat, BOUND_LAT[0], BOUND_LAT[1]);
        viewRef.current = { zoom: viewRef.current?.zoom ?? DEFAULT_ZOOM, center: [lon, lat] };
        chartInstance.setOption({ geo: { center: [lon, lat] } });
        const contKey = nearestContinentKey([lon, lat]);
        setRoamContinent((prev) => (prev === contKey ? prev : contKey));
      } catch (e) {
        console.warn('[WorldMap] keyboard pan error:', e);
      }
    };

    const startTimer = () => {
      if (timer == null) timer = setInterval(moveOnce, 30);
    };
    const stopTimer = () => {
      if (timer != null) {
        clearInterval(timer);
        timer = null;
      }
    };

    const zoomStep = (dir: 1 | -1) => {
      try {
        const opt = chartInstance.getOption() as unknown as { geo?: { zoom?: number }[] };
        const cur = opt.geo?.[0]?.zoom ?? viewRef.current?.zoom ?? DEFAULT_ZOOM;
        const next = clamp(cur + dir * 0.3, 1, 8);
        viewRef.current = { zoom: next, center: viewRef.current?.center ?? [DEFAULT_CENTER[0], DEFAULT_CENTER[1]] };
        chartInstance.setOption({ geo: { zoom: next } });
        const nextLod: LodLevel = lodFromZoom(next);
        setLod((prev) => (prev === nextLod ? prev : nextLod));
        // 层级回落到 world 时清除情报框
        if (nextLod === 'world') {
          popupCountryRef.current = null;
          setPopupPos(null);
          setPopupData(null);
        }
      } catch (e) {
        console.warn('[WorldMap] keyboard zoom error:', e);
      }
    };

    const onKeyDown = (e: KeyboardEvent) => {
      if (e.ctrlKey || e.metaKey || e.altKey) return;
      if (isTypingTarget(e)) return;
      const d = dirOf(e.code);
      if (d) {
        e.preventDefault();
        pressed.add(d);
        startTimer();
        return;
      }
      if (zoomMode === 'keys') {
        if (e.code === 'Equal' || e.code === 'NumpadAdd') {
          e.preventDefault();
          zoomStep(1);
        } else if (e.code === 'Minus' || e.code === 'NumpadSubtract') {
          e.preventDefault();
          zoomStep(-1);
        }
      }
    };

    const onKeyUp = (e: KeyboardEvent) => {
      const d = dirOf(e.code);
      if (d) {
        pressed.delete(d);
        if (pressed.size === 0) stopTimer();
      }
    };

    const onWindowBlur = () => {
      pressed.clear();
      stopTimer();
    };

    window.addEventListener('keydown', onKeyDown);
    window.addEventListener('keyup', onKeyUp);
    window.addEventListener('blur', onWindowBlur);
    return () => {
      window.removeEventListener('keydown', onKeyDown);
      window.removeEventListener('keyup', onKeyUp);
      window.removeEventListener('blur', onWindowBlur);
      stopTimer();
    };
  }, [
    chartInstance,
    containerRef,
    viewRef,
    panKeys,
    zoomMode,
    popupCountryRef,
    setLod,
    setRoamContinent,
    setPopupPos,
    setPopupData,
  ]);
}
