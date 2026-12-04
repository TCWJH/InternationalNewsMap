import apiClient from './client';
import type {
  NewsItemDTO,
  CreateNewsRequest,
  UpdateNewsRequest,
  AdminUserDTO,
  UserStatsDTO,
  PagedNewsResponse,
} from '@/types';

export const adminApi = {
  // 新闻管理
  getPagedNews: (page = 0, size = 20) =>
    apiClient.get<PagedNewsResponse>('/admin/news/paged', { params: { page, size } }),

  createNews: (data: CreateNewsRequest) => apiClient.post<NewsItemDTO>('/admin/news', data),

  updateNews: (id: number, data: UpdateNewsRequest) =>
    apiClient.put<NewsItemDTO>(`/admin/news/${id}`, data),

  deleteNews: (id: number) => apiClient.delete(`/admin/news/${id}`),

  // 用户管理
  getUsers: () => apiClient.get<AdminUserDTO[]>('/admin/users'),

  updateUser: (id: number, data: Partial<AdminUserDTO>) =>
    apiClient.put<AdminUserDTO>(`/admin/users/${id}`, data),

  resetPassword: (id: number, newPassword: string) =>
    apiClient.put(`/admin/users/${id}/password`, { newPassword }),

  getUserStats: () => apiClient.get<UserStatsDTO>('/admin/users/stats'),

  // 聚类质检：随机抽活跃事件，含成员标题与归并得分
  getClusterAudit: (limit = 8) =>
    apiClient.get<ClusterAuditEvent[]>('/admin/cluster/audit', { params: { limit } }),

  // 采集健康度：最近采集轮明细 + 各源统计 + 熔断状态
  getFetchHealth: () => apiClient.get<FetchHealthData>('/admin/health/fetch'),

  // 采集趋势（fetch_round 落库聚合，跨重启可查）
  getFetchTrend: (days: number = 7) =>
    apiClient.get<FetchTrendDay[]>('/admin/health/history', { params: { days } }),

  // 跨事件对齐（P1 只读）：扫描跨国家视角事件，产出合并建议，不写库
  getAlignmentSuggestions: (params: { days?: number; threshold?: number; refresh?: boolean } = {}) =>
    apiClient.get<AlignmentReport>('/admin/alignment/suggestions', { params }),
};

export interface FetchHealthRound {
  startAt: number;
  durationMs: number;
  mediaNew: number;
  gdeltNew: number;
  countryNew: number;
  totalNew: number;
  countryOk: number;
  countryFailed: number;
  gdeltBlocked: boolean;
  gdeltBlockedUntil: string | null;
  proxyCooldown: boolean;
  proxyCooldownUntil: string | null;
}

export interface FetchHealthSourceStat {
  successCount: number;
  failCount: number;
  lastSuccessAt: string | null;
  lastFailAt: string | null;
  lastFailStatus: number | null;
}

export interface FetchHealthData {
  status: {
    roundInProgress: boolean;
    gdeltBlocked: boolean;
    gdeltBlockedUntil: string | null;
    proxyCooldown: boolean;
    proxyCooldownUntil: string | null;
    llmAvailable: boolean;
    llmCallsToday: number;
    llmNote: string | null;
  };
  rounds: FetchHealthRound[];
  sources: Record<string, FetchHealthSourceStat>;
}

export interface FetchTrendDay {
  date: string;
  total: number;
  media: number;
  gdelt: number;
  country: number;
  countryOk: number;
  countryFailed: number;
}

export interface ClusterAuditMember {
  title: string;
  publishedAt: string;
  severity: string;
  score: number;
}

export interface ClusterAuditEvent {
  eventId: number;
  title: string;
  latestTitle: string;
  tag: string;
  newsCount: number;
  keywordCount: number;
  members: ClusterAuditMember[];
}

// ===== 跨事件对齐（P1 只读扫描） =====

export interface AlignmentSuggestion {
  viewAId: number;
  viewATitle: string;
  viewACountry: string | null;
  viewASubject: string | null;
  viewASubjectBasis: string;
  viewBId: number;
  viewBTitle: string;
  viewBCountry: string | null;
  viewBSubject: string | null;
  viewBSubjectBasis: string;
  score: number;
  sharedAnchors: string[];
  verdict: 'HIGH' | 'FUZZY';
}

export interface AlignmentReport {
  scannedAt: string;
  days: number;
  threshold: number;
  scannedEvents: number;
  skippedNoVector: number;
  crossCountryPairs: number;
  passedVector: number;
  highCount: number;
  fuzzyCount: number;
  truncated: boolean;
  suggestions: AlignmentSuggestion[];
}
