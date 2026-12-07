/**
 * WorldMap 的 ECharts option 构造层（纯函数）：
 * - buildRegions：按着色模式给每个国家上色，按 LOD 决定标签显隐，并处理 WORLD 层级的大洲整洲高亮；
 * - buildMapOption：全球/大洲共用一个 geo（roam 开启，自由缩放拖拽）的完整 option。
 * 由 WorldMap 用 useMemo 包裹调用，deps 与原实现保持一致，保证 setOption 触发频率不变。
 */
import type { EChartsOption, GeoComponentOption } from 'echarts';
import { continentScatterData } from '@/data/continents';
import type { CountryLayerDTO, CountryRiskDTO, ContinentConfig, FontSizeRegion } from '@/types';
import type { RiskMapMode } from '@/stores/mapStore';
import type { ZoomMode } from '@/stores/settingsStore';
import type { ThemeMode } from '@/stores/themeStore';
import { getDensityColor, getGdpColor, getPopulationColor, getRiskColor } from './worldMapColors';
import type { MapPalette, MapView } from './worldMapTypes';
import { DEFAULT_CENTER, DEFAULT_ZOOM, type LodLevel } from './worldMapUtils';

/** geo.regions 的元素类型（ECharts RegionOption） */
export type MapRegionOption = NonNullable<GeoComponentOption['regions']>[number];

export interface BuildRegionsInput {
  fontSizeRegions: FontSizeRegion[];
  riskMapData: Record<string, CountryRiskDTO>;
  layerData: Record<string, CountryLayerDTO>;
  riskMapMode: RiskMapMode;
  palette: MapPalette;
  theme: ThemeMode;
  lod: LodLevel;
  hoverContinent: string | null;
  countryToContinentMap: Record<string, string>;
}

// 构建 regions 配置：着色随模式，标签随 LOD 逐层展开
// world → 不标国家名；continent → 只有有新闻的国家标名；country → 全部标名
export function buildRegions({
  fontSizeRegions,
  riskMapData,
  layerData,
  riskMapMode,
  palette,
  theme,
  lod,
  hoverContinent,
  countryToContinentMap,
}: BuildRegionsInput): MapRegionOption[] {
  if (!fontSizeRegions) return [];
  return fontSizeRegions.map((region) => {
    const countryRisk = riskMapData[region.name];
    const countryLayer = layerData[region.name];
    let areaColor = palette.mapArea;

    if (riskMapMode === 'heatmap' && countryRisk) {
      areaColor = getRiskColor(countryRisk.riskScore, palette);
    } else if (riskMapMode === 'density' && countryRisk) {
      areaColor = getDensityColor(countryRisk.newsCount, palette);
    } else if (riskMapMode === 'population' && countryLayer) {
      areaColor = getPopulationColor(countryLayer.population, palette, theme);
    } else if (riskMapMode === 'gdp' && countryLayer) {
      areaColor = getGdpColor(countryLayer.gdpBillions, palette, theme);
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
        borderColor: inHoverCont ? '#f2cc00' : palette.mapBorder,
        borderWidth: inHoverCont ? 1.5 : 1,
      },
      label: {
        ...(region.label ?? {}),
        show: labelShow,
        fontSize: region.label?.fontSize ?? 10,
        color: palette.textPrimary,
        textBorderColor: palette.mapLabelBorder,
        textBorderWidth: 2,
      },
    };
  });
}

export interface BuildMapOptionInput {
  isGlobalView: boolean;
  currentContinent: ContinentConfig | null;
  /** 用户缩放/平移后的实际视角；为 null 时回落到预设 zoom/center */
  view: MapView | null;
  lod: LodLevel;
  zoomMode: ZoomMode;
  palette: MapPalette;
  regions: MapRegionOption[];
}

// 统一 option：全球/大洲共用一个 geo（roam 开启，自由缩放拖拽），LOD 控制标签显隐
export function buildMapOption({
  isGlobalView,
  currentContinent,
  view,
  lod,
  zoomMode,
  palette,
  regions,
}: BuildMapOptionInput): EChartsOption {
  const isGlobal = isGlobalView || !currentContinent;
  const zoom = view?.zoom ?? (isGlobal ? DEFAULT_ZOOM : currentContinent!.zoom);
  const center = view?.center ?? (isGlobal ? [DEFAULT_CENTER[0], DEFAULT_CENTER[1]] : currentContinent!.center);

  return {
    backgroundColor: 'transparent',
    // 点击选国不再做视角滑动动画（用户要求删除）：更新动画压到 200ms 保证切换流畅
    animationDurationUpdate: 200,
    animationEasingUpdate: 'cubicOut',
    geo: {
      map: 'world',
      // 缩放方式随偏好设置：滚轮（默认，roam 'scale' 保留滚轮禁 pan）或键盘加减键（关闭内置 roam）；
      // 平移始终用自定义边界拖拽（见 useMapPan）+ 键盘移动
      roam: zoomMode === 'wheel' ? 'scale' : false,
      zoom,
      center,
      silent: false,
      scaleLimit: { min: 1, max: 8 },
      label: {
        show: lod === 'country',
        fontSize: 10,
        color: palette.textPrimary,
        textBorderColor: palette.mapLabelBorder,
        textBorderWidth: 2,
      },
      itemStyle: {
        areaColor: palette.mapArea,
        borderColor: palette.mapBorder,
        borderWidth: 1,
      },
      emphasis: {
        itemStyle: {
          areaColor: 'rgba(242, 204, 0, 0.12)',
          borderColor: '#f2cc00',
          borderWidth: 1.5,
        },
        label: { show: true, fontSize: 12, color: palette.textPrimary },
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
          color: palette.textPrimary,
          fontWeight: 'bold',
          textBorderColor: palette.mapLabelBorder,
          textBorderWidth: 4,
        },
      },
    ],
  };
}
