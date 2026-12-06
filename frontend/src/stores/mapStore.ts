import { create } from 'zustand';
import type { ContinentConfig, CountryRiskDTO, CountryLayerDTO, GeoJson, FontSizeRegion, CountryCenterMap } from '@/types';
import { countryToContinentMap as initialCountryToContinentMap } from '@/data/countryToContinent';
import { calculateCountryLevels } from '@/utils/geoCalculations';

export type RiskMapMode = 'heatmap' | 'density' | 'population' | 'gdp';

/** 国家聚焦请求：WorldMap 订阅此对象（seq 递增保证重复聚焦同一国家也能触发） */
export interface CountryFocusRequest {
  center: [number, number];
  zoom: number;
  seq: number;
}

interface MapState {
  isGlobalView: boolean;
  currentContinent: ContinentConfig | null;
  selectedCountry: string | null;
  /** WORLD 层级点击选中的大洲（右侧新闻面板显示该大洲全部新闻）；选国家时自动清空 */
  selectedContinentKey: string | null;
  geoJsonData: GeoJson | null;
  countryCenters: CountryCenterMap;
  /** 各国聚焦缩放值（geoCalculations 按面积自适应计算） */
  countryFocusZoom: Record<string, number>;
  countryToContinentMap: Record<string, string>;
  fontSizeRegions: FontSizeRegion[];
  riskMapMode: RiskMapMode;
  riskMapData: Record<string, CountryRiskDTO>;
  layerData: Record<string, CountryLayerDTO>;
  /** 待执行的国家视角聚焦（BottomTicker/SearchOverlay 等外部入口触发） */
  countryFocus: CountryFocusRequest | null;

  setGeoJsonData: (data: GeoJson) => void;
  setViewport: (continent: ContinentConfig) => void;
  selectCountry: (country: string | null) => void;
  selectContinent: (key: string | null) => void;
  resetToGlobal: () => void;
  /** 聚焦到国家中心（国家级缩放）；国家无中心坐标时返回 false 供调用方降级 */
  focusCountry: (country: string) => boolean;
  setRiskMapMode: (mode: RiskMapMode) => void;
  setRiskMapData: (data: CountryRiskDTO[]) => void;
  setLayerData: (data: CountryLayerDTO[]) => void;
}

export const useMapStore = create<MapState>((set, get) => ({
  isGlobalView: true,
  currentContinent: null,
  selectedCountry: null,
  selectedContinentKey: null,
  geoJsonData: null,
  countryCenters: {},
  countryFocusZoom: {},
  countryToContinentMap: { ...initialCountryToContinentMap },
  fontSizeRegions: [],
  riskMapMode: 'heatmap',
  riskMapData: {},
  layerData: {},
  countryFocus: null,

  setGeoJsonData: (data) => {
    const { countryCenters, fontSizeRegions, countryToContinentMap, countryFocusZoom } =
      calculateCountryLevels(data, get().countryToContinentMap);
    set({
      geoJsonData: data,
      countryCenters,
      countryFocusZoom,
      fontSizeRegions,
      countryToContinentMap,
    });
  },

  setViewport: (continent) => {
    set({
      isGlobalView: false,
      currentContinent: continent,
    });
  },

  selectCountry: (country) => {
    // 国家与大洲选中互斥：选国家即退出大洲新闻模式
    set({ selectedCountry: country, selectedContinentKey: null });
  },

  selectContinent: (key) => {
    set({ selectedContinentKey: key, selectedCountry: null });
  },

  resetToGlobal: () => {
    set({
      isGlobalView: true,
      currentContinent: null,
      selectedCountry: null,
      selectedContinentKey: null,
    });
  },

  focusCountry: (country) => {
    const center = get().countryCenters[country];
    if (!center) return false;
    const zoom = get().countryFocusZoom[country] ?? 4.5;
    set({
      countryFocus: {
        center: [center[0], center[1]],
        zoom,
        seq: (get().countryFocus?.seq ?? 0) + 1,
      },
    });
    return true;
  },

  setRiskMapMode: (mode) => {
    set({ riskMapMode: mode });
  },

  setRiskMapData: (data) => {
    const map: Record<string, CountryRiskDTO> = {};
    data.forEach((item) => {
      map[item.code] = item;
    });
    set({ riskMapData: map });
  },

  setLayerData: (data) => {
    const map: Record<string, CountryLayerDTO> = {};
    data.forEach((item) => {
      map[item.code] = item;
    });
    set({ layerData: map });
  },
}));
