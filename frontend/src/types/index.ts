// ==================
// 通用类型
// ==================

// ==================
// 认证相关
// ==================

export interface LoginRequest {
  username: string;
  password: string;
  captchaKey: string;
  captchaCode: string;
  rememberMe?: boolean;
}

export interface LoginResponse {
  success: boolean;
  message: string;
  username?: string;
  role?: string;
}

export interface RegisterRequest {
  username: string;
  password: string;
  captchaKey: string;
  captchaCode: string;
  email?: string;
  phone?: string;
}

export interface SendVerifyCodeRequest {
  type: 'email' | 'phone';
  identifier: string;
}

export interface SendVerifyCodeResponse {
  success: boolean;
  message: string;
  expireMinutes: number;
}

export interface PasswordlessLoginRequest {
  type: 'email' | 'phone';
  identifier: string;
  verifyCode: string;
}

export interface PasswordlessLoginResponse {
  success: boolean;
  message: string;
  username?: string;
  role?: string;
}

export interface UserProfileDTO {
  id: number;
  username: string;
  role: string;
  enabled: boolean;
  email?: string;
  phone?: string;
  address?: string;
  avatarUrl?: string;
  createdAt: string;
  updatedAt: string;
}

export interface UpdateProfileRequest {
  email?: string;
  phone?: string;
  address?: string;
  avatarUrl?: string;
}

export interface ChangePasswordRequest {
  oldPassword: string;
  newPassword: string;
  confirmPassword: string;
}

export interface AuthStatus {
  authenticated: boolean;
  username?: string;
  role?: string;
}

export interface CsrfResponse {
  token: string;
}

// ==================
// 新闻相关
// ==================

export type Tag = 'ALL' | 'TECH' | 'ECONOMY' | 'ENERGY' | 'POLITICS' | 'HEALTH' | 'DEFENSE' | 'DISASTER' | 'JUSTICE' | 'SPORTS' | 'ENTERTAINMENT' | 'GENERAL';
export type Severity = 'CRIT' | 'WARN' | 'STBL';

export interface NewsItemDTO {
  id: number;
  title: string;
  /** 摘要：RSS 正文首段（媒体源才有；Google News 源没有真实摘要，为空） */
  summary?: string;
  time: string;
  tag: Tag;
  severity: Severity;
  countryCode: string;
  sourceUrl?: string;
  isActive: boolean;
  publishedAt?: string;
}

/** 事件脉络：同一事件的后续报道聚合为一个事件节点 */
export interface EventSummary {
  id: number;
  title: string;
  latestTitle?: string;
  tag: Tag;
  severity: Severity;
  countryCode: string;
  countryName?: string;
  newsCount: number;
  firstSeen?: string;
  lastSeen?: string;
  trackedDays?: number;
  /** 详情接口返回：事件链（按时间升序） */
  news?: NewsItemDTO[];
  /** 详情接口返回：时间线子主题分节。label 为空是「其他进展」收容节；newsIds 是 news 的子集 */
  sections?: { label: string | null; newsIds: number[] }[];
}

export interface CountryNewsCount {
  code: string;
  nameCn: string;
  count: number;
}

/** 每日简报中的一条事件 */
export interface BriefingHighlight {
  eventId: number;
  title: string;
  latestTitle?: string;
  tag: Tag;
  severity: Severity;
  countryCode?: string;
  countryName?: string;
  /** 当日报道数 */
  todayReports: number;
  /** 事件累计报道数 */
  totalReports: number;
  trackedDays: number;
  /** NEW 今日新起 / UPDATE 有新进展 / ONGOING 延续 */
  badge: 'NEW' | 'UPDATE' | 'ONGOING' | string;
  score: number;
  /** 当日报道 id（升序），用于已读判定 */
  newsIds: number[];
  lastSeen?: string;
  /** 一句话摘要：当日最新 3 条标题拼接（单条报道时为空） */
  summary?: string;
  /** 排序理由标注（危急/当日多条/追踪天数/新事件） */
  reasons?: string[];
}

export interface BriefingSection {
  tag: Tag;
  eventCount: number;
  newsCount: number;
  events: BriefingHighlight[];
}

export interface BriefingStats {
  newsCount: number;
  eventCount: number;
  newEventCount: number;
  updatedEventCount: number;
  critCount: number;
  countryCount: number;
}

export interface BriefingDTO {
  date: string;
  generatedAt: string;
  frozen: boolean;
  empty: boolean;
  stats: BriefingStats;
  signals: string[];
  highlights: BriefingHighlight[];
  sections: BriefingSection[];
  countries: CountryNewsCount[];
}

export interface BriefingDateOption {
  date: string;
  count: number;
}

export interface NewsStatisticsDTO {
  totalNews: number;
  activeNews: number;
  tagDistribution: Record<string, number>;
  severityDistribution: Record<string, number>;
  continentDistribution: Record<string, number>;
  topCountries: CountryNewsCount[];
}

export interface TrendPoint {
  date: string;
  totalCount: number;
  techCount: number;
  economyCount: number;
  energyCount: number;
  politicsCount: number;
  healthCount: number;
  defenseCount: number;
  disasterCount: number;
  justiceCount: number;
  sportsCount: number;
  entertainmentCount: number;
  generalCount: number;
}

export interface NewsTrendDTO {
  trendPoints: TrendPoint[];
}

export interface CountryCorrelationDTO {
  sourceCode: string;
  sourceNameCn: string;
  targetCode: string;
  targetNameCn: string;
  count: number;
}

export interface CreateNewsRequest {
  countryCode: string;
  title: string;
  timeDesc: string;
  tag: string;
  severity: string;
  sourceUrl?: string;
}

export interface UpdateNewsRequest {
  countryCode?: string;
  title?: string;
  timeDesc?: string;
  tag?: string;
  severity?: string;
  sourceUrl?: string;
}

export interface PagedNewsResponse {
  content: NewsItemDTO[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

// ==================
// 国家与地图相关
// ==================

export interface CountryDTO {
  code: string;
  nameCn: string;
  nameEn: string;
  continentCode: string;
  capitalCity?: string;
  population?: number;
  gdpBillions?: number;
  flagEmoji?: string;
  riskScore?: number;
  /** 全球聚合流（不是真实国家）：没有国旗/人口/GDP/风险分，详情卡按此隐藏国家属性 */
  global?: boolean;
}

export interface CountryRiskDTO {
  code: string;
  nameCn: string;
  nameEn: string;
  riskScore: number;
  newsCount: number;
  critCount: number;
  warnCount: number;
  continentCode: string;
}

export interface CountryLayerDTO {
  code: string;
  nameCn: string;
  population?: number;
  gdpBillions?: number;
  riskScore?: number;
}

export interface GeoJson {
  type: string;
  features: GeoJsonFeature[];
}

export interface GeoJsonFeature {
  type: string;
  properties: {
    name: string;
    cp?: [number, number];
  };
  geometry: {
    type: string;
    coordinates: unknown;
  };
}

export interface ContinentConfig {
  key: string;
  name: string;
  center: [number, number];
  zoom: number;
}

// ==================
// 文件上传
// ==================

export interface UploadResultDTO {
  success: boolean;
  message: string;
  fileUrl?: string;
  fileName?: string;
  fileSize?: number;
  contentType?: string;
}

// ==================
// 管理后台
// ==================

export interface AdminUserDTO {
  id: number;
  username: string;
  role: string;
  enabled: boolean;
  email?: string;
  phone?: string;
  address?: string;
  avatarUrl?: string;
  createdAt: string;
  updatedAt: string;
}

export interface UserStatsDTO {
  totalUsers: number;
  activeUsers: number;
  onlineUsers: number;
}

// ==================
// 系统相关
// ==================

// ==================
// 图表辅助类型
// ==================

export interface FontSizeRegion {
  name: string;
  label: { show: boolean; fontSize: number };
}

export interface CountryCenterMap {
  [countryName: string]: [number, number];
}

// ==================
// 关注订阅
// ==================

export type FollowType = 'COUNTRY' | 'TAG' | 'EVENT';

export interface FollowItem {
  id: number;
  type: FollowType;
  targetValue: string;
  label: string;
  newCount: number;
  newsIds: number[];
  createdAt: string;
  lastSeenAt: string;
}

// ==================
// 周报
// ==================

export interface WeeklyStats {
  newsCount: number;
  eventCount: number;
  newEventCount: number;
  critCount: number;
  warnCount: number;
  countryCount: number;
  prevNewsCount: number;
  prevCritCount: number;
}

export interface WeeklyDayPoint {
  date: string;
  count: number;
}

export interface WeeklyTagCount {
  tag: string;
  label: string;
  count: number;
}

export interface WeeklyTopEvent {
  eventId: number;
  /** 事件内最新报道的 news id（点击跳详情；eventId 是事件 id，不能当 newsId 用） */
  latestNewsId?: number | null;
  title: string;
  tag: string;
  severity: string;
  countryName: string;
  newsCount: number;
  days: number;
  lastSeen: string;
}

export interface WeeklyCountryCount {
  code: string;
  nameCn: string;
  count: number;
  prevCount: number;
}

export interface WeeklyData {
  weekStart: string;
  weekEnd: string;
  generatedAt: string;
  frozen: boolean;
  empty: boolean;
  stats: WeeklyStats;
  signals: string[];
  narrative?: string | null;   // LLM 综述（LLM 未配置时为 null，展示退回 signals）
  dailyTrend: WeeklyDayPoint[];
  tagDistribution: WeeklyTagCount[];
  topEvents: WeeklyTopEvent[];
  topCountries: WeeklyCountryCount[];
}
