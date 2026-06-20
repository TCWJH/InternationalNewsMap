import type { CountryDTO, CountryRiskDTO, CountryLayerDTO, ContinentDTO } from '@/types';

export const mockCountries: CountryDTO[] = [
  { code: 'CHINA', nameCn: '中国', nameEn: 'China', continentCode: 'asia', capitalCity: '北京', population: 1412000000, gdpBillions: 17963.0, flagEmoji: '🇨🇳', riskScore: 25 },
  { code: 'JAPAN', nameCn: '日本', nameEn: 'Japan', continentCode: 'asia', capitalCity: '东京', population: 125700000, gdpBillions: 4231.0, flagEmoji: '🇯🇵', riskScore: 15 },
  { code: 'INDIA', nameCn: '印度', nameEn: 'India', continentCode: 'asia', capitalCity: '新德里', population: 1408000000, gdpBillions: 3385.0, flagEmoji: '🇮🇳', riskScore: 30 },
  { code: 'SOUTHKOREA', nameCn: '韩国', nameEn: 'South Korea', continentCode: 'asia', capitalCity: '首尔', population: 51700000, gdpBillions: 1665.0, flagEmoji: '🇰🇷', riskScore: 20 },
  { code: 'INDONESIA', nameCn: '印度尼西亚', nameEn: 'Indonesia', continentCode: 'asia', capitalCity: '雅加达', population: 275500000, gdpBillions: 1319.0, flagEmoji: '🇮🇩', riskScore: 25 },
  { code: 'SAUDI', nameCn: '沙特阿拉伯', nameEn: 'Saudi Arabia', continentCode: 'asia', capitalCity: '利雅得', population: 36400000, gdpBillions: 1108.0, flagEmoji: '🇸🇦', riskScore: 30 },
  { code: 'RUSSIA', nameCn: '俄罗斯', nameEn: 'Russia', continentCode: 'europe', capitalCity: '莫斯科', population: 144100000, gdpBillions: 2240.0, flagEmoji: '🇷🇺', riskScore: 40 },
  { code: 'GERMANY', nameCn: '德国', nameEn: 'Germany', continentCode: 'europe', capitalCity: '柏林', population: 83800000, gdpBillions: 4072.0, flagEmoji: '🇩🇪', riskScore: 10 },
  { code: 'FRANCE', nameCn: '法国', nameEn: 'France', continentCode: 'europe', capitalCity: '巴黎', population: 67800000, gdpBillions: 2778.0, flagEmoji: '🇫🇷', riskScore: 15 },
  { code: 'UK', nameCn: '英国', nameEn: 'United Kingdom', continentCode: 'europe', capitalCity: '伦敦', population: 67300000, gdpBillions: 3070.0, flagEmoji: '🇬🇧', riskScore: 15 },
  { code: 'ITALY', nameCn: '意大利', nameEn: 'Italy', continentCode: 'europe', capitalCity: '罗马', population: 59100000, gdpBillions: 2010.0, flagEmoji: '🇮🇹', riskScore: 15 },
  { code: 'SPAIN', nameCn: '西班牙', nameEn: 'Spain', continentCode: 'europe', capitalCity: '马德里', population: 47400000, gdpBillions: 1398.0, flagEmoji: '🇪🇸', riskScore: 15 },
  { code: 'TURKEY', nameCn: '土耳其', nameEn: 'Turkey', continentCode: 'europe', capitalCity: '安卡拉', population: 85300000, gdpBillions: 906.0, flagEmoji: '🇹🇷', riskScore: 35 },
  { code: 'USA', nameCn: '美国', nameEn: 'United States', continentCode: 'northamerica', capitalCity: '华盛顿', population: 331900000, gdpBillions: 25460.0, flagEmoji: '🇺🇸', riskScore: 20 },
  { code: 'CANADA', nameCn: '加拿大', nameEn: 'Canada', continentCode: 'northamerica', capitalCity: '渥太华', population: 38200000, gdpBillions: 2140.0, flagEmoji: '🇨🇦', riskScore: 10 },
  { code: 'MEXICO', nameCn: '墨西哥', nameEn: 'Mexico', continentCode: 'northamerica', capitalCity: '墨西哥城', population: 129000000, gdpBillions: 1322.0, flagEmoji: '🇲🇽', riskScore: 30 },
  { code: 'BRAZIL', nameCn: '巴西', nameEn: 'Brazil', continentCode: 'southamerica', capitalCity: '巴西利亚', population: 214000000, gdpBillions: 1920.0, flagEmoji: '🇧🇷', riskScore: 25 },
  { code: 'ARGENTINA', nameCn: '阿根廷', nameEn: 'Argentina', continentCode: 'southamerica', capitalCity: '布宜诺斯艾利斯', population: 45800000, gdpBillions: 632.0, flagEmoji: '🇦🇷', riskScore: 30 },
  { code: 'EGYPT', nameCn: '埃及', nameEn: 'Egypt', continentCode: 'africa', capitalCity: '开罗', population: 104000000, gdpBillions: 404.0, flagEmoji: '🇪🇬', riskScore: 35 },
  { code: 'SOUTHAFRICA', nameCn: '南非', nameEn: 'South Africa', continentCode: 'africa', capitalCity: '比勒陀利亚', population: 60000000, gdpBillions: 405.0, flagEmoji: '🇿🇦', riskScore: 30 },
  { code: 'AUSTRALIA', nameCn: '澳大利亚', nameEn: 'Australia', continentCode: 'oceania', capitalCity: '堪培拉', population: 26000000, gdpBillions: 1675.0, flagEmoji: '🇦🇺', riskScore: 10 },
];

export const mockContinents: ContinentDTO[] = [
  { code: 'asia', nameCn: '亚洲', nameEn: 'Asia', centerLng: 100, centerLat: 30, zoomLevel: 2.5 },
  { code: 'europe', nameCn: '欧洲', nameEn: 'Europe', centerLng: 15, centerLat: 50, zoomLevel: 3.5 },
  { code: 'africa', nameCn: '非洲', nameEn: 'Africa', centerLng: 20, centerLat: 10, zoomLevel: 2.2 },
  { code: 'northamerica', nameCn: '北美洲', nameEn: 'North America', centerLng: -100, centerLat: 40, zoomLevel: 2.0 },
  { code: 'southamerica', nameCn: '南美洲', nameEn: 'South America', centerLng: -60, centerLat: -15, zoomLevel: 2.2 },
  { code: 'oceania', nameCn: '大洋洲', nameEn: 'Oceania', centerLng: 135, centerLat: -25, zoomLevel: 2.5 },
  { code: 'antarctica', nameCn: '南极洲', nameEn: 'Antarctica', centerLng: 0, centerLat: -70, zoomLevel: 2.0 },
];

export const mockRiskMap: Record<string, CountryRiskDTO> = {
  CHINA: { code: 'CHINA', nameCn: '中国', nameEn: 'China', riskScore: 25, newsCount: 3, critCount: 0, warnCount: 1, continentCode: 'asia' },
  JAPAN: { code: 'JAPAN', nameCn: '日本', nameEn: 'Japan', riskScore: 15, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'asia' },
  INDIA: { code: 'INDIA', nameCn: '印度', nameEn: 'India', riskScore: 30, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'asia' },
  SOUTHKOREA: { code: 'SOUTHKOREA', nameCn: '韩国', nameEn: 'South Korea', riskScore: 20, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'asia' },
  INDONESIA: { code: 'INDONESIA', nameCn: '印度尼西亚', nameEn: 'Indonesia', riskScore: 25, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'asia' },
  SAUDI: { code: 'SAUDI', nameCn: '沙特阿拉伯', nameEn: 'Saudi Arabia', riskScore: 30, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'asia' },
  RUSSIA: { code: 'RUSSIA', nameCn: '俄罗斯', nameEn: 'Russia', riskScore: 40, newsCount: 2, critCount: 0, warnCount: 1, continentCode: 'europe' },
  GERMANY: { code: 'GERMANY', nameCn: '德国', nameEn: 'Germany', riskScore: 10, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'europe' },
  FRANCE: { code: 'FRANCE', nameCn: '法国', nameEn: 'France', riskScore: 15, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'europe' },
  UK: { code: 'UK', nameCn: '英国', nameEn: 'United Kingdom', riskScore: 15, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'europe' },
  ITALY: { code: 'ITALY', nameCn: '意大利', nameEn: 'Italy', riskScore: 15, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'europe' },
  SPAIN: { code: 'SPAIN', nameCn: '西班牙', nameEn: 'Spain', riskScore: 15, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'europe' },
  TURKEY: { code: 'TURKEY', nameCn: '土耳其', nameEn: 'Turkey', riskScore: 35, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'europe' },
  USA: { code: 'USA', nameCn: '美国', nameEn: 'United States', riskScore: 20, newsCount: 2, critCount: 0, warnCount: 1, continentCode: 'northamerica' },
  CANADA: { code: 'CANADA', nameCn: '加拿大', nameEn: 'Canada', riskScore: 10, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'northamerica' },
  MEXICO: { code: 'MEXICO', nameCn: '墨西哥', nameEn: 'Mexico', riskScore: 30, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'northamerica' },
  BRAZIL: { code: 'BRAZIL', nameCn: '巴西', nameEn: 'Brazil', riskScore: 25, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'southamerica' },
  ARGENTINA: { code: 'ARGENTINA', nameCn: '阿根廷', nameEn: 'Argentina', riskScore: 30, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'southamerica' },
  EGYPT: { code: 'EGYPT', nameCn: '埃及', nameEn: 'Egypt', riskScore: 35, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'africa' },
  SOUTHAFRICA: { code: 'SOUTHAFRICA', nameCn: '南非', nameEn: 'South Africa', riskScore: 30, newsCount: 1, critCount: 0, warnCount: 1, continentCode: 'africa' },
  AUSTRALIA: { code: 'AUSTRALIA', nameCn: '澳大利亚', nameEn: 'Australia', riskScore: 10, newsCount: 1, critCount: 0, warnCount: 0, continentCode: 'oceania' },
};

export const mockLayers: Record<string, CountryLayerDTO> = {
  CHINA: { code: 'CHINA', nameCn: '中国', population: 1412000000, gdpBillions: 17963.0, riskScore: 25 },
  JAPAN: { code: 'JAPAN', nameCn: '日本', population: 125700000, gdpBillions: 4231.0, riskScore: 15 },
  INDIA: { code: 'INDIA', nameCn: '印度', population: 1408000000, gdpBillions: 3385.0, riskScore: 30 },
  SOUTHKOREA: { code: 'SOUTHKOREA', nameCn: '韩国', population: 51700000, gdpBillions: 1665.0, riskScore: 20 },
  INDONESIA: { code: 'INDONESIA', nameCn: '印度尼西亚', population: 275500000, gdpBillions: 1319.0, riskScore: 25 },
  SAUDI: { code: 'SAUDI', nameCn: '沙特阿拉伯', population: 36400000, gdpBillions: 1108.0, riskScore: 30 },
  RUSSIA: { code: 'RUSSIA', nameCn: '俄罗斯', population: 144100000, gdpBillions: 2240.0, riskScore: 40 },
  GERMANY: { code: 'GERMANY', nameCn: '德国', population: 83800000, gdpBillions: 4072.0, riskScore: 10 },
  FRANCE: { code: 'FRANCE', nameCn: '法国', population: 67800000, gdpBillions: 2778.0, riskScore: 15 },
  UK: { code: 'UK', nameCn: '英国', population: 67300000, gdpBillions: 3070.0, riskScore: 15 },
  ITALY: { code: 'ITALY', nameCn: '意大利', population: 59100000, gdpBillions: 2010.0, riskScore: 15 },
  SPAIN: { code: 'SPAIN', nameCn: '西班牙', population: 47400000, gdpBillions: 1398.0, riskScore: 15 },
  TURKEY: { code: 'TURKEY', nameCn: '土耳其', population: 85300000, gdpBillions: 906.0, riskScore: 35 },
  USA: { code: 'USA', nameCn: '美国', population: 331900000, gdpBillions: 25460.0, riskScore: 20 },
  CANADA: { code: 'CANADA', nameCn: '加拿大', population: 38200000, gdpBillions: 2140.0, riskScore: 10 },
  MEXICO: { code: 'MEXICO', nameCn: '墨西哥', population: 129000000, gdpBillions: 1322.0, riskScore: 30 },
  BRAZIL: { code: 'BRAZIL', nameCn: '巴西', population: 214000000, gdpBillions: 1920.0, riskScore: 25 },
  ARGENTINA: { code: 'ARGENTINA', nameCn: '阿根廷', population: 45800000, gdpBillions: 632.0, riskScore: 30 },
  EGYPT: { code: 'EGYPT', nameCn: '埃及', population: 104000000, gdpBillions: 404.0, riskScore: 35 },
  SOUTHAFRICA: { code: 'SOUTHAFRICA', nameCn: '南非', population: 60000000, gdpBillions: 405.0, riskScore: 30 },
  AUSTRALIA: { code: 'AUSTRALIA', nameCn: '澳大利亚', population: 26000000, gdpBillions: 1675.0, riskScore: 10 },
};

export function getMockCountry(code: string): CountryDTO | null {
  return mockCountries.find((c) => c.code === code) || null;
}

export function getMockAllCountries(): CountryDTO[] {
  return mockCountries;
}

export function getMockContinents(): ContinentDTO[] {
  return mockContinents;
}

export function getMockRiskMap(): Record<string, CountryRiskDTO> {
  return mockRiskMap;
}

export function getMockLayers(): Record<string, CountryLayerDTO> {
  return mockLayers;
}
