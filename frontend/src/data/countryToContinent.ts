/**
 * 国家→大洲映射（大写键）
 * 自动推断在 geoCalculations.ts 中补充
 */
export const countryToContinentMap: Record<string, string> = {
  CHINA: 'asia',
  JAPAN: 'asia',
  INDIA: 'asia',
  SOUTHKOREA: 'asia',
  INDONESIA: 'asia',
  SAUDI: 'asia',
  RUSSIA: 'europe',
  GERMANY: 'europe',
  FRANCE: 'europe',
  UK: 'europe',
  ITALY: 'europe',
  SPAIN: 'europe',
  TURKEY: 'europe',
  USA: 'northamerica',
  CANADA: 'northamerica',
  MEXICO: 'northamerica',
  BRAZIL: 'southamerica',
  ARGENTINA: 'southamerica',
  EGYPT: 'africa',
  SOUTHAFRICA: 'africa',
  AUSTRALIA: 'oceania',
};
