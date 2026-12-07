/**
 * 地图着色：按当前 riskMapMode 把数值映射为区域填充色。
 * 纯函数 + 色板参数（不依赖 React / store），便于 option 构造层直接复用。
 */
import type { ThemeMode } from '@/stores/themeStore';
import type { MapPalette } from './worldMapTypes';

/** 热力图颜色（风险分） */
export function getRiskColor(score: number | null | undefined, palette: MapPalette): string {
  if (score == null || score === 0) return palette.mapArea;
  if (score < 20) return 'rgba(63, 185, 80, 0.18)';
  if (score < 40) return 'rgba(210, 153, 34, 0.18)';
  if (score < 60) return 'rgba(248, 81, 73, 0.22)';
  return 'rgba(248, 81, 73, 0.38)';
}

/** 新闻密度颜色（按国家新闻条数分档） */
export function getDensityColor(count: number | null | undefined, palette: MapPalette): string {
  if (!count || count === 0) return palette.mapArea;
  if (count <= 3) return 'rgba(63, 185, 80, 0.18)';
  if (count <= 8) return 'rgba(210, 153, 34, 0.18)';
  if (count <= 15) return 'rgba(248, 81, 73, 0.22)';
  return 'rgba(248, 81, 73, 0.38)';
}

/** 人口颜色（对数归一化；亮色主题用暗金保证与纸面底色的对比，暗色主题保持亮金） */
export function getPopulationColor(
  pop: number | null | undefined,
  palette: MapPalette,
  theme: ThemeMode,
): string {
  if (!pop || pop === 0) return palette.mapArea;
  const logMin = Math.log(1e6);
  const logMax = Math.log(1.5e9);
  const t = Math.max(0, Math.min(1, (Math.log(pop) - logMin) / (logMax - logMin)));
  const gold = theme === 'light' ? '166, 133, 0' : '242, 204, 0';
  return `rgba(${gold}, ${0.05 + t * 0.4})`;
}

/** GDP 颜色（对数归一化，与人口同一套 0.05~0.45 透明度区间） */
export function getGdpColor(
  gdp: number | null | undefined,
  palette: MapPalette,
  theme: ThemeMode,
): string {
  if (!gdp || gdp === 0) return palette.mapArea;
  const logMin = Math.log(10);
  const logMax = Math.log(25000);
  const t = Math.max(0, Math.min(1, (Math.log(gdp) - logMin) / (logMax - logMin)));
  const orange = theme === 'light' ? '188, 76, 0' : '255, 165, 87';
  return `rgba(${orange}, ${0.05 + t * 0.4})`;
}
