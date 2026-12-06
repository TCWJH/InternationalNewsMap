import type { ContinentConfig } from '@/types';

export const continents: Record<string, ContinentConfig> = {
  asia: { key: 'asia', name: '亚洲', center: [100, 30], zoom: 2.5 },
  europe: { key: 'europe', name: '欧洲', center: [15, 50], zoom: 3.5 },
  africa: { key: 'africa', name: '非洲', center: [20, 10], zoom: 2.2 },
  northamerica: { key: 'northamerica', name: '北美洲', center: [-100, 40], zoom: 2.0 },
  southamerica: { key: 'southamerica', name: '南美洲', center: [-60, -15], zoom: 2.2 },
  oceania: { key: 'oceania', name: '大洋洲', center: [135, -25], zoom: 2.5 },
  antarctica: { key: 'antarctica', name: '南极洲', center: [0, -70], zoom: 2.0 },
};

// name 保留中文供 store/筹码条/总览等内部逻辑使用；nameEn 仅用于地图大洲标签显示，
// 与国家标签（CHINA/RUSSIA）统一为英文大写格式。
export const continentScatterData = [
  { name: '亚洲', nameEn: 'ASIA', value: [100, 30], key: 'asia' },
  { name: '欧洲', nameEn: 'EUROPE', value: [15, 50], key: 'europe' },
  { name: '非洲', nameEn: 'AFRICA', value: [20, 10], key: 'africa' },
  { name: '北美洲', nameEn: 'NORTH AMERICA', value: [-100, 40], key: 'northamerica' },
  { name: '南美洲', nameEn: 'SOUTH AMERICA', value: [-60, -15], key: 'southamerica' },
  { name: '大洋洲', nameEn: 'OCEANIA', value: [135, -25], key: 'oceania' },
  { name: '南极洲', nameEn: 'ANTARCTICA', value: [0, -70], key: 'antarctica' },
];

/** 大洲主色（与数据分析档案卡 contColors 一致），用于 WORLD 层级大洲情报框边框 */
export const continentColors: Record<string, string> = {
  asia: '#f2cc00',
  europe: '#ffa657',
  africa: '#56d364',
  northamerica: '#d29922',
  southamerica: '#f85149',
  oceania: '#7dd3fc',
  antarctica: '#8b949e',
};
