/**
 * 全局标签徽章配色类（对应 styles/tagBadges.css 中的 .fb-XX）。
 * 未知分类回退 GENERAL 色，与旧组件内映射行为一致。
 */
const KNOWN_TAGS = new Set([
  'TECH',
  'ECONOMY',
  'ENERGY',
  'POLITICS',
  'HEALTH',
  'DEFENSE',
  'DISASTER',
  'JUSTICE',
  'SPORTS',
  'ENTERTAINMENT',
  'GENERAL',
]);

export const tagBadgeClass = (tag: string): string => `fb-${KNOWN_TAGS.has(tag) ? tag : 'GENERAL'}`;
