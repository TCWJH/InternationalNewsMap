import axios from 'axios';
import type {
  AuthStatus,
  CsrfResponse,
  LoginRequest,
  LoginResponse,
  RegisterRequest,
  PasswordlessLoginRequest,
  PasswordlessLoginResponse,
  SendVerifyCodeRequest,
  SendVerifyCodeResponse,
  UserProfileDTO,
  UpdateProfileRequest,
  ChangePasswordRequest,
} from '@/types';

const API_BASE = '/InternationalNewsMap/api';

const apiClient = axios.create({
  baseURL: API_BASE,
  timeout: 30000,
  withCredentials: true,
  headers: {
    'Content-Type': 'application/json',
  },
});

// 请求拦截器：注入 CSRF Token
apiClient.interceptors.request.use((config) => {
  const csrfToken = localStorage.getItem('csrfToken');
  if (csrfToken && ['post', 'put', 'delete'].includes(config.method?.toLowerCase() || '')) {
    config.headers['X-CSRF-TOKEN'] = csrfToken;
  }
  return config;
});

// 响应拦截器：统一错误处理
apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status;
    if (status === 401) {
      localStorage.removeItem('csrfToken');
      // 广播会话过期事件（App.tsx 监听后清缓存 + 重新校验状态），
      // 避免登出/过期后 UI 停留在「假登录」态。不能直接 import authStore，会循环依赖
      if (error.config?.url !== '/auth/status') {
        window.dispatchEvent(new Event('auth:expired'));
      }
    }
    return Promise.reject(error);
  }
);

// ==================
// 认证 API
// ==================

export const authApi = {
  getStatus: () => apiClient.get<AuthStatus>('/auth/status'),

  getCsrf: () => apiClient.get<CsrfResponse>('/auth/csrf'),

  login: (data: LoginRequest) => apiClient.post<LoginResponse>('/auth/login', data),

  register: (data: RegisterRequest) =>
    apiClient.post<{ success: boolean; message: string }>('/auth/register', data),

  sendVerifyCode: (data: SendVerifyCodeRequest) =>
    apiClient.post<SendVerifyCodeResponse>('/auth/send-verify-code', data),

  loginWithoutPassword: (data: PasswordlessLoginRequest) =>
    apiClient.post<PasswordlessLoginResponse>('/auth/login-without-password', data),

  getProfile: () => apiClient.get<UserProfileDTO>('/auth/profile'),

  updateProfile: (data: UpdateProfileRequest) =>
    apiClient.put<{ success: boolean; message: string; profile?: UserProfileDTO }>('/auth/profile', data),

  changePassword: (data: ChangePasswordRequest) =>
    apiClient.put<{ success: boolean; message: string }>('/auth/password', data),

  getOnline: () => apiClient.get<{ onlineCount: number; onlineSessions: number }>('/auth/online'),

  checkUsername: (username: string) =>
    apiClient.get<{ available: boolean; message: string }>('/auth/check-username', { params: { username } }),

  checkEmail: (email: string) =>
    apiClient.get<{ available: boolean; message: string }>('/auth/check-email', { params: { email } }),

  checkPhone: (phone: string) =>
    apiClient.get<{ available: boolean; message: string }>('/auth/check-phone', { params: { phone } }),
};

// ==================
// 验证码 API
// ==================

export const captchaApi = {
  getCaptcha: () =>
    apiClient.get<{ captchaKey: string; captchaImage: string }>('/auth/captcha'),
};

// ==================
// CSRF 工具
// ==================

export async function fetchAndSaveCsrf(): Promise<string> {
  const response = await authApi.getCsrf();
  const token = response.data.token;
  localStorage.setItem('csrfToken', token);
  return token;
}

export default apiClient;
