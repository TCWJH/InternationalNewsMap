import { useMemo } from 'react';
import { useSettingsStore, type Lang } from '@/stores/settingsStore';

/* ---- 中文（默认） ---- */
const zh = {
  // 顶栏
  searchPlaceholder: '搜索条目：新闻、国家、分类...',
  login: '登录',
  settings: '偏好设置',
  globalFeed: '全球流：无法归属单一国家的新闻（美联储降息、OpenAI 发模型、国际油价等）',
  playback: '历史回放',
  dailyBriefing: '每日简报',
  bookmarkCenter: '收藏中心',
  toggleTheme: '切换亮色主题',
  toggleThemeDark: '切换暗色主题',
  // 设置面板
  prefsTitle: '偏好设置',
  prefsDesc: '所有设置只保存在当前浏览器里，换设备不会同步。',
  sectionLanguage: '语言',
  sectionTheme: '主题',
  langZh: '中文',
  langEn: 'English',
  themeDark: '深色',
  themeLight: '浅色',
  close: '关闭',
  // 侧栏分组
  groupCategories: '新闻分类',
  groupViewport: '区域视角',
  groupTerminal: '终端功能',
  collapseSidebar: '收起侧边栏',
  expandSidebar: '展开侧边栏',
  // 新闻分类
  tagALL: '全部情报',
  tagTECH: '科技动态',
  tagECONOMY: '经济金融',
  tagENERGY: '能源供应',
  tagPOLITICS: '政治局势',
  tagHEALTH: '卫生疫情',
  tagDEFENSE: '防务安全',
  tagDISASTER: '灾害事故',
  tagJUSTICE: '司法法治',
  tagSPORTS: '体育赛事',
  tagENTERTAINMENT: '文娱产业',
  tagGENERAL: '其他',
  // 终端功能
  fnBrief: '今日简报',
  fnWeekly: '每周简报',
  fnFollows: '关注订阅',
  fnAnalytics: '数据分析',
  fnEvents: '事件脉络',
  // 区域视角
  regionGLOBAL: '全球视图',
  regionAsia: '亚洲',
  regionEurope: '欧洲',
  regionAfrica: '非洲',
  regionNorthamerica: '北美洲',
  regionSouthamerica: '南美洲',
  regionOceania: '大洋洲',
  regionAntarctica: '南极洲',
  // 地图
  mapNewsCount: '{n} 条新闻',
  mapClickHint: '点击查看该国新闻 →',
  resetView: '复位到全球视角',
  legendRisk: 'RISK / 风险等级',
  legendDensity: 'DENSITY / 新闻密度',
  legendPopulation: 'POPULATION / 人口规模',
  legendGdp: 'GDP / 经济规模',
};

type DictKey = keyof typeof zh;

/* ---- English ---- */
const en: Record<DictKey, string> = {
  searchPlaceholder: 'Search: news, countries, categories...',
  login: 'Sign In',
  settings: 'Preferences',
  globalFeed: 'Global feed: news not attributable to a single country',
  playback: 'History Playback',
  dailyBriefing: 'Daily Briefing',
  bookmarkCenter: 'Bookmarks',
  toggleTheme: 'Switch to light theme',
  toggleThemeDark: 'Switch to dark theme',
  prefsTitle: 'PREFERENCES',
  prefsDesc: 'All settings are stored in this browser only and will not sync across devices.',
  sectionLanguage: 'LANGUAGE',
  sectionTheme: 'THEME',
  langZh: '中文',
  langEn: 'English',
  themeDark: 'Dark',
  themeLight: 'Light',
  close: 'Close',
  groupCategories: 'CATEGORIES',
  groupViewport: 'VIEWPORT',
  groupTerminal: 'TERMINAL',
  collapseSidebar: 'Collapse sidebar',
  expandSidebar: 'Expand sidebar',
  tagALL: 'All News',
  tagTECH: 'Technology',
  tagECONOMY: 'Economy',
  tagENERGY: 'Energy',
  tagPOLITICS: 'Politics',
  tagHEALTH: 'Health',
  tagDEFENSE: 'Defense',
  tagDISASTER: 'Disaster',
  tagJUSTICE: 'Justice',
  tagSPORTS: 'Sports',
  tagENTERTAINMENT: 'Entertainment',
  tagGENERAL: 'General',
  fnBrief: 'Daily Brief',
  fnWeekly: 'Weekly Brief',
  fnFollows: 'Subscriptions',
  fnAnalytics: 'Analytics',
  fnEvents: 'Event Chains',
  regionGLOBAL: 'Global View',
  regionAsia: 'Asia',
  regionEurope: 'Europe',
  regionAfrica: 'Africa',
  regionNorthamerica: 'North America',
  regionSouthamerica: 'South America',
  regionOceania: 'Oceania',
  regionAntarctica: 'Antarctica',
  mapNewsCount: '{n} news items',
  mapClickHint: 'Click to view news →',
  resetView: 'Reset to global view',
  legendRisk: 'RISK / Risk Level',
  legendDensity: 'DENSITY / News Density',
  legendPopulation: 'POPULATION',
  legendGdp: 'GDP',
};

const dict: Record<Lang, Record<DictKey, string>> = { zh, en };

export type I18nKey = DictKey;
export type TFunc = (key: DictKey, params?: Record<string, string | number>) => string;

export function makeT(lang: Lang): TFunc {
  return (key, params) => {
    let s: string = dict[lang]?.[key] ?? dict.zh[key] ?? key;
    if (params) {
      for (const [k, v] of Object.entries(params)) s = s.replace(`{${k}}`, String(v));
    }
    return s;
  };
}

/** 取当前语言的 t 函数（随语言切换更新引用，组件自动重渲染） */
export function useT(): TFunc {
  const lang = useSettingsStore((s) => s.lang);
  return useMemo(() => makeT(lang), [lang]);
}
