import { create } from 'zustand';
import type { Tag, Severity } from '@/types';
import { bookmarkApi } from '@/api/bookmarks';
import { toast } from '@/stores/toastStore';
import { useAuthStore } from '@/stores/authStore';

interface NewsState {
  activeTag: Tag;
  activeSeverity: Severity | 'ALL';
  bookmarkedIds: Set<number>;
  bookmarkFilterActive: boolean;
  /** 只看未读（配合 readStore 的本地已读状态） */
  unreadOnly: boolean;
  searchKeyword: string;
  playbackDate: string | null;
  /** 收藏云同步是否完成过一次（避免登录瞬间重复拉取） */
  bookmarkSynced: boolean;

  setTag: (tag: Tag) => void;
  setSeverity: (severity: Severity | 'ALL') => void;
  toggleBookmark: (id: number) => void;
  /** 批量取消收藏：一次本地写入 + 一次反馈，云端逐条同步 */
  removeBookmarks: (ids: number[]) => void;
  setBookmarkFilter: (active: boolean) => void;
  toggleUnreadOnly: () => void;
  setSearch: (keyword: string) => void;
  setPlaybackDate: (date: string | null) => void;
  /** 登录后调用：拉取服务端收藏并与本地合并（本地优先，服务端补差集） */
  syncBookmarksFromCloud: () => Promise<void>;
}

function loadBookmarks(): Set<number> {
  try {
    const data = localStorage.getItem('news_bookmarks');
    if (data) return new Set(JSON.parse(data));
  } catch { /* ignore */ }
  return new Set();
}

function saveBookmarks(ids: Set<number>) {
  try {
    localStorage.setItem('news_bookmarks', JSON.stringify([...ids]));
  } catch { /* ignore */ }
}

/** 判断当前是否已登录（authStore 不依赖本 store，无循环） */
function isLoggedIn(): boolean {
  return useAuthStore.getState().isAuthenticated;
}

export const useNewsStore = create<NewsState>((set, get) => ({
  activeTag: 'ALL',
  activeSeverity: 'ALL',
  bookmarkedIds: loadBookmarks(),
  bookmarkFilterActive: false,
  unreadOnly: false,
  searchKeyword: '',
  playbackDate: null,
  bookmarkSynced: false,

  setTag: (tag) => set({ activeTag: tag }),

  setSeverity: (severity) => set({ activeSeverity: severity }),

  toggleBookmark: (id) => {
    const ids = new Set(get().bookmarkedIds);
    const adding = !ids.has(id);
    if (adding) {
      ids.add(id);
    } else {
      ids.delete(id);
    }
    saveBookmarks(ids);
    set({ bookmarkedIds: ids });

    // 操作反馈
    toast(adding ? '已收藏' : '已取消收藏');

    // 已登录 → 同步到服务端（fire-and-forget，失败静默，本地为准）
    if (isLoggedIn()) {
      const call = adding ? bookmarkApi.add(id) : bookmarkApi.remove(id);
      call.catch(() => toast(adding ? '收藏云端同步失败' : '取消云端同步失败', 'err'));
    }
  },

  removeBookmarks: (ids) => {
    if (ids.length === 0) return;
    const toRemove = new Set(ids);
    const next = new Set([...get().bookmarkedIds].filter((id) => !toRemove.has(id)));
    saveBookmarks(next);
    set({ bookmarkedIds: next });
    toast(`已取消 ${toRemove.size} 条收藏`);
    if (isLoggedIn()) {
      let failed = 0;
      toRemove.forEach((id) => {
        bookmarkApi.remove(id).catch(() => { failed++; });
      });
      // 云端删除是后台任务，延迟汇总一次失败提示（避免逐条 toast 刷屏）
      setTimeout(() => {
        if (failed > 0) toast(`${failed} 条收藏云端同步失败`, 'err');
      }, 1500);
    }
  },

  setBookmarkFilter: (active) => set({ bookmarkFilterActive: active }),

  toggleUnreadOnly: () => set((s) => ({ unreadOnly: !s.unreadOnly })),

  setSearch: (keyword) => set({ searchKeyword: keyword }),

  setPlaybackDate: (date) => set({ playbackDate: date }),

  syncBookmarksFromCloud: async () => {
    if (!isLoggedIn()) return;
    if (get().bookmarkSynced) return;
    try {
      const serverIds = await bookmarkApi.list();
      const merged = new Set(get().bookmarkedIds);
      // 本地收藏优先保留，服务端有而本地没有的补进来（换设备场景）
      serverIds.forEach((id) => merged.add(id));
      saveBookmarks(merged);
      set({ bookmarkedIds: merged, bookmarkSynced: true });
    } catch {
      // 服务端不可达时静默降级为纯本地
      set({ bookmarkSynced: true });
    }
  },
}));
