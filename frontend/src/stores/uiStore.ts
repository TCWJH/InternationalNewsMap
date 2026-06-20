import { create } from 'zustand';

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

  openNewsPanel: () => set({ isNewsPanelOpen: true }),
  closeNewsPanel: () => set({ isNewsPanelOpen: false }),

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
