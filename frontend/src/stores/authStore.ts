import { create } from 'zustand';
import type { UserProfileDTO } from '@/types';
import { authApi, fetchAndSaveCsrf } from '@/api/client';
import { queryClient } from '@/api/queryClient';
import axios from 'axios';

interface AuthState {
  isAuthenticated: boolean;
  username: string;
  role: string;
  profile: UserProfileDTO | null;
  csrfToken: string;
  loading: boolean;
  /** 会话状态是否已校验过（异步 checkStatus 完成前路由守卫不得重定向） */
  initialized: boolean;

  checkStatus: () => Promise<void>;
  loadCsrf: () => Promise<void>;
  login: (username: string, password: string, captchaKey: string, captchaCode: string, rememberMe?: boolean) => Promise<boolean>;
  logout: () => Promise<void>;
  register: (username: string, password: string, captchaKey: string, captchaCode: string, email?: string, phone?: string) => Promise<string | null>;
  fetchProfile: () => Promise<void>;
  updateProfile: (data: Partial<UserProfileDTO>) => Promise<boolean>;
}

export const useAuthStore = create<AuthState>((set, get) => ({
  isAuthenticated: false,
  username: '',
  role: '',
  profile: null,
  csrfToken: '',
  loading: false,
  initialized: false,

  checkStatus: async () => {
    try {
      const res = await authApi.getStatus();
      const data = res.data;
      set({
        isAuthenticated: data.authenticated,
        username: data.username || '',
        role: data.role || '',
      });
      // 如果已登录（通过 cookie 自动恢复会话），主动拉取 profile 以便显示头像
      if (data.authenticated) {
        await get().fetchProfile();
      }
    } catch {
      set({ isAuthenticated: false, username: '', role: '' });
    } finally {
      set({ initialized: true });
    }
  },

  loadCsrf: async () => {
    try {
      const token = await fetchAndSaveCsrf();
      set({ csrfToken: token });
    } catch {
      // 静默失败
    }
  },

  login: async (username, password, captchaKey, captchaCode, rememberMe) => {
    set({ loading: true });
    try {
      const res = await authApi.login({
        username,
        password,
        captchaKey,
        captchaCode,
        rememberMe,
      });
      const data = res.data;
      if (data.success) {
        await get().loadCsrf();
        await get().checkStatus();
        // checkStatus() 内部已会 fetchProfile，无需重复
        set({ loading: false });
        return true;
      }
      set({ loading: false });
      return false;
    } catch {
      set({ loading: false });
      return false;
    }
  },

  logout: async () => {
    try {
      const csrf = get().csrfToken || localStorage.getItem('csrfToken') || '';
      await axios.post('/InternationalNewsMap/api/auth/logout', null, {
        headers: { 'X-CSRF-TOKEN': csrf },
        withCredentials: true,
      });
    } catch {
      // 即使失败也清除本地状态
    }
    localStorage.removeItem('csrfToken');
    set({
      isAuthenticated: false,
      username: '',
      role: '',
      profile: null,
      csrfToken: '',
    });
    // 清掉 React Query 缓存：否则换账号登录后 30s 内会看到上一个用户的关注列表等私有数据
    queryClient.clear();
  },

  register: async (username, password, captchaKey, captchaCode, email, phone) => {
    set({ loading: true });
    try {
      const res = await authApi.register({ username, password, captchaKey, captchaCode, email, phone });
      set({ loading: false });
      return res.data.success ? null : res.data.message;
    } catch (err) {
      set({ loading: false });
      if (axios.isAxiosError(err) && err.response?.data?.message) {
        return err.response.data.message;
      }
      return '注册失败，请稍后重试';
    }
  },

  fetchProfile: async () => {
    try {
      const res = await authApi.getProfile();
      set({ profile: res.data });
    } catch {
      // 静默失败
    }
  },

  updateProfile: async (data) => {
    try {
      const res = await authApi.updateProfile(data);
      if (res.data.success) {
        await get().fetchProfile();
        return true;
      }
      return false;
    } catch {
      return false;
    }
  },
}));
