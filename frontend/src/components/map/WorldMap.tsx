/* eslint-disable react-hooks/refs -- 视角保持模式：viewRef/viewKeyRef 在 georoam 事件处理器中写入，
   在 option 构建时读取以还原用户当前 zoom/center（避免 regions/LOD 更新触发 re-setOption 时视角被打回预设）。
   ref 只在事件回调中写入、渲染期只读，时序安全。 */
import { useEffect, useRef, useState, useMemo } from 'react';
import { useECharts, echarts } from '@/hooks/useECharts';
import { useMapStore } from '@/stores/mapStore';
import { useUiStore } from '@/stores/uiStore';
import { useRiskMap, useLayers } from '@/hooks/useCountryData';
import { useAllNews } from '@/hooks/useNewsData';
import { useThemeStore, chartTheme } from '@/stores/themeStore';
import { continentScatterData, continents } from '@/data/continents';
import { normalizeCountryName } from '@/data/countryAliases';
import type { EChartsOption } from 'echarts';
import styles from './WorldMap.module.css';

// 优先使用本地静态资源（最可靠），失败后回退到公网 CDN
const MAP_DATA_URLS = [
  '/InternationalNewsMap/data/world.json',
  'https://geo.datav.aliyun.com/areas_v3/bound/world.json',
  'https://cdn.jsdelivr.net/npm/echarts@4.9.0/map/json/world.json',
];

// 缩放层级（LOD）：世界视角看大洲标签，拉近后逐层展开国家
type LodLevel = 'world' | 'continent' | 'country';
const LOD_WORLD_MAX = 2.0; // zoom < 2.0 → world
const LOD_CONTINENT_MAX = 3.5; // 2.0~3.5 → continent，>= 3.5 → country

/** 由当前地图中心经纬度推断所在大洲（自由拖拽时筹码条跟随） */
function nearestContinentKey(center: [number, number]): string | null {
  const [lon, lat] = center;
  if (lat < -55) return 'antarctica';
  let best: string | null = null;
  let bestDist = Infinity;
  Object.entries(continents).forEach(([key, c]) => {
    if (key === 'antarctica') return;
    const d = (c.center[0] - lon) ** 2 + ((c.center[1] - lat) * 0.8) ** 2;
    if (d < bestDist) {
      bestDist = d;
      best = key;
    }
  });
  return best;
}

export function WorldMap() {
  const containerRef = useRef<HTMLDivElement>(null);
  const [geoJsonLoaded, setGeoJsonLoaded] = useState(false);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [popupPos, setPopupPos] = useState<{ x: number; y: number } | null>(null);
  const [popupData, setPopupData] = useState<{ name: string; nameCn: string; count: number; modeLine: string } | null>(null);

  // 缩放层级与拖拽所在大洲（自由缩放/平移时驱动 LOD 与国家筹码条）
  const [lod, setLod] = useState<LodLevel>('world');
  const [roamContinent, setRoamContinent] = useState<string | null>(null);
  // 用户缩放/平移后的实际视角（避免 regions 刷新等 re-setOption 时把 zoom 打回原位）
  const viewRef = useRef<{ zoom: number; center: [number, number] } | null>(null);
  const viewKeyRef = useRef('');

  const isGlobalView = useMapStore((s) => s.isGlobalView);
  const currentContinent = useMapStore((s) => s.currentContinent);
  const setGeoJsonData = useMapStore((s) => s.setGeoJsonData);
  const setViewport = useMapStore((s) => s.setViewport);
  const selectCountry = useMapStore((s) => s.selectCountry);
  const resetToGlobal = useMapStore((s) => s.resetToGlobal);
  const riskMapMode = useMapStore((s) => s.riskMapMode);
  const riskMapData = useMapStore((s) => s.riskMapData);
  const layerData = useMapStore((s) => s.layerData);
  const fontSizeRegions = useMapStore((s) => s.fontSizeRegions);
  const countryCenters = useMapStore((s) => s.countryCenters);
  const countryToContinentMap = useMapStore((s) => s.countryToContinentMap);

  const openNewsPanel = useUiStore((s) => s.openNewsPanel);

  const { data: riskMap } = useRiskMap();
  const { data: layers } = useLayers();
  const { data: newsMap } = useAllNews();

  // 视图模式切换（全球 ↔ 大洲）时清空用户视角，让 option 回到预设 zoom/center
  const viewKey = isGlobalView ? 'global' : (currentContinent?.key ?? 'global');
  if (viewKeyRef.current !== viewKey) {
    viewKeyRef.current = viewKey;
    viewRef.current = null;
  }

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
          const data = await res.json();
          if (cancelled) return;
          setGeoJsonData(data);
          echarts.registerMap('world', data as Parameters<typeof echarts.registerMap>[1]);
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

  // 同步风险地图数据到 store
  useEffect(() => {
    if (riskMap) useMapStore.getState().setRiskMapData(riskMap);
  }, [riskMap]);

  useEffect(() => {
    if (layers) useMapStore.getState().setLayerData(layers);
  }, [layers]);

  // 主题色板：亮暗切换时重建地图底色/描边/文字（订阅 theme 保证 hooks 一致性）
  const theme = useThemeStore((s) => s.theme);
  const ct = chartTheme(theme);

  // 计算热力图颜色
  const getRiskColor = (score: number | null | undefined): string => {
    if (score == null || score === 0) return ct.mapArea;
    if (score < 20) return 'rgba(63, 185, 80, 0.18)';
    if (score < 40) return 'rgba(210, 153, 34, 0.18)';
    if (score < 60) return 'rgba(248, 81, 73, 0.22)';
    return 'rgba(248, 81, 73, 0.38)';
  };

  const getDensityColor = (count: number | null | undefined): string => {
    if (!count || count === 0) return ct.mapArea;
    if (count <= 3) return 'rgba(63, 185, 80, 0.18)';
    if (count <= 8) return 'rgba(210, 153, 34, 0.18)';
    if (count <= 15) return 'rgba(248, 81, 73, 0.22)';
    return 'rgba(248, 81, 73, 0.38)';
  };

  const getPopulationColor = (pop: number | null | undefined): string => {
    if (!pop || pop === 0) return ct.mapArea;
    const logMin = Math.log(1e6);
    const logMax = Math.log(1.5e9);
    const t = Math.max(0, Math.min(1, (Math.log(pop) - logMin) / (logMax - logMin)));
    // 亮色主题用暗金保证与纸面底色的对比，暗色主题保持亮金
    const gold = theme === 'light' ? '166, 133, 0' : '242, 204, 0';
    return `rgba(${gold}, ${0.05 + t * 0.4})`;
  };

  const getGdpColor = (gdp: number | null | undefined): string => {
    if (!gdp || gdp === 0) return ct.mapArea;
    const logMin = Math.log(10);
    const logMax = Math.log(25000);
    const t = Math.max(0, Math.min(1, (Math.log(gdp) - logMin) / (logMax - logMin)));
    const orange = theme === 'light' ? '188, 76, 0' : '255, 165, 87';
    return `rgba(${orange}, ${0.05 + t * 0.4})`;
  };

  // 构建 regions 配置：着色随模式，标签随 LOD 逐层展开
  // world → 不标国家名；continent → 只有有新闻的国家标名；country → 全部标名
  const regions = useMemo(() => {
    if (!fontSizeRegions) return [];
    return fontSizeRegions.map((region) => {
      const countryRisk = riskMapData[region.name];
      const countryLayer = layerData[region.name];
      let areaColor = ct.mapArea;

      if (riskMapMode === 'heatmap' && countryRisk) {
        areaColor = getRiskColor(countryRisk.riskScore);
      } else if (riskMapMode === 'density' && countryRisk) {
        areaColor = getDensityColor(countryRisk.newsCount);
      } else if (riskMapMode === 'population' && countryLayer) {
        areaColor = getPopulationColor(countryLayer.population);
      } else if (riskMapMode === 'gdp' && countryLayer) {
        areaColor = getGdpColor(countryLayer.gdpBillions);
      }

      const labelShow =
        lod === 'world'
          ? false
          : lod === 'continent'
            ? (countryRisk?.newsCount ?? 0) > 0
            : true;

      return {
        name: region.name,
        itemStyle: { areaColor },
        label: {
          ...(region.label ?? {}),
          show: labelShow,
          fontSize: region.label?.fontSize ?? 10,
          color: ct.textPrimary,
          textBorderColor: 'rgba(0, 0, 0, 0.8)',
          textBorderWidth: 2,
        },
      };
    });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [fontSizeRegions, riskMapData, layerData, riskMapMode, ct, lod]);

  // 统一 option：全球/大洲共用一个 geo（roam 开启，自由缩放拖拽），LOD 控制标签显隐
  const option: EChartsOption = useMemo(() => {
    const isGlobal = isGlobalView || !currentContinent;
    const view = viewRef.current;
    const zoom = view?.zoom ?? (isGlobal ? 1.1 : currentContinent!.zoom);
    const center = view?.center ?? (isGlobal ? [0, 10] : currentContinent!.center);

    return {
      backgroundColor: 'transparent',
      animationDurationUpdate: 600,
      animationEasingUpdate: 'cubicOut',
      geo: {
        map: 'world',
        roam: true,
        zoom,
        center,
        silent: false,
        scaleLimit: { min: 1, max: 8 },
        label: {
          show: lod === 'country',
          fontSize: 10,
          color: ct.textPrimary,
          textBorderColor: 'rgba(0, 0, 0, 0.8)',
          textBorderWidth: 2,
        },
        itemStyle: {
          areaColor: ct.mapArea,
          borderColor: ct.mapBorder,
          borderWidth: 1,
        },
        emphasis: {
          itemStyle: {
            areaColor: 'rgba(242, 204, 0, 0.12)',
            borderColor: '#f2cc00',
            borderWidth: 1.5,
          },
          label: { show: true, fontSize: 12, color: ct.textPrimary },
        },
        regions,
      },
      series: [
        {
          type: 'scatter',
          coordinateSystem: 'geo',
          data: continentScatterData,
          symbol: 'circle',
          symbolSize: 140,
          // 非 world 层级时散点静默：不拦截国家 hover/点击，大洲标签淡出
          silent: lod !== 'world',
          itemStyle: { color: 'transparent', borderColor: 'transparent' },
          label: {
            show: lod === 'world',
            formatter: '{b}',
            fontSize: 24,
            color: ct.textPrimary,
            fontWeight: 'bold',
            textBorderColor: 'rgba(0, 0, 0, 0.8)',
            textBorderWidth: 6,
          },
          emphasis: {
            label: { fontSize: 26, color: '#f2cc00', textBorderWidth: 8 },
          },
        },
      ],
    };
  }, [isGlobalView, currentContinent, regions, lod, ct]);

  const { chartInstance } = useECharts(containerRef, geoJsonLoaded ? option : null, [isGlobalView, currentContinent, regions, lod]);

  // 监听缩放/平移：记录实际视角 + 推导 LOD 与筹码条大洲
  useEffect(() => {
    if (!chartInstance) return;

    const handleRoam = () => {
      try {
        const opt = chartInstance.getOption() as { geo?: { zoom?: number; center?: [number, number] }[] };
        const geo0 = opt.geo?.[0];
        if (!geo0) return;
        const zoom = geo0.zoom ?? 1.1;
        const center = (geo0.center as [number, number] | undefined) ?? [0, 10];
        viewRef.current = { zoom, center };
        const nextLod: LodLevel = zoom < LOD_WORLD_MAX ? 'world' : zoom < LOD_CONTINENT_MAX ? 'continent' : 'country';
        setLod((prev) => (prev === nextLod ? prev : nextLod));
        const contKey = nearestContinentKey(center);
        setRoamContinent((prev) => (prev === contKey ? prev : contKey));
      } catch (e) {
        console.warn('[WorldMap] handleRoam error:', e);
      }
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
    };
  }, [chartInstance]);

  // 事件处理
  useEffect(() => {
    if (!chartInstance) return;

    const handleClick = (params: unknown) => {
      try {
        const p = params as { seriesType?: string; componentType?: string; name?: string; data?: { key?: string } };
        // 大洲标签快捷缩放（仅 world 层级可点，LOD 变化时 scatter 已 silent）
        if (p.seriesType === 'scatter' && p.data?.key) {
          const key = p.data.key;
          if (continents[key]) {
            setViewport(continents[key]);
          }
          return;
        }
        // 单击国家 = 一步直达新闻面板（任何缩放层级可用）
        if (p.componentType === 'geo' && p.name) {
          const normalized = normalizeCountryName(p.name);
          selectCountry(normalized);
          openNewsPanel();
        }
      } catch (e) {
        console.warn('[WorldMap] handleClick error:', e);
      }
    };

    // 拖拽位移超阈值时不算"点击空白"（roam 开启后拖拽平移很频繁，防止误触返回全球）
    let downPos: [number, number] | null = null;
    const handleZrDown = (e: { offsetX?: number; offsetY?: number }) => {
      downPos = [e.offsetX ?? 0, e.offsetY ?? 0];
    };

    const handleZrClick = (params: { target?: unknown; event?: { offsetX?: number; offsetY?: number } }) => {
      try {
        // params.target 存在 = 命中了地图板块/散点等具体元素，不应触发背景逻辑
        if (params.target) return;
        const ev = params.event;
        if (downPos && ev?.offsetX != null) {
          const dx = ev.offsetX - downPos[0];
          const dy = (ev.offsetY ?? 0) - downPos[1];
          if (Math.sqrt(dx * dx + dy * dy) > 6) return;
        }
        if (!isGlobalView) {
          resetToGlobal();
        }
      } catch (e) {
        console.warn('[WorldMap] handleZrClick error:', e);
      }
    };

    try {
      chartInstance.on('click', handleClick);
      const zr = chartInstance.getZr?.();
      if (zr && typeof (zr as { on?: unknown }).on === 'function') {
        zr.on('click', handleZrClick);
        zr.on('mousedown', handleZrDown);
      }
    } catch (e) {
      console.warn('[WorldMap] Failed to register click:', e);
    }

    return () => {
      try {
        if (chartInstance) {
          chartInstance.off('click', handleClick);
          const zr = chartInstance.getZr?.();
          if (zr) {
            zr.off('click', handleZrClick);
            zr.off('mousedown', handleZrDown);
          }
        }
      } catch (e) {
        console.warn('[WorldMap] Cleanup error:', e);
      }
    };
  }, [chartInstance, isGlobalView, setViewport, selectCountry, openNewsPanel, resetToGlobal]);

  // 鼠标悬浮显示 popup（所有层级可用：world 层级即可预览国家情报）
  useEffect(() => {
    if (!chartInstance) return;

    // 当前着色模式下该国的数值说明
    const buildModeLine = (riskData: { riskScore: number; newsCount: number } | undefined, layer: { population?: number; gdpBillions?: number } | undefined): string => {
      switch (riskMapMode) {
        case 'heatmap':
          return riskData && riskData.riskScore > 0 ? `RISK SCORE: ${Math.round(riskData.riskScore)}` : 'RISK SCORE: --';
        case 'density':
          return `NEWS DENSITY: ${riskData?.newsCount ?? 0}`;
        case 'population': {
          const pop = layer?.population;
          if (!pop) return 'POPULATION: --';
          return pop >= 1e8 ? `POPULATION: ${(pop / 1e8).toFixed(1)}亿` : `POPULATION: ${(pop / 1e4).toFixed(0)}万`;
        }
        case 'gdp': {
          const gdp = layer?.gdpBillions;
          if (!gdp) return 'GDP: --';
          return gdp >= 1000 ? `GDP: $${(gdp / 1000).toFixed(1)}T` : `GDP: $${Math.round(gdp)}B`;
        }
        default:
          return '';
      }
    };

    const handleMouseMove = (params: unknown) => {
      try {
        const p = params as { componentType?: string; name?: string };
        if (p.componentType === 'geo' && p.name) {
          const normalized = normalizeCountryName(p.name);
          const center = countryCenters[normalized];
          if (center) {
            const pixel = chartInstance.convertToPixel('geo', center);
            if (Array.isArray(pixel)) {
              setPopupPos({ x: pixel[0], y: pixel[1] });
              const riskData = riskMapData[normalized];
              const layer = layerData[normalized];
              setPopupData({
                name: normalized,
                nameCn: riskData?.nameCn || layer?.nameCn || '',
                count: riskData?.newsCount ?? 0,
                modeLine: buildModeLine(riskData, layer),
              });
            }
          }
        }
      } catch (e) {
        console.warn('[WorldMap] handleMouseMove error:', e);
      }
    };

    const handleMouseOut = () => {
      setPopupPos(null);
      setPopupData(null);
    };

    try {
      chartInstance.on('mouseover', handleMouseMove);
      chartInstance.on('mouseout', handleMouseOut);
    } catch (e) {
      console.warn('[WorldMap] Failed to register hover:', e);
    }

    return () => {
      try {
        if (chartInstance) {
          chartInstance.off('mouseover', handleMouseMove);
          chartInstance.off('mouseout', handleMouseOut);
        }
      } catch (e) {
        console.warn('[WorldMap] Hover cleanup error:', e);
      }
    };
  }, [chartInstance, countryCenters, riskMapData, layerData, riskMapMode]);

  // 国家筹码条：当前大洲内有新闻的国家按条数降序（解决欧洲小国难点中）
  const displayContinentKey = currentContinent?.key ?? roamContinent;
  const chipItems = useMemo(() => {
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
    chartInstance?.setOption({ geo: { zoom: 1.1, center: [0, 10] } });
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
            <span className={styles.loadingText}>Loading map data...</span>
          )}
        </div>
      )}
      <div
        className={`${styles.popup} ${popupPos ? styles.visible : ''}`}
        style={{ left: popupPos?.x ?? 0, top: popupPos?.y ?? 0 }}
      >
        <div className={styles.popupName}>{popupData?.name}</div>
        {popupData?.nameCn && <div className={styles.popupCn}>{popupData.nameCn}</div>}
        <div className={styles.popupCount}>{popupData?.count ?? 0} 条新闻</div>
        {popupData?.modeLine && (
          <div className={styles.popupMode}>{popupData.modeLine}</div>
        )}
        <div className={styles.popupHint}>点击查看该国新闻 →</div>
      </div>
      {/* 缩放层级指示器：WORLD / CONTINENT / COUNTRY 三格 + 复位 */}
      <div className={styles.zoomHud}>
        {(['world', 'continent', 'country'] as const).map((l) => (
          <span key={l} className={`${styles.zoomCell} ${lod === l ? styles.zoomCellActive : ''}`}>
            {l === 'world' ? 'WORLD' : l === 'continent' ? 'CONTINENT' : 'COUNTRY'}
          </span>
        ))}
        <button className={styles.zoomReset} onClick={handleReset} title="复位到全球视角">
          RESET
        </button>
      </div>
      {/* 国家筹码条：非 world 层级显示当前大洲有新闻的国家 */}
      {lod !== 'world' && displayContinentKey && chipItems.length > 0 && (
        <div className={styles.chipBar}>
          <span className={styles.chipBarLabel}>{continents[displayContinentKey]?.name ?? ''}</span>
          <div className={styles.chipTrack}>
            {chipItems.map(([name, count]) => {
              const cn = riskMapData[name]?.nameCn || layerData[name]?.nameCn || name;
              return (
                <button
                  key={name}
                  className={styles.chip}
                  onClick={() => {
                    selectCountry(name);
                    openNewsPanel();
                  }}
                  title={`${cn} · ${count} 条新闻`}
                >
                  {cn}
                  <span className={styles.chipCount}>{count}</span>
                </button>
              );
            })}
          </div>
        </div>
      )}
      {/* 着色模式图例（所有层级可见：world 层级国家也有热力着色） */}
      <MapLegend mode={riskMapMode} />
    </div>
  );
}

/** 着色模式图例：随 heatmap/density/population/gdp 模式切换显示对应色带 */
function MapLegend({ mode }: { mode: string }) {
  if (mode === 'population' || mode === 'gdp') {
    const isPop = mode === 'population';
    return (
      <div className={styles.legend}>
        <div className={styles.legendTitle}>{isPop ? 'POPULATION / 人口规模' : 'GDP / 经济规模'}</div>
        <div
          className={styles.legendBar}
          style={{
            background: isPop
              ? 'linear-gradient(90deg, rgba(242, 204, 0, 0.06), rgba(242, 204, 0, 0.45))'
              : 'linear-gradient(90deg, rgba(255, 165, 87, 0.06), rgba(255, 165, 87, 0.45))',
          }}
        />
        <div className={styles.legendLabels}>
          <span>{isPop ? '100万' : '$10B'}</span>
          <span>{isPop ? '15亿' : '$25T'}</span>
        </div>
      </div>
    );
  }
  const items =
    mode === 'heatmap'
      ? [
          { c: 'rgba(63, 185, 80, 0.55)', l: '低' },
          { c: 'rgba(210, 153, 34, 0.55)', l: '中' },
          { c: 'rgba(248, 81, 73, 0.4)', l: '高' },
          { c: 'rgba(248, 81, 73, 0.75)', l: '极高' },
        ]
      : [
          { c: 'rgba(63, 185, 80, 0.55)', l: '≤3' },
          { c: 'rgba(210, 153, 34, 0.55)', l: '4-8' },
          { c: 'rgba(248, 81, 73, 0.4)', l: '9-15' },
          { c: 'rgba(248, 81, 73, 0.75)', l: '>15' },
        ];
  return (
    <div className={styles.legend}>
      <div className={styles.legendTitle}>
        {mode === 'heatmap' ? 'RISK / 风险等级' : 'DENSITY / 新闻密度'}
      </div>
      <div className={styles.legendSwatches}>
        {items.map((it) => (
          <span key={it.l} className={styles.legendItem}>
            <i className={styles.legendSwatch} style={{ background: it.c }} />
            {it.l}
          </span>
        ))}
      </div>
    </div>
  );
}
