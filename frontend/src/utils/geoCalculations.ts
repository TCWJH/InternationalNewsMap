import type { GeoJson, GeoJsonFeature, FontSizeRegion, CountryCenterMap } from '@/types';
import { continents } from '@/data/continents';
import { normalizeCountryName } from '@/data/countryAliases';

/**
 * 计算多边形面积（鞋带公式）
 */
export function calculatePolygonArea(coords: number[][]): number {
  if (!coords || coords.length < 3) return 0;
  let area = 0;
  const len = coords.length;
  for (let i = 0; i < len; i++) {
    const j = (i + 1) % len;
    area += coords[i][0] * coords[j][1];
    area -= coords[j][0] * coords[i][1];
  }
  return Math.abs(area / 2);
}

/**
 * 计算多边形重心（一阶矩积分）
 */
export function calculatePolygonCentroid(coords: number[][]): [number, number] | null {
  if (!coords || coords.length < 3) return null;
  let cx = 0;
  let cy = 0;
  let area = 0;
  const len = coords.length;

  for (let i = 0; i < len; i++) {
    const j = (i + 1) % len;
    const factor = coords[i][0] * coords[j][1] - coords[j][0] * coords[i][1];
    cx += (coords[i][0] + coords[j][0]) * factor;
    cy += (coords[i][1] + coords[j][1]) * factor;
    area += factor;
  }

  if (area === 0) return [coords[0][0], coords[0][1]];

  area *= 3;
  return [cx / area, cy / area];
}

/**
 * 计算 GeoJSON 中所有国家的几何能级与标签自适应字号
 * 同时补充 countryToContinentMap 中缺失的映射
 */
export function calculateCountryLevels(
  geoJson: GeoJson,
  existingMap: Record<string, string>
): {
  fontSizeRegions: FontSizeRegion[];
  countryCenters: CountryCenterMap;
  countryToContinentMap: Record<string, string>;
  /** 各国聚焦缩放值（新闻/搜索跳转定位用）：按国家面积自适应，小国放大更多 */
  countryFocusZoom: Record<string, number>;
} {
  const countryCenters: CountryCenterMap = {};
  const countryAreas: { name: string; area: number }[] = [];
  const countryToContinentMap = { ...existingMap };

  geoJson.features.forEach((feature: GeoJsonFeature) => {
    if (!feature.properties) return;
    let name = feature.properties.name;
    if (!name) return;

    // 标准化国家名并写回 GeoJSON 数据
    name = normalizeCountryName(name);
    feature.properties.name = name;

    let area = 0;
    const geom = feature.geometry;
    let center: [number, number] | null = feature.properties.cp || null;

    if (geom && geom.coordinates) {
      if (geom.type === 'Polygon') {
        const coords = geom.coordinates as number[][][];
        const exteriorRing = coords[0];
        area = calculatePolygonArea(exteriorRing);
        if (!center) center = calculatePolygonCentroid(exteriorRing);
      } else if (geom.type === 'MultiPolygon') {
        const coords = geom.coordinates as number[][][][];
        let maxArea = 0;
        coords.forEach((polygon) => {
          if (!polygon || !polygon[0]) return;
          const pArea = calculatePolygonArea(polygon[0]);
          area += pArea;
          if (pArea > maxArea && !feature.properties.cp) {
            maxArea = pArea;
            center = calculatePolygonCentroid(polygon[0]);
          }
        });
      }
    }

    countryAreas.push({ name, area });
    countryCenters[name] = center || [0, 0];
  });

  // 自动推断国家所属大洲
  countryAreas.sort((a, b) => a.area - b.area);

  const continentKeys = Object.keys(continents);
  countryAreas.forEach((item) => {
    if (countryToContinentMap[item.name]) return;
    const center = countryCenters[item.name];
    if (!center) return;

    let bestContinent: string | null = null;
    let bestDist = Infinity;
    continentKeys.forEach((cKey) => {
      const cCenter = continents[cKey].center;
      const dist = Math.sqrt(
        Math.pow(center[0] - cCenter[0], 2) + Math.pow(center[1] - cCenter[1], 2)
      );
      if (dist < bestDist) {
        bestDist = dist;
        bestContinent = cKey;
      }
    });
    if (bestContinent && bestDist < 80) {
      countryToContinentMap[item.name] = bestContinent;
    }
  });

  // 计算字号 + 各国聚焦缩放值（面积升序 index：小国 → 高倍率，大国 → 低倍率；
  // 全部 ≥ 3.5 保证到达即 country LOD（国家名标签显现））
  const len = countryAreas.length;
  const q1 = Math.floor(len * 0.2);
  const q2 = Math.floor(len * 0.4);
  const q3 = Math.floor(len * 0.6);
  const q4 = Math.floor(len * 0.8);
  const countryFocusZoom: Record<string, number> = {};
  countryAreas.forEach((item, index) => {
    const r = len > 1 ? index / (len - 1) : 0;
    countryFocusZoom[item.name] = Math.round((5.6 - r * 2.0) * 10) / 10;
  });

  const fontSizeRegions: FontSizeRegion[] = countryAreas.map((item, index) => {
    let fontSize: number;
    if (index >= q4) fontSize = 15;
    else if (index >= q3) fontSize = 13;
    else if (index >= q2) fontSize = 11;
    else if (index >= q1) fontSize = 9;
    else fontSize = 0;

    return {
      name: item.name,
      label: { show: fontSize > 0, fontSize },
    };
  });

  return { fontSizeRegions, countryCenters, countryToContinentMap, countryFocusZoom };
}
