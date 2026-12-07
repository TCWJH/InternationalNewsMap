/**
 * WorldMap 共享常量与纯工具：GeoJSON 数据源、LOD 分档、默认视角、拖拽边界、大洲推断。
 * option 构造（worldMapOption）与各交互 hook 共用，避免魔法数字散落。
 */
import { continents } from '@/data/continents';

/** 优先使用本地静态资源（最可靠），失败后回退到公网 CDN */
export const MAP_DATA_URLS = [
  '/InternationalNewsMap/data/world.json',
  'https://geo.datav.aliyun.com/areas_v3/bound/world.json',
  'https://cdn.jsdelivr.net/npm/echarts@4.9.0/map/json/world.json',
] as const;

/** 缩放层级（LOD）：世界视角看大洲标签，拉近后逐层展开国家 */
export type LodLevel = 'world' | 'continent' | 'country';

export const LOD_WORLD_MAX = 2.0; // zoom < 2.0 → world
export const LOD_CONTINENT_MAX = 3.5; // 2.0~3.5 → continent，>= 3.5 → country

/** 全球视角的默认 zoom / center（首次加载、复位、聚焦后回读的兜底值） */
export const DEFAULT_ZOOM = 1.1;
export const DEFAULT_CENTER: [number, number] = [0, 10];

/** 拖拽边界：视角中心点允许的经纬度范围（显示区域只能在该边界内移动） */
export const BOUND_LON: [number, number] = [-180, 180];
export const BOUND_LAT: [number, number] = [-85, 85];

export const clamp = (v: number, lo: number, hi: number) => Math.min(hi, Math.max(lo, v));

/** 由 zoom 推断 LOD 层级（georoam 与键盘缩放共用同一分档规则） */
export function lodFromZoom(zoom: number): LodLevel {
  return zoom < LOD_WORLD_MAX ? 'world' : zoom < LOD_CONTINENT_MAX ? 'continent' : 'country';
}

/** 由当前地图中心经纬度推断所在大洲（自由拖拽时筹码条跟随） */
export function nearestContinentKey(center: [number, number]): string | null {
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
