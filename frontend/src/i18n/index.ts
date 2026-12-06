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
  fnNotes: '随笔',
  // 随笔
  notesTitle: '随笔',
  notesDesc: '记录你自己的看法与分析，文档只保存在当前浏览器本地。',
  notesNew: '新建文档',
  notesEmpty: '暂无文档，点击「新建文档」开始记录',
  notesEmptyDoc: '（空文档）',
  notesUntitled: '未命名随笔',
  notesDelete: '删除文档（需二次确认）',
  notesDeleted: '文档已删除',
  notesWriting: '新建随笔',
  notesEdit: '编辑随笔',
  notesTitlePlaceholder: '输入标题…',
  notesContentPlaceholder: '写下你的看法与分析…',
  notesSave: '保存',
  notesSaved: '已保存',
  notesSavedAt: '保存于',
  // 随笔存储（设置面板）
  notesStorageTitle: '随笔存储',
  notesStorageDocs: '文档：{n} 篇',
  notesStorageSize: '占用：{size} KB',
  notesLocate: '查找文件位置',
  notesClear: '清理文档',
  notesClearConfirm: '确认清理？',
  notesCleared: '随笔存储已清空',
  notesStorageWhere: '存储位置',
  notesStorageWhereValue: '{browser} 本地存储（localStorage），换浏览器/设备不同步',
  notesStorageKey: '存储键名',
  notesStoragePath: '物理文件目录（参考）',
  notesStorageHint: '浏览器安全限制不允许网页直接打开本地文件夹，可复制上方路径在文件管理器中打开查看（Profile 目录内的 Local Storage）。清理文档不可恢复，请先备份重要内容。',
  notesCopyPath: '复制路径',
  notesPathCopied: '路径已复制到剪贴板',
  notesPathCopyFail: '复制失败，请手动选择路径文本复制',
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
  mapContinentHint: '点击查看该大洲全部新闻 →',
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
  fnNotes: 'Notes',
  // Notes
  notesTitle: 'NOTES',
  notesDesc: 'Write down your own views and analysis. Documents are stored in this browser only.',
  notesNew: 'New Document',
  notesEmpty: 'No documents yet. Click "New Document" to start writing',
  notesEmptyDoc: '(empty document)',
  notesUntitled: 'Untitled Note',
  notesDelete: 'Delete document (double-confirm)',
  notesDeleted: 'Document deleted',
  notesWriting: 'NEW NOTE',
  notesEdit: 'EDIT NOTE',
  notesTitlePlaceholder: 'Enter a title...',
  notesContentPlaceholder: 'Write your views and analysis...',
  notesSave: 'Save',
  notesSaved: 'Saved',
  notesSavedAt: 'saved at',
  // Notes storage (settings)
  notesStorageTitle: 'NOTES STORAGE',
  notesStorageDocs: 'Docs: {n}',
  notesStorageSize: 'Size: {size} KB',
  notesLocate: 'Locate Files',
  notesClear: 'Clear Docs',
  notesClearConfirm: 'Confirm clear?',
  notesCleared: 'Notes storage cleared',
  notesStorageWhere: 'LOCATION',
  notesStorageWhereValue: '{browser} local storage (localStorage). Not synced across browsers/devices.',
  notesStorageKey: 'STORAGE KEY',
  notesStoragePath: 'PHYSICAL DIRECTORY (reference)',
  notesStorageHint: 'Browser security prevents a web page from opening a local folder directly. Copy the path above and open it in your file manager (Local Storage inside the browser profile). Clearing is irreversible — back up important content first.',
  notesCopyPath: 'Copy Path',
  notesPathCopied: 'Path copied to clipboard',
  notesPathCopyFail: 'Copy failed. Please select and copy the path manually',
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
  mapContinentHint: 'Click to view all news in this continent →',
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
