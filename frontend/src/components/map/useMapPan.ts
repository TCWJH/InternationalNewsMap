/**
 * 自定义边界拖拽平移：容器内任意位置（含海域/空白）按下即可拖动，
 * window 级 mousemove 使指针移出画布后拖拽不中断；中心点钳制在经纬度边界内。
 * 拖拽期间每渲染帧最多应用一次中心点（rAF 合帧），并暂时抑制悬浮情报框。
 */
import { useEffect, useRef, type Dispatch, type RefObject, type SetStateAction } from 'react';
import type { ECharts } from 'echarts/core';
import type { MapView, PopupData, PopupPos } from './worldMapTypes';
import { BOUND_LAT, BOUND_LON, DEFAULT_CENTER, DEFAULT_ZOOM, clamp, nearestContinentKey } from './worldMapUtils';

/** 拖拽状态：起点像素 / 起点中心 / 每像素经纬度增量 */
interface PanState {
  startX: number;
  startY: number;
  center: [number, number];
  lonPerPx: number;
  latPerPx: number;
}

interface UseMapPanParams {
  chartInstance: ECharts | null;
  containerRef: RefObject<HTMLDivElement | null>;
  viewRef: RefObject<MapView | null>;
  draggingRef: RefObject<boolean>;
  popupCountryRef: RefObject<string | null>;
  hoverContRef: RefObject<string | null>;
  setPopupPos: Dispatch<SetStateAction<PopupPos | null>>;
  setPopupData: Dispatch<SetStateAction<PopupData | null>>;
  setRoamContinent: Dispatch<SetStateAction<string | null>>;
}

export function useMapPan({
  chartInstance,
  containerRef,
  viewRef,
  draggingRef,
  popupCountryRef,
  hoverContRef,
  setPopupPos,
  setPopupData,
  setRoamContinent,
}: UseMapPanParams): void {
  // 拖拽状态（仅本 hook 使用）
  const panRef = useRef<PanState | null>(null);
  // 拖拽流畅性：最新待应用中心点 + rAF 句柄
  const pendingCenterRef = useRef<[number, number] | null>(null);
  const panRafRef = useRef<number | null>(null);

  useEffect(() => {
    if (!chartInstance || !containerRef.current) return;
    const container = containerRef.current;

    const onPanStart = (e: MouseEvent) => {
      if (e.button !== 0) return;
      // HUD/筹码条等交互控件不触发地图拖拽
      const target = e.target as HTMLElement | null;
      if (target && target.closest('button, select, [class*="zoomHud"], [class*="chip"]')) return;

      const rect = container.getBoundingClientRect();
      const px = e.clientX - rect.left;
      const py = e.clientY - rect.top;
      // 起点 geo 坐标 + 每像素经纬度增量（拖拽期间 zoom 不变，可视为常数）
      const g0 = chartInstance.convertFromPixel('geo', [px, py]);
      const gx = chartInstance.convertFromPixel('geo', [px + 10, py]);
      const gy = chartInstance.convertFromPixel('geo', [px, py + 10]);
      if (!Array.isArray(g0) || !Array.isArray(gx) || !Array.isArray(gy)) return;
      const lonPerPx = (gx[0] - g0[0]) / 10;
      const latPerPx = (g0[1] - gy[1]) / 10; // 屏幕向下 = 纬度减少，取正值
      if (!Number.isFinite(lonPerPx) || !Number.isFinite(latPerPx) || lonPerPx === 0 || latPerPx === 0) return;
      const startCenter = viewRef.current?.center ?? [DEFAULT_CENTER[0], DEFAULT_CENTER[1]];
      panRef.current = { startX: e.clientX, startY: e.clientY, center: [startCenter[0], startCenter[1]], lonPerPx, latPerPx };
      // 拖拽开始：进入"拖拽中"状态，抑制悬浮情报框（每帧 setState 重渲染是卡顿来源之一）。
      // 注意：只清 popup 相关状态（纯 DOM 更新，regions/option 不变、图表不重渲染）；
      // 若在此清除 hoverContinent 会导致 regions 重建，mousedown→click 之间图表重渲染会吞掉点击事件
      draggingRef.current = true;
      popupCountryRef.current = null;
      hoverContRef.current = null;
      setPopupPos(null);
      setPopupData(null);
      e.preventDefault();
    };

    // rAF 合帧：mousemove 事件频率（高刷屏 120Hz+）远高于渲染帧率，
    // 每个事件都 setOption 会导致 ECharts 全量重渲染排队堆积 → 卡顿。
    // 这里只记录最新目标中心点，每渲染帧最多应用一次。
    const applyPendingCenter = () => {
      panRafRef.current = null;
      const target = pendingCenterRef.current;
      if (!target) return;
      pendingCenterRef.current = null;
      // 中心点无实际变化（如纯点击未拖动）时不触发 setOption，
      // 避免图表更新管线干扰 click 事件、也省掉无意义重渲染
      const prevCenter = viewRef.current?.center;
      if (prevCenter && prevCenter[0] === target[0] && prevCenter[1] === target[1]) return;
      viewRef.current = { zoom: viewRef.current?.zoom ?? DEFAULT_ZOOM, center: target };
      chartInstance.setOption({ geo: { center: target } });
      const contKey = nearestContinentKey(target);
      setRoamContinent((prev) => (prev === contKey ? prev : contKey));
    };

    const onPanMove = (e: MouseEvent) => {
      const pan = panRef.current;
      if (!pan) return;
      const dx = e.clientX - pan.startX;
      const dy = e.clientY - pan.startY;
      // 拖动内容跟随鼠标：内容右移 = 视角中心西移；内容下移 = 视角中心北移
      const newLon = clamp(pan.center[0] - dx * pan.lonPerPx, BOUND_LON[0], BOUND_LON[1]);
      const newLat = clamp(pan.center[1] + dy * pan.latPerPx, BOUND_LAT[0], BOUND_LAT[1]);
      pendingCenterRef.current = [newLon, newLat];
      if (panRafRef.current == null) {
        panRafRef.current = requestAnimationFrame(applyPendingCenter);
      }
    };

    const onPanEnd = () => {
      panRef.current = null;
      draggingRef.current = false;
      // 帧收尾：若还有未应用的中心点，立即应用一次保证拖拽终点精确
      if (panRafRef.current != null) {
        cancelAnimationFrame(panRafRef.current);
        applyPendingCenter();
      }
      pendingCenterRef.current = null;
    };

    container.addEventListener('mousedown', onPanStart);
    window.addEventListener('mousemove', onPanMove);
    window.addEventListener('mouseup', onPanEnd);
    window.addEventListener('blur', onPanEnd);
    return () => {
      container.removeEventListener('mousedown', onPanStart);
      window.removeEventListener('mousemove', onPanMove);
      window.removeEventListener('mouseup', onPanEnd);
      window.removeEventListener('blur', onPanEnd);
      if (panRafRef.current != null) {
        cancelAnimationFrame(panRafRef.current);
        panRafRef.current = null;
      }
      pendingCenterRef.current = null;
      draggingRef.current = false;
    };
  }, [chartInstance, containerRef, viewRef, draggingRef, popupCountryRef, hoverContRef, setPopupPos, setPopupData, setRoamContinent]);
}
