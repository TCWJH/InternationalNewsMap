/* eslint-disable react-hooks/refs, react-hooks/immutability -- 视角保持模式：viewRef/viewKeyRef/lodRef 在事件处理器中写入，
   在 option 构建时读取以还原用户当前 zoom/center（避免 regions/LOD 更新触发 re-setOption 时视角被打回预设）。
   ref 只在事件回调/渲染同步中写入、渲染期只读，时序安全。 */
import { useEffect, useRef, useState, useMemo, type CSSProperties } from 'react';
import { useECharts, echarts } from '@/hooks/useECharts';
import { useMapStore } from '@/stores/mapStore';
import { useUiStore } from '@/stores/uiStore';
import { useRiskMap, useLayers } from '@/hooks/useCountryData';
import { useAllNews } from '@/hooks/useNewsData';
import { useThemeStore, chartTheme } from '@/stores/themeStore';
import { useSettingsStore } from '@/stores/settingsStore';
import { continentScatterData, continents, continentColors } from '@/data/continents';
import { normalizeCountryName } from '@/data/countryAliases';
import { useT, type I18nKey } from '@/i18n';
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

/** 拖拽边界：视角中心点允许的经纬度范围（显示区域只能在该边界内移动） */
const BOUND_LON: [number, number] = [-180, 180];
const BOUND_LAT: [number, number] = [-85, 85];

const clamp = (v: number, lo: number, hi: number) => Math.min(hi, Math.max(lo, v));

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
  const [popupPos, setPopupPos] = useState<{ x: number; y: number; flipX: boolean; flipY: boolean } | null>(null);
  const [popupData, setPopupData] = useState<{ name: string; nameCn: string; count: number; modeLine: string; color?: string; isContinent?: boolean } | null>(null);
  // 当前悬浮目标（避免 mousemove 每帧重算 popup 数据）：值为国家名或大洲 key
  const popupCountryRef = useRef<string | null>(null);
  // WORLD 层级悬浮的大洲：地图 regions 对整洲国家高亮描边（形成"大洲边界"视觉）
  const hoverContRef = useRef<string | null>(null);
  const [hoverContinent, setHoverContinent] = useState<string | null>(null);

  // 缩放层级与拖拽所在大洲（自由缩放/平移时驱动 LOD 与国家筹码条）
  const [lod, setLod] = useState<LodLevel>('world');
  const [roamContinent, setRoamContinent] = useState<string | null>(null);
  // 用户缩放/平移后的实际视角（避免 regions 刷新等 re-setOption 时把 zoom 打回原位）
  const viewRef = useRef<{ zoom: number; center: [number, number] } | null>(null);
  // 自定义边界拖拽的状态：拖拽起点像素 / 起点中心 / 每像素经纬度增量
  const panRef = useRef<{ startX: number; startY: number; center: [number, number]; lonPerPx: number; latPerPx: number } | null>(null);
  // 拖拽流畅性：最新待应用中心点 + rAF 句柄 + 拖拽中标记（抑制悬浮情报框的重渲染）
  const pendingCenterRef = useRef<[number, number] | null>(null);
  const panRafRef = useRef<number | null>(null);
  const draggingRef = useRef(false);
  // 滚轮 georoam 合帧句柄
  const roamRafRef = useRef<number | null>(null);
  const viewKeyRef = useRef('');

  const isGlobalView = useMapStore((s) => s.isGlobalView);
  const currentContinent = useMapStore((s) => s.currentContinent);
  // 地图快捷键偏好（设置面板可切换）：WASD/方向键平移，滚轮/加减键缩放
  const panKeys = useSettingsStore((s) => s.panKeys);
  const zoomMode = useSettingsStore((s) => s.zoomMode);
  const setGeoJsonData = useMapStore((s) => s.setGeoJsonData);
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

  // 主题色板：亮暗切换时重建地图底色/描边/文字（订阅 theme 保证 hooks 一致性）。
  // 关键：必须 useMemo —— chartTheme 每次调用返回新对象，若直接用作 option useMemo 的依赖，
  // 任何无关 setState（如情报框位置更新）都会使 option 重建 → 全量 setOption 重渲染整张地图
  const theme = useThemeStore((s) => s.theme);
  const ct = useMemo(() => chartTheme(theme), [theme]);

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

      // WORLD 层级悬浮大洲时：该洲所有国家统一高亮描边，视觉上呈现"大洲边界"
      const inHoverCont = hoverContinent != null && countryToContinentMap[region.name] === hoverContinent;

      return {
        name: region.name,
        itemStyle: {
          areaColor: inHoverCont ? 'rgba(242, 204, 0, 0.14)' : areaColor,
          borderColor: inHoverCont ? '#f2cc00' : ct.mapBorder,
          borderWidth: inHoverCont ? 1.5 : 1,
        },
        label: {
          ...(region.label ?? {}),
          show: labelShow,
          fontSize: region.label?.fontSize ?? 10,
          color: ct.textPrimary,
          textBorderColor: ct.mapLabelBorder,
          textBorderWidth: 2,
        },
      };
    });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [fontSizeRegions, riskMapData, layerData, riskMapMode, ct, lod, hoverContinent, countryToContinentMap]);

  // 统一 option：全球/大洲共用一个 geo（roam 开启，自由缩放拖拽），LOD 控制标签显隐
  const option: EChartsOption = useMemo(() => {
    const isGlobal = isGlobalView || !currentContinent;
    const view = viewRef.current;
    const zoom = view?.zoom ?? (isGlobal ? 1.1 : currentContinent!.zoom);
    const center = view?.center ?? (isGlobal ? [0, 10] : currentContinent!.center);

    return {
      backgroundColor: 'transparent',
      // 点击选国不再做视角滑动动画（用户要求删除）：更新动画压到 200ms 保证切换流畅
      animationDurationUpdate: 200,
      animationEasingUpdate: 'cubicOut',
      geo: {
        map: 'world',
        // 缩放方式随偏好设置：滚轮（默认，roam 'scale' 保留滚轮禁 pan）或键盘加减键（关闭内置 roam）；
        // 平移始终用自定义边界拖拽（见下方 pan effect）+ 键盘移动
        roam: zoomMode === 'wheel' ? 'scale' : false,
        zoom,
        center,
        silent: false,
        scaleLimit: { min: 1, max: 8 },
        label: {
          show: lod === 'country',
          fontSize: 10,
          color: ct.textPrimary,
          textBorderColor: ct.mapLabelBorder,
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
          // 大洲名字仅作视觉标识：始终静默，不拦截国家 hover/点击、不响应点击跳转；
          // 关闭更新动画——平移/缩放时每次 setOption 都会触发系列重新定位，
          // 200ms 动画叠加连续 setOption 会造成拖拽拖影与卡顿
          silent: true,
          animation: false,
          itemStyle: { color: 'transparent', borderColor: 'transparent' },
          label: {
            show: lod === 'world',
            // 英文大写，与国家标签（CHINA/RUSSIA）格式一致
            formatter: (params: unknown) => {
              const d = params as { data?: { nameEn?: string } };
              return d.data?.nameEn ?? '';
            },
            fontSize: 13,
            color: ct.textPrimary,
            fontWeight: 'bold',
            textBorderColor: ct.mapLabelBorder,
            textBorderWidth: 4,
          },
        },
      ],
    };
  }, [isGlobalView, currentContinent, regions, lod, ct, zoomMode]);

  const { chartInstance } = useECharts(containerRef, geoJsonLoaded ? option : null, [isGlobalView, currentContinent, regions, lod]);

  // 监听缩放/平移：记录实际视角 + 推导 LOD 与筹码条大洲
  useEffect(() => {
    if (!chartInstance) return;

    const handleRoam = () => {
      // 滚轮缩放高频触发 georoam，getOption() 全量读取成本高：rAF 合帧，每帧最多处理一次
      if (roamRafRef.current != null) return;
      roamRafRef.current = requestAnimationFrame(() => {
        roamRafRef.current = null;
        try {
          const opt = chartInstance.getOption() as { geo?: { zoom?: number; center?: [number, number] }[] };
          const geo0 = opt.geo?.[0];
          if (!geo0) return;
          const zoom = geo0.zoom ?? 1.1;
          const center = (geo0.center as [number, number] | undefined) ?? [0, 10];
          viewRef.current = { zoom, center };
          const nextLod: LodLevel = zoom < LOD_WORLD_MAX ? 'world' : zoom < LOD_CONTINENT_MAX ? 'continent' : 'country';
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
  }, [chartInstance]);

  // 外部入口（底部新闻条 / 搜索）请求聚焦到国家：以国家级缩放直达该国中心。
  // 直接 setOption 覆盖当前视角，并同步 viewRef（regions 刷新等重建 option 时保持该视角）；
  // seq 递增保证重复聚焦同一国家也能再次触发。LOD/筹码条由 georoam 监听器在渲染后统一回读，
  // 避免在 effect 内同步 setState 造成级联渲染。
  const countryFocusRef = useRef(countryFocus);
  countryFocusRef.current = countryFocus;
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
  }, [chartInstance, countryFocus]);

  // 自定义边界拖拽平移：容器内任意位置（含海域/空白）按下即可拖动，
  // window 级 mousemove 使指针移出画布后拖拽不中断；中心点钳制在经纬度边界内。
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
      const startCenter = viewRef.current?.center ?? [0, 10];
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
      viewRef.current = { zoom: viewRef.current?.zoom ?? 1.1, center: target };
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
  }, [chartInstance]);

  // 键盘平移（默认 WASD，可切方向键）与键盘缩放（加减键，缩放方式偏好默认滚轮）：
  // 持续按住平滑移动（30ms 步进），视角中心钳制在经纬度边界内；输入框聚焦时不响应。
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
      const zoom = viewRef.current?.zoom ?? 1.1;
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
        const [baseLon, baseLat] = viewRef.current?.center ?? [0, 10];
        let lon = baseLon;
        let lat = baseLat;
        if (pressed.has('n')) lat += rates.latPerPx * PAN_PX;
        if (pressed.has('s')) lat -= rates.latPerPx * PAN_PX;
        if (pressed.has('e')) lon += rates.lonPerPx * PAN_PX;
        if (pressed.has('w')) lon -= rates.lonPerPx * PAN_PX;
        lon = clamp(lon, BOUND_LON[0], BOUND_LON[1]);
        lat = clamp(lat, BOUND_LAT[0], BOUND_LAT[1]);
        viewRef.current = { zoom: viewRef.current?.zoom ?? 1.1, center: [lon, lat] };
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
        const opt = chartInstance.getOption() as { geo?: { zoom?: number }[] };
        const cur = opt.geo?.[0]?.zoom ?? viewRef.current?.zoom ?? 1.1;
        const next = clamp(cur + dir * 0.3, 1, 8);
        viewRef.current = { zoom: next, center: viewRef.current?.center ?? [0, 10] };
        chartInstance.setOption({ geo: { zoom: next } });
        const nextLod: LodLevel = next < LOD_WORLD_MAX ? 'world' : next < LOD_CONTINENT_MAX ? 'continent' : 'country';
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
  }, [chartInstance, panKeys, zoomMode]);

  // 事件处理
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

  // 鼠标悬浮显示 popup：仅在放大到国家名显现的层级（CONTINENT/COUNTRY）启用，
  // WORLD 层级只见大洲名，不弹国家情报框（渲染受 lod 条件兜底，见下方 popup 渲染）。
  const lodRef = useRef(lod);
  lodRef.current = lod;

  useEffect(() => {
    if (!chartInstance) return;

    // 当前着色模式下该国的数值说明（随界面语言切换）
    const buildModeLine = (riskData: { riskScore: number; newsCount: number } | undefined, layer: { population?: number; gdpBillions?: number } | undefined): string => {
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
    const nameEnByKey = new Map(continentScatterData.map((c) => [c.key, c.nameEn]));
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
  }, [chartInstance, riskMapData, layerData, riskMapMode, newsMap, countryToContinentMap, t]);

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
            <span className={styles.loadingText}>{t('loadingMap')}</span>
          )}
        </div>
      )}
      <div
        className={`${styles.popup} ${popupPos ? styles.visible : ''} ${popupPos?.flipX ? styles.popupFlipX : ''} ${popupPos?.flipY ? styles.popupFlipY : ''}`}
        style={{ left: popupPos?.x ?? 0, top: popupPos?.y ?? 0, '--popup-accent': popupData?.color } as CSSProperties}
      >
        <div className={styles.popupName}>{popupData?.name}</div>
        {popupData?.nameCn && <div className={styles.popupCn}>{popupData.nameCn}</div>}
        <div className={styles.popupCount}>{t('mapNewsCount', { n: popupData?.count ?? 0 })}</div>
        {popupData?.modeLine && (
          <div className={styles.popupMode}>{popupData.modeLine}</div>
        )}
        <div className={styles.popupHint}>
          {popupData?.isContinent ? t('mapContinentHint') : t('mapClickHint')}
        </div>
      </div>
      {/* 缩放层级指示器：WORLD / CONTINENT / COUNTRY 三格 + 复位（左上角，避免被右侧新闻面板遮挡） */}
      <div className={styles.zoomHud}>
        {(['world', 'continent', 'country'] as const).map((l) => (
          <span key={l} className={`${styles.zoomCell} ${lod === l ? styles.zoomCellActive : ''}`}>
            {l === 'world' ? t('hudWorld') : l === 'continent' ? t('hudContinent') : t('hudCountry')}
          </span>
        ))}
        <button className={styles.zoomReset} onClick={handleReset} title={t('resetView')}>
          {t('hudReset')}
        </button>
      </div>
      {/* 国家筹码条：非 world 层级显示当前大洲有新闻的国家 */}
      {lod !== 'world' && displayContinentKey && chipItems.length > 0 && (
        <div className={styles.chipBar}>
          <span className={styles.chipBarLabel}>
            {t(('region' + displayContinentKey[0].toUpperCase() + displayContinentKey.slice(1)) as I18nKey)}
          </span>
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
                  title={t('chipsNewsCount', { cn, n: count })}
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
  const t = useT();
  if (mode === 'population' || mode === 'gdp') {
    const isPop = mode === 'population';
    return (
      <div className={styles.legend}>
        <div className={styles.legendTitle}>{isPop ? t('legendPopulation') : t('legendGdp')}</div>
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
        {mode === 'heatmap' ? t('legendRisk') : t('legendDensity')}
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
