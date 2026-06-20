import { useEffect, useRef, useState, useMemo } from 'react';
import { useECharts, echarts } from '@/hooks/useECharts';
import { useMapStore } from '@/stores/mapStore';
import { useUiStore } from '@/stores/uiStore';
import { useRiskMap, useLayers } from '@/hooks/useCountryData';
import { continentScatterData, continents } from '@/data/continents';
import { normalizeCountryName } from '@/data/countryAliases';
import type { EChartsOption } from 'echarts';
import styles from './WorldMap.module.css';

const MAP_DATA_URLS = [
  'https://geo.datav.aliyun.com/areas_v3/bound/world.json',
  'https://cdn.jsdelivr.net/npm/echarts@4.9.0/map/json/world.json',
  '/InternationalNewsMap/data/world.json',
];

export function WorldMap() {
  const containerRef = useRef<HTMLDivElement>(null);
  const [geoJsonLoaded, setGeoJsonLoaded] = useState(false);
  const [popupPos, setPopupPos] = useState<{ x: number; y: number } | null>(null);
  const [popupData, setPopupData] = useState<{ name: string; count: number } | null>(null);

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

  const openNewsPanel = useUiStore((s) => s.openNewsPanel);

  const { data: riskMap } = useRiskMap();
  const { data: layers } = useLayers();

  // 加载 GeoJSON
  useEffect(() => {
    let tryCount = 0;
    const load = async () => {
      if (tryCount >= MAP_DATA_URLS.length) return;
      try {
        const res = await fetch(MAP_DATA_URLS[tryCount]);
        if (!res.ok) throw new Error('Failed');
        const data = await res.json();
        setGeoJsonData(data);
        echarts.registerMap('world', data);
        setGeoJsonLoaded(true);
      } catch {
        tryCount++;
        setTimeout(load, 300);
      }
    };
    load();
  }, [setGeoJsonData]);

  // 同步风险地图数据到 store
  useEffect(() => {
    if (riskMap) useMapStore.getState().setRiskMapData(riskMap);
  }, [riskMap]);

  useEffect(() => {
    if (layers) useMapStore.getState().setLayerData(layers);
  }, [layers]);

  // 计算热力图颜色
  const getRiskColor = (score: number | null | undefined): string => {
    if (score == null || score === 0) return 'rgba(20, 20, 20, 0.7)';
    if (score < 20) return 'rgba(63, 185, 80, 0.18)';
    if (score < 40) return 'rgba(210, 153, 34, 0.18)';
    if (score < 60) return 'rgba(248, 81, 73, 0.22)';
    return 'rgba(248, 81, 73, 0.38)';
  };

  const getDensityColor = (count: number | null | undefined): string => {
    if (!count || count === 0) return 'rgba(20, 20, 20, 0.7)';
    if (count <= 3) return 'rgba(63, 185, 80, 0.18)';
    if (count <= 8) return 'rgba(210, 153, 34, 0.18)';
    if (count <= 15) return 'rgba(248, 81, 73, 0.22)';
    return 'rgba(248, 81, 73, 0.38)';
  };

  const getPopulationColor = (pop: number | null | undefined): string => {
    if (!pop || pop === 0) return 'rgba(20, 20, 20, 0.7)';
    const logMin = Math.log(1e6);
    const logMax = Math.log(1.5e9);
    const t = Math.max(0, Math.min(1, (Math.log(pop) - logMin) / (logMax - logMin)));
    return `rgba(88, 166, 255, ${0.05 + t * 0.4})`;
  };

  const getGdpColor = (gdp: number | null | undefined): string => {
    if (!gdp || gdp === 0) return 'rgba(20, 20, 20, 0.7)';
    const logMin = Math.log(10);
    const logMax = Math.log(25000);
    const t = Math.max(0, Math.min(1, (Math.log(gdp) - logMin) / (logMax - logMin)));
    return `rgba(255, 165, 87, ${0.05 + t * 0.4})`;
  };

  // 构建 regions 配置
  const regions = useMemo(() => {
    if (!fontSizeRegions) return [];
    return fontSizeRegions.map((region) => {
      const countryRisk = riskMapData[region.name];
      const countryLayer = layerData[region.name];
      let areaColor = 'rgba(20, 20, 20, 0.7)';

      if (riskMapMode === 'heatmap' && countryRisk) {
        areaColor = getRiskColor(countryRisk.riskScore);
      } else if (riskMapMode === 'density' && countryRisk) {
        areaColor = getDensityColor(countryRisk.newsCount);
      } else if (riskMapMode === 'population' && countryLayer) {
        areaColor = getPopulationColor(countryLayer.population);
      } else if (riskMapMode === 'gdp' && countryLayer) {
        areaColor = getGdpColor(countryLayer.gdpBillions);
      }

      return {
        name: region.name,
        itemStyle: { areaColor },
        label: region.label,
      };
    });
  }, [fontSizeRegions, riskMapData, layerData, riskMapMode]);

  // 全局视图 option
  const globalOption: EChartsOption = {
    backgroundColor: 'transparent',
    animationDurationUpdate: 1000,
    animationEasingUpdate: 'cubicOut',
    geo: {
      map: 'world',
      roam: false,
      zoom: 1.1,
      center: [0, 10],
      silent: true,
      scaleLimit: { min: 0.4, max: 6 },
      label: { show: false },
      itemStyle: {
        areaColor: 'rgba(20, 20, 20, 0.7)',
        borderColor: 'rgba(255, 255, 255, 0.15)',
        borderWidth: 1,
      },
      emphasis: { disabled: true },
      regions: [],
    },
    series: [
      {
        type: 'scatter',
        coordinateSystem: 'geo',
        data: continentScatterData,
        symbol: 'circle',
        symbolSize: 140,
        itemStyle: { color: 'transparent', borderColor: 'transparent' },
        label: {
          show: true,
          formatter: '{b}',
          fontSize: 24,
          color: '#e6edf3',
          fontWeight: 'bold',
          textBorderColor: 'rgba(0, 0, 0, 0.8)',
          textBorderWidth: 6,
        },
        emphasis: {
          label: { fontSize: 26, color: '#58a6ff', textBorderWidth: 8 },
        },
      },
    ],
  };

  // 大洲视图 option
  const continentOption: EChartsOption = useMemo(() => {
    if (!currentContinent) return globalOption;
    return {
      backgroundColor: 'transparent',
      animationDurationUpdate: 1000,
      animationEasingUpdate: 'cubicOut',
      geo: {
        map: 'world',
        roam: false,
        zoom: currentContinent.zoom,
        center: currentContinent.center,
        silent: false,
        scaleLimit: { min: 0.4, max: 6 },
        label: {
          show: true,
          fontSize: 10,
          color: '#FFFFFF',
          textBorderColor: 'rgba(0, 0, 0, 0.8)',
          textBorderWidth: 2,
        },
        itemStyle: {
          areaColor: 'rgba(26, 26, 26, 0.8)',
          borderColor: 'rgba(255, 255, 255, 0.2)',
          borderWidth: 1,
        },
        emphasis: {
          itemStyle: {
            areaColor: 'rgba(88, 166, 255, 0.1)',
            borderColor: '#58a6ff',
            borderWidth: 1.5,
          },
          label: { fontSize: 13, color: '#ffffff' },
        },
        regions,
      },
      series: [{ type: 'scatter', coordinateSystem: 'geo', data: [] }],
    };
  }, [currentContinent, regions, globalOption]);

  // 当前 option
  const option = isGlobalView ? globalOption : continentOption;

  const { chartInstance } = useECharts(containerRef, geoJsonLoaded ? option : null, [isGlobalView, currentContinent, regions]);

  // 事件处理
  useEffect(() => {
    if (!chartInstance) return;

    const handleClick = (params: unknown) => {
      const p = params as { seriesType?: string; componentType?: string; name?: string; data?: { key?: string } };
      if (isGlobalView) {
        if (p.seriesType === 'scatter' && p.data?.key) {
          const key = p.data.key;
          if (continents[key]) {
            setViewport(continents[key]);
          }
        }
      } else {
        if (p.componentType === 'geo' && p.name) {
          const normalized = normalizeCountryName(p.name);
          selectCountry(normalized);
          openNewsPanel();
        }
      }
    };

    const handleZrClick = () => {
      if (!isGlobalView) {
        resetToGlobal();
      }
    };

    chartInstance.on('click', handleClick);
    chartInstance.getZr().on('click', handleZrClick);

    return () => {
      if (chartInstance) {
        chartInstance.off('click', handleClick);
        try {
          chartInstance.getZr().off('click', handleZrClick);
        } catch (e) {
          console.warn('Failed to remove ZR event listener:', e);
        }
      }
    };
  }, [chartInstance, isGlobalView, setViewport, selectCountry, openNewsPanel, resetToGlobal]);

  // 鼠标悬浮显示 popup
  useEffect(() => {
    if (!chartInstance || isGlobalView) return;

    const handleMouseMove = (params: unknown) => {
      const p = params as { componentType?: string; name?: string };
      if (p.componentType === 'geo' && p.name) {
        const normalized = normalizeCountryName(p.name);
        const center = countryCenters[normalized];
        if (center) {
          const pixel = chartInstance.convertToPixel('geo', center);
          if (Array.isArray(pixel)) {
            setPopupPos({ x: pixel[0], y: pixel[1] });
            const riskData = riskMap?.find(item => item.code === normalized);
            setPopupData({ name: normalized, count: riskData?.newsCount || 0 });
          }
        }
      }
    };

    const handleMouseOut = () => {
      setPopupPos(null);
      setPopupData(null);
    };

    chartInstance.on('mouseover', handleMouseMove);
    chartInstance.on('mouseout', handleMouseOut);

    return () => {
      if (chartInstance) {
        chartInstance.off('mouseover', handleMouseMove);
        chartInstance.off('mouseout', handleMouseOut);
      }
    };
  }, [chartInstance, isGlobalView, countryCenters, riskMap]);

  return (
    <div className={styles.mapContainer}>
      <div ref={containerRef} className={styles.mapCanvas} />
      {!geoJsonLoaded && (
        <div className={styles.loadingOverlay}>
          <span className={styles.loadingText}>Loading map data...</span>
        </div>
      )}
      <div
        className={`${styles.popup} ${popupPos ? styles.visible : ''}`}
        style={{ left: popupPos?.x ?? 0, top: popupPos?.y ?? 0 }}
      >
        <div className={styles.popupName}>{popupData?.name}</div>
        <div className={styles.popupCount}>{popupData?.count ?? 0} 条新闻</div>
      </div>
    </div>
  );
}