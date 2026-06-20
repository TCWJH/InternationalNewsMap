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

export const continentScatterData = [
  { name: '亚洲', value: [100, 30], key: 'asia' },
  { name: '欧洲', value: [15, 50], key: 'europe' },
  { name: '非洲', value: [20, 10], key: 'africa' },
  { name: '北美洲', value: [-100, 40], key: 'northamerica' },
  { name: '南美洲', value: [-60, -15], key: 'southamerica' },
  { name: '大洋洲', value: [135, -25], key: 'oceania' },
  { name: '南极洲', value: [0, -70], key: 'antarctica' },
];
