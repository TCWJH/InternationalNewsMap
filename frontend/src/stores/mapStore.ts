import { create } from 'zustand';
import type { ContinentConfig, CountryRiskDTO, CountryLayerDTO, GeoJson, FontSizeRegion, CountryCenterMap } from '@/types';
import { countryToContinentMap as initialCountryToContinentMap } from '@/data/countryToContinent';
import { calculateCountryLevels } from '@/utils/geoCalculations';

export type RiskMapMode = 'heatmap' | 'density' | 'population' | 'gdp';

interface MapState {
  isGlobalView: boolean;
  currentContinent: ContinentConfig | null;
  selectedCountry: string | null;
  /** WORLD 层级点击选中的大洲（右侧新闻面板显示该大洲全部新闻）；选国家时自动清空 */
  selectedContinentKey: string | null;
  geoJsonData: GeoJson | null;
  countryCenters: CountryCenterMap;
  countryToContinentMap: Record<string, string>;
  fontSizeRegions: FontSizeRegion[];
  riskMapMode: RiskMapMode;
  riskMapData: Record<string, CountryRiskDTO>;
  layerData: Record<string, CountryLayerDTO>;

  setGeoJsonData: (data: GeoJson) => void;
  setViewport: (continent: ContinentConfig) => void;
  selectCountry: (country: string | null) => void;
  selectContinent: (key: string | null) => void;
  resetToGlobal: () => void;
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
  countryToContinentMap: { ...initialCountryToContinentMap },
  fontSizeRegions: [],
  riskMapMode: 'heatmap',
  riskMapData: {},
  layerData: {},

  setGeoJsonData: (data) => {
    const { countryCenters, fontSizeRegions, countryToContinentMap } =
      calculateCountryLevels(data, get().countryToContinentMap);
    set({
      geoJsonData: data,
      countryCenters,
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
