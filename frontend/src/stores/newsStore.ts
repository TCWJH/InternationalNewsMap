import { create } from 'zustand';
import type { Tag, Severity } from '@/types';

interface NewsState {
  activeTag: Tag;
  activeSeverity: Severity | 'ALL';
  bookmarkedIds: Set<number>;
  bookmarkFilterActive: boolean;
  /** 只看未读（配合 readStore 的本地已读状态） */
  unreadOnly: boolean;
  searchKeyword: string;
  playbackDate: string | null;

  setTag: (tag: Tag) => void;
  setSeverity: (severity: Severity | 'ALL') => void;
  toggleBookmark: (id: number) => void;
  setBookmarkFilter: (active: boolean) => void;
  toggleUnreadOnly: () => void;
  setSearch: (keyword: string) => void;
  setPlaybackDate: (date: string | null) => void;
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

export const useNewsStore = create<NewsState>((set, get) => ({
  activeTag: 'ALL',
  activeSeverity: 'ALL',
  bookmarkedIds: loadBookmarks(),
  bookmarkFilterActive: false,
  unreadOnly: false,
  searchKeyword: '',
  playbackDate: null,

  setTag: (tag) => set({ activeTag: tag }),

  setSeverity: (severity) => set({ activeSeverity: severity }),

  toggleBookmark: (id) => {
    const ids = new Set(get().bookmarkedIds);
    if (ids.has(id)) {
      ids.delete(id);
    } else {
      ids.add(id);
    }
    saveBookmarks(ids);
    set({ bookmarkedIds: ids });
  },

  setBookmarkFilter: (active) => set({ bookmarkFilterActive: active }),

  toggleUnreadOnly: () => set((s) => ({ unreadOnly: !s.unreadOnly })),

  setSearch: (keyword) => set({ searchKeyword: keyword }),

  setPlaybackDate: (date) => set({ playbackDate: date }),
}));
