import type { NewsItemDTO } from '@/types';

export const mockNewsData: Record<string, NewsItemDTO[]> = {
  CHINA: [
    {
      id: 1,
      countryCode: 'CHINA',
      title: '前沿技术产业带全线升级，数智化转型取得突破性进展',
      time: '10分钟前',
      tag: 'ECONOMY',
      severity: 'WARN',
      isActive: true,
      publishedAt: new Date(Date.now() - 10 * 60 * 1000).toISOString(),
    },
    {
      id: 2,
      countryCode: 'CHINA',
      title: '国际科技创新博览会在京隆重开幕，全球巨头联合参展',
      time: '1小时前',
      tag: 'TECH',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 60 * 60 * 1000).toISOString(),
    },
    {
      id: 3,
      countryCode: 'CHINA',
      title: '新能源汽车出口量同比增长超50%，产业链优势持续扩大',
      time: '3小时前',
      tag: 'ENERGY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 3 * 60 * 60 * 1000).toISOString(),
    },
  ],
  USA: [
    {
      id: 4,
      countryCode: 'USA',
      title: '会议纪要流出，市场对下季度核心流动性预期持平',
      time: '5分钟前',
      tag: 'ECONOMY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 5 * 60 * 1000).toISOString(),
    },
    {
      id: 5,
      countryCode: 'USA',
      title: '东海岸核心枢纽遭遇强对流气候，部分跨国航班与供应链调配受阻',
      time: '45分钟前',
      tag: 'ENERGY',
      severity: 'WARN',
      isActive: true,
      publishedAt: new Date(Date.now() - 45 * 60 * 1000).toISOString(),
    },
  ],
  RUSSIA: [
    {
      id: 6,
      countryCode: 'RUSSIA',
      title: '跨境极地物流大通道货运量创历史新高，北极航道全面提速',
      time: '25分钟前',
      tag: 'ECONOMY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 25 * 60 * 1000).toISOString(),
    },
    {
      id: 7,
      countryCode: 'RUSSIA',
      title: '远东跨国经济合作区正式挂牌，多国联合投资全面落地',
      time: '2小时前',
      tag: 'ECONOMY',
      severity: 'WARN',
      isActive: true,
      publishedAt: new Date(Date.now() - 2 * 60 * 60 * 1000).toISOString(),
    },
  ],
  JAPAN: [
    {
      id: 8,
      countryCode: 'JAPAN',
      title: 'Japan unveils next-gen semiconductor research hub to boost chip self-sufficiency',
      time: '30分钟前',
      tag: 'TECH',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 30 * 60 * 1000).toISOString(),
    },
  ],
  INDIA: [
    {
      id: 9,
      countryCode: 'INDIA',
      title: 'India records record-high renewable energy installations in Q1 fiscal year',
      time: '1小时前',
      tag: 'ENERGY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 60 * 60 * 1000).toISOString(),
    },
  ],
  SOUTHKOREA: [
    {
      id: 10,
      countryCode: 'SOUTHKOREA',
      title: 'South Korea announces major investment in AI infrastructure and digital transformation',
      time: '20分钟前',
      tag: 'TECH',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 20 * 60 * 1000).toISOString(),
    },
  ],
  GERMANY: [
    {
      id: 11,
      countryCode: 'GERMANY',
      title: 'German industrial output rises as manufacturing sector shows signs of recovery',
      time: '2小时前',
      tag: 'ECONOMY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 2 * 60 * 60 * 1000).toISOString(),
    },
  ],
  FRANCE: [
    {
      id: 12,
      countryCode: 'FRANCE',
      title: 'France launches new nuclear energy roadmap to strengthen energy independence',
      time: '3小时前',
      tag: 'ENERGY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 3 * 60 * 60 * 1000).toISOString(),
    },
  ],
  UK: [
    {
      id: 13,
      countryCode: 'UK',
      title: 'UK trade delegation secures landmark deals with Indo-Pacific partners',
      time: '1小时前',
      tag: 'ECONOMY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 60 * 60 * 1000).toISOString(),
    },
  ],
  ITALY: [
    {
      id: 14,
      countryCode: 'ITALY',
      title: 'Italy ramps up investment in Mediterranean energy corridor project',
      time: '4小时前',
      tag: 'ENERGY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 4 * 60 * 60 * 1000).toISOString(),
    },
  ],
  SPAIN: [
    {
      id: 15,
      countryCode: 'SPAIN',
      title: 'Spain leads EU renewable energy push with record solar capacity additions',
      time: '2小时前',
      tag: 'ENERGY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 2 * 60 * 60 * 1000).toISOString(),
    },
  ],
  BRAZIL: [
    {
      id: 16,
      countryCode: 'BRAZIL',
      title: 'Brazil trade surplus widens as agricultural exports reach new highs',
      time: '3小时前',
      tag: 'ECONOMY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 3 * 60 * 60 * 1000).toISOString(),
    },
  ],
  CANADA: [
    {
      id: 17,
      countryCode: 'CANADA',
      title: 'Canada unveils critical minerals strategy to strengthen supply chain resilience',
      time: '1小时前',
      tag: 'ECONOMY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 60 * 60 * 1000).toISOString(),
    },
  ],
  MEXICO: [
    {
      id: 18,
      countryCode: 'MEXICO',
      title: 'Mexico nearshoring boom drives record foreign direct investment inflows',
      time: '5小时前',
      tag: 'ECONOMY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 5 * 60 * 60 * 1000).toISOString(),
    },
  ],
  AUSTRALIA: [
    {
      id: 19,
      countryCode: 'AUSTRALIA',
      title: 'Australia secures major critical minerals supply agreements with global partners',
      time: '2小时前',
      tag: 'ECONOMY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 2 * 60 * 60 * 1000).toISOString(),
    },
  ],
  SAUDI: [
    {
      id: 20,
      countryCode: 'SAUDI',
      title: 'Saudi Arabia accelerates renewable energy projects under Vision 2030 framework',
      time: '3小时前',
      tag: 'ENERGY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 3 * 60 * 60 * 1000).toISOString(),
    },
  ],
  TURKEY: [
    {
      id: 21,
      countryCode: 'TURKEY',
      title: 'Turkey boosts defense industry exports with new international partnerships',
      time: '1小时前',
      tag: 'TECH',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 60 * 60 * 1000).toISOString(),
    },
  ],
  EGYPT: [
    {
      id: 22,
      countryCode: 'EGYPT',
      title: 'Egypt expands Suez Canal economic zone to attract global manufacturing investment',
      time: '4小时前',
      tag: 'ECONOMY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 4 * 60 * 60 * 1000).toISOString(),
    },
  ],
  SOUTHAFRICA: [
    {
      id: 23,
      countryCode: 'SOUTHAFRICA',
      title: 'South Africa announces comprehensive energy reform plan to address power challenges',
      time: '2小时前',
      tag: 'ENERGY',
      severity: 'WARN',
      isActive: true,
      publishedAt: new Date(Date.now() - 2 * 60 * 60 * 1000).toISOString(),
    },
  ],
  ARGENTINA: [
    {
      id: 24,
      countryCode: 'ARGENTINA',
      title: 'Argentina economic reform measures show early signs of stabilizing inflation trend',
      time: '6小时前',
      tag: 'ECONOMY',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 6 * 60 * 60 * 1000).toISOString(),
    },
  ],
  INDONESIA: [
    {
      id: 25,
      countryCode: 'INDONESIA',
      title: 'Indonesia accelerates nickel processing capacity to dominate EV battery supply chain',
      time: '3小时前',
      tag: 'TECH',
      severity: 'STBL',
      isActive: true,
      publishedAt: new Date(Date.now() - 3 * 60 * 60 * 1000).toISOString(),
    },
  ],
};

export function getMockNewsByCountry(countryCode: string, tag?: string, severity?: string): NewsItemDTO[] {
  const items = mockNewsData[countryCode] || [];
  return items.filter((item) => {
    if (tag && tag !== 'ALL' && item.tag !== tag) return false;
    if (severity && severity !== 'ALL' && item.severity !== severity) return false;
    return true;
  });
}

export function getMockAllNews(): Record<string, NewsItemDTO[]> {
  return mockNewsData;
}
