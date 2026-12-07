/* eslint-disable react-hooks/refs, react-hooks/immutability -- 视角保持模式：viewRef/viewKeyRef/lodRef 在事件处理器中写入，
   在 option 构建时读取以还原用户当前 zoom/center（避免 regions/LOD 更新触发 re-setOption 时视角被打回预设）。
   ref 只在事件回调/渲染同步中写入、渲染期只读，时序安全。 */
import { useEffect, useRef, useState, useMemo } from 'react';
import { useECharts } from '@/hooks/useECharts';
import { useMapStore } from '@/stores/mapStore';
import { useUiStore } from '@/stores/uiStore';
import { useRiskMap, useLayers } from '@/hooks/useCountryData';
import { useAllNews } from '@/hooks/useNewsData';
import { useThemeStore, chartTheme } from '@/stores/themeStore';
import { useSettingsStore } from '@/stores/settingsStore';
import { normalizeCountryName } from '@/data/countryAliases';
import { useT } from '@/i18n';
import type { EChartsOption } from 'echarts';
import styles from './WorldMap.module.css';
import { MapChipBar } from './MapChipBar';
import { MapLegend } from './MapLegend';
import { MapPopup } from './MapPopup';
import { MapZoomHud } from './MapZoomHud';
import { useMapClick } from './useMapClick';
import { useMapGeoJson } from './useMapGeoJson';
import { useMapHover } from './useMapHover';
import { useMapKeyboard } from './useMapKeyboard';
import { useMapPan } from './useMapPan';
import { useMapRoam } from './useMapRoam';
import { buildMapOption, buildRegions } from './worldMapOption';
import type { ChipItem, MapView, PopupData, PopupPos } from './worldMapTypes';
import { DEFAULT_CENTER, DEFAULT_ZOOM, type LodLevel } from './worldMapUtils';

export function WorldMap() {
  const containerRef = useRef<HTMLDivElement>(null);
  const { geoJsonLoaded, loadError } = useMapGeoJson();
  const [popupPos, setPopupPos] = useState<PopupPos | null>(null);
  const [popupData, setPopupData] = useState<PopupData | null>(null);
  // 当前悬浮目标（避免 mousemove 每帧重算 popup 数据）：值为国家名或大洲 key
  const popupCountryRef = useRef<string | null>(null);
  // WORLD 层级悬浮的大洲：地图 regions 对整洲国家高亮描边（形成"大洲边界"视觉）
  const hoverContRef = useRef<string | null>(null);
  const [hoverContinent, setHoverContinent] = useState<string | null>(null);

  // 缩放层级与拖拽所在大洲（自由缩放/平移时驱动 LOD 与国家筹码条）
  const [lod, setLod] = useState<LodLevel>('world');
  const [roamContinent, setRoamContinent] = useState<string | null>(null);
  // 用户缩放/平移后的实际视角（避免 regions 刷新等 re-setOption 时把 zoom 打回原位）
  const viewRef = useRef<MapView | null>(null);
  // 拖拽中标记：抑制悬浮情报框的 setState 重渲染
  const draggingRef = useRef(false);
  // LOD 的 ref 镜像：事件处理器读取最新层级，避免闭包过期
  const lodRef = useRef(lod);
  lodRef.current = lod;
  // 视图模式 key：切换全球/大洲时用于清空用户视角
  const viewKeyRef = useRef('');

  const isGlobalView = useMapStore((s) => s.isGlobalView);
  const currentContinent = useMapStore((s) => s.currentContinent);
  // 地图快捷键偏好（设置面板可切换）：WASD/方向键平移，滚轮/加减键缩放
  const panKeys = useSettingsStore((s) => s.panKeys);
  const zoomMode = useSettingsStore((s) => s.zoomMode);
  const selectCountry = useMapStore((s) => s.selectCountry);
  const selectContinent = useMapStore((s) => s.selectContinent);
  const resetToGlobal = useMapStore((s) => s.resetToGlobal);
  const riskMapMode = useMapStore((s) => s.riskMapMode);
  const riskMapData = useMapStore((s) => s.riskMapData);
  const layerData = useMapStore((s) => s.layerData);
  const countryFocus = useMapStore((s) => s.countryFocus);
  const fontSizeRegions = useMapStore((s) => s.fontSizeRegions);
  const countryCenters = useMapStore((s) => s.countryCenters);
  const countryToContinentMap = useMapStore((s) => s.countryToContinentMap);

  const openNewsPanel = useUiStore((s) => s.openNewsPanel);
  const t = useT();

  const { data: riskMap } = useRiskMap();
  const { data: layers } = useLayers();
  const { data: newsMap } = useAllNews();

  // 视图模式切换（全球 ↔ 大洲）时清空用户视角，让 option 回到预设 zoom/center
  const viewKey = isGlobalView ? 'global' : (currentContinent?.key ?? 'global');
  if (viewKeyRef.current !== viewKey) {
    viewKeyRef.current = viewKey;
    viewRef.current = null;
  }

  // 同步风险地图数据到 store
  useEffect(() => {
    if (riskMap) useMapStore.getState().setRiskMapData(riskMap);
  }, [riskMap]);

  useEffect(() => {
    if (layers) useMapStore.getState().setLayerData(layers);
  }, [layers]);

  // 主题色板：亮暗切换时重建地图底色/描边/文字（订阅 theme 保证 hooks 一致性）。
  // 关键：必须 useMemo —— chartTheme 每次调用返回新对象，若直接用作 option useMemo 的依赖，
  // 任何无关 setState（如情报框位置更新）都会使 option 重建 → 全量 setOption 重渲染整张地图
  const theme = useThemeStore((s) => s.theme);
  const ct = useMemo(() => chartTheme(theme), [theme]);

  // 构建 regions 配置：着色随模式，标签随 LOD 逐层展开（纯函数见 worldMapOption）
  const regions = useMemo(
    () =>
      buildRegions({
        fontSizeRegions,
        riskMapData,
        layerData,
        riskMapMode,
        palette: ct,
        theme,
        lod,
        hoverContinent,
        countryToContinentMap,
      }),
    [fontSizeRegions, riskMapData, layerData, riskMapMode, ct, theme, lod, hoverContinent, countryToContinentMap],
  );

  // 统一 option：全球/大洲共用一个 geo（roam 开启，自由缩放拖拽），LOD 控制标签显隐
  const option: EChartsOption = useMemo(
    () =>
      buildMapOption({
        isGlobalView,
        currentContinent,
        view: viewRef.current,
        lod,
        zoomMode,
        palette: ct,
        regions,
      }),
    [isGlobalView, currentContinent, regions, lod, ct, zoomMode],
  );

  const { chartInstance } = useECharts(containerRef, geoJsonLoaded ? option : null, [isGlobalView, currentContinent, regions, lod]);

  // 视角副作用：georoam（滚轮缩放）推导 LOD/大洲 + 外部聚焦请求
  useMapRoam({
    chartInstance,
    viewRef,
    lodRef,
    popupCountryRef,
    setLod,
    setRoamContinent,
    setPopupPos,
    setPopupData,
    countryFocus,
  });
  // 自定义边界拖拽平移（rAF 合帧）
  useMapPan({
    chartInstance,
    containerRef,
    viewRef,
    draggingRef,
    popupCountryRef,
    hoverContRef,
    setPopupPos,
    setPopupData,
    setRoamContinent,
  });
  // 键盘平移/缩放
  useMapKeyboard({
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
  });
  // 点击选国/选洲
  useMapClick({
    chartInstance,
    lod,
    countryCenters,
    countryToContinentMap,
    selectCountry,
    selectContinent,
    openNewsPanel,
  });
  // 悬浮情报框 + WORLD 层级整洲高亮
  useMapHover({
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
  });

  // 国家筹码条：当前大洲内有新闻的国家按条数降序（解决欧洲小国难点中）
  const displayContinentKey = currentContinent?.key ?? roamContinent;
  const chipItems = useMemo<ChipItem[]>(() => {
    if (!displayContinentKey || !newsMap) return [];
    const counts = new Map<string, number>();
    Object.entries(newsMap).forEach(([country, items]) => {
      const norm = normalizeCountryName(country);
      if (countryToContinentMap[norm] === displayContinentKey) {
        counts.set(norm, (counts.get(norm) || 0) + items.length);
      }
    });
    return [...counts.entries()].sort((a, b) => b[1] - a[1]).slice(0, 16);
  }, [displayContinentKey, newsMap, countryToContinentMap]);

  // 复位到全球视角
  const handleReset = () => {
    viewRef.current = null;
    viewKeyRef.current = 'global';
    setLod('world');
    setRoamContinent(null);
    resetToGlobal();
    chartInstance?.setOption({ geo: { zoom: DEFAULT_ZOOM, center: [DEFAULT_CENTER[0], DEFAULT_CENTER[1]] } });
  };

  return (
    <div className={styles.mapContainer}>
      <div ref={containerRef} className={styles.mapCanvas} />
      {/* 大洲切换呼吸脉冲：切换视口时全图一次黄色光圈动画 */}
      {!isGlobalView && currentContinent && (
        <div key={currentContinent.key} className={styles.viewportPulse} />
      )}
      {!geoJsonLoaded && (
        <div className={styles.loadingOverlay}>
          {loadError ? (
            <>
              <span className={styles.loadingText} style={{ color: 'var(--color-danger)' }}>
                ⚠ {loadError}
              </span>
              <button
                onClick={() => window.location.reload()}
                style={{
                  marginTop: 12, padding: '6px 14px',
                  background: 'var(--accent-primary)', color: 'var(--text-inverse)',
                  border: 'none', borderRadius: 4, cursor: 'pointer', fontSize: 12,
                }}
              >
                重试
              </button>
            </>
          ) : (
            <span className={styles.loadingText}>{t('loadingMap')}</span>
          )}
        </div>
      )}
      <MapPopup pos={popupPos} data={popupData} />
      {/* 缩放层级指示器：WORLD / CONTINENT / COUNTRY 三格 + 复位（左上角，避免被右侧新闻面板遮挡） */}
      <MapZoomHud lod={lod} onReset={handleReset} />
      {/* 国家筹码条：非 world 层级显示当前大洲有新闻的国家 */}
      {lod !== 'world' && displayContinentKey && chipItems.length > 0 && (
        <MapChipBar
          continentKey={displayContinentKey}
          items={chipItems}
          riskMapData={riskMapData}
          layerData={layerData}
          onSelect={(name) => {
            selectCountry(name);
            openNewsPanel();
          }}
        />
      )}
      {/* 着色模式图例（所有层级可见：world 层级国家也有热力着色） */}
      <MapLegend mode={riskMapMode} />
    </div>
  );
}
