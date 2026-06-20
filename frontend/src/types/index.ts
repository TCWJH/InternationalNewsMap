// ==================
// 通用类型
// ==================

export interface ApiResponse<T = unknown> {
  success: boolean;
  message?: string;
  data?: T;
}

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

export interface CaptchaResponse {
  captchaKey: string;
  captchaImage: string; // base64
}

// ==================
// 新闻相关
// ==================

export type Tag = 'ALL' | 'TECH' | 'ECONOMY' | 'ENERGY';
export type Severity = 'CRIT' | 'WARN' | 'STBL';

export interface NewsItemDTO {
  id: number;
  title: string;
  time: string;
  tag: Tag;
  severity: Severity;
  countryCode: string;
  sourceUrl?: string;
  isActive: boolean;
  publishedAt?: string;
}

export interface CountryNewsCount {
  code: string;
  nameCn: string;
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

export interface ContinentDTO {
  code: string;
  nameCn: string;
  nameEn: string;
  centerLng: number;
  centerLat: number;
  zoomLevel: number;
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

export interface OnlineUsersDTO {
  onlineCount: number;
  onlineSessions: number;
}

export interface AreaData {
  [province: string]: string[];
}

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
