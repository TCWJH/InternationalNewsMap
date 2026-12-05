import { create } from 'zustand';

/**
 * 全局 Toast 通知：右下角终端风播报条，3 秒自动消失。
 * 任何模块 import toastStore 后调用 toast() 即可，无需挂载依赖。
 */

export interface ToastItem {
  id: number;
  /** ok=黄（普通） | err=红（失败） */
  kind: 'ok' | 'err';
  message: string;
}

interface ToastState {
  toasts: ToastItem[];
  push: (message: string, kind?: 'ok' | 'err') => void;
  remove: (id: number) => void;
}

let seq = 0;

export const useToastStore = create<ToastState>((set, get) => ({
  toasts: [],
  push: (message, kind = 'ok') => {
    const id = ++seq;
    set({ toasts: [...get().toasts.slice(-3), { id, kind, message }] });
    // 自动消失
    setTimeout(() => get().remove(id), 3000);
  },
  remove: (id) => set({ toasts: get().toasts.filter((t) => t.id !== id) }),
}));

/** 便捷函数：toast('已收藏') / toast('保存失败', 'err') */
export const toast = (message: string, kind: 'ok' | 'err' = 'ok') =>
  useToastStore.getState().push(message, kind);
