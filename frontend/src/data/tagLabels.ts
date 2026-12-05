/**
 * 新闻分类标签映射（全站统一数据源）。
 * 新增分类时只改这里，避免各面板各维护一份导致文案漂移。
 */

/** 完整中文名（覆盖层面板标题/统计处使用，含"全部新闻"聚合项） */
export const TAG_LABELS: Record<string, string> = {
  ALL: '全部新闻',
  TECH: '科技动态',
  ECONOMY: '经济金融',
  ENERGY: '能源供应',
  POLITICS: '政治局势',
  HEALTH: '卫生疫情',
  DEFENSE: '防务安全',
  DISASTER: '灾害事故',
  JUSTICE: '司法法治',
  SPORTS: '体育赛事',
  ENTERTAINMENT: '文娱产业',
  GENERAL: '其他',
};

/** 短中文名（空间紧凑处：事件脉络 / 简报行内 / 管理页表格） */
export const TAG_LABELS_SHORT: Record<string, string> = {
  TECH: '科技',
  ECONOMY: '经济',
  ENERGY: '能源',
  POLITICS: '政治',
  HEALTH: '卫生',
  DEFENSE: '防务',
  DISASTER: '灾害',
  JUSTICE: '司法',
  SPORTS: '体育',
  ENTERTAINMENT: '娱乐',
  GENERAL: '综合',
};
