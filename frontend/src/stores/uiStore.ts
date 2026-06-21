import { create } from 'zustand';
import { useNewsStore } from './newsStore';

type AnalyticsTab = 'overview' | 'trend' | 'correlation';

interface UiState {
  isNewsPanelOpen: boolean;
  isAnalyticsOpen: boolean;
  analyticsTab: AnalyticsTab;
  isSearchOpen: boolean;
  isLoginOpen: boolean;
  isNewsDetailOpen: boolean;
  newsDetailId: number | null;
  isPlaybackActive: boolean;
  isLoadingScreenVisible: boolean;

  openNewsPanel: () => void;
  closeNewsPanel: () => void;
  toggleAnalytics: () => void;
  closeAnalytics: () => void;
  setAnalyticsTab: (tab: AnalyticsTab) => void;
  openSearch: () => void;
  closeSearch: () => void;
  openLogin: () => void;
  closeLogin: () => void;
  openNewsDetail: (id: number) => void;
  closeNewsDetail: () => void;
  togglePlayback: () => void;
  hideLoadingScreen: () => void;
}

export const useUiStore = create<UiState>((set, get) => ({
  isNewsPanelOpen: false,
  isAnalyticsOpen: false,
  analyticsTab: 'overview',
  isSearchOpen: false,
  isLoginOpen: false,
  isNewsDetailOpen: false,
  newsDetailId: null,
  isPlaybackActive: false,
  isLoadingScreenVisible: true,

  openNewsPanel: () => {
    // 打开新闻面板时自动关闭"只看收藏"过滤，确保显示当前选中国家/大洲的新闻
    useNewsStore.getState().setBookmarkFilter(false);
    set({ isNewsPanelOpen: true });
  },
  closeNewsPanel: () => {
    // 关闭面板时同步关闭收藏过滤，避免下次打开时残留
    useNewsStore.getState().setBookmarkFilter(false);
    set({ isNewsPanelOpen: false });
  },

  toggleAnalytics: () => {
    const isOpen = get().isAnalyticsOpen;
    if (isOpen) {
      set({ isAnalyticsOpen: false });
    } else {
      set({ isAnalyticsOpen: true, analyticsTab: 'overview' });
    }
  },

  closeAnalytics: () => set({ isAnalyticsOpen: false }),

  setAnalyticsTab: (tab) => set({ analyticsTab: tab }),

  openSearch: () => set({ isSearchOpen: true }),
  closeSearch: () => set({ isSearchOpen: false }),

  openLogin: () => set({ isLoginOpen: true }),
  closeLogin: () => set({ isLoginOpen: false }),

  openNewsDetail: (id) => set({ isNewsDetailOpen: true, newsDetailId: id }),
  closeNewsDetail: () => set({ isNewsDetailOpen: false, newsDetailId: null }),

  togglePlayback: () => set((s) => ({ isPlaybackActive: !s.isPlaybackActive })),

  hideLoadingScreen: () => set({ isLoadingScreenVisible: false }),
}));
