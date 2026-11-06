import { create } from 'zustand';
import { useNewsStore } from './newsStore';
import { useReadStore } from './readStore';

type AnalyticsTab = 'overview' | 'trend' | 'correlation';

interface UiState {
  isNewsPanelOpen: boolean;
  isAnalyticsOpen: boolean;
  isEventPanelOpen: boolean;
  isBriefingOpen: boolean;
  isFollowsOpen: boolean;
  isWeeklyOpen: boolean;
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
  toggleEventPanel: () => void;
  openEventPanel: () => void;
  closeEventPanel: () => void;
  toggleBriefing: () => void;
  closeBriefing: () => void;
  toggleFollows: () => void;
  closeFollows: () => void;
  toggleWeekly: () => void;
  closeWeekly: () => void;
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
  isEventPanelOpen: false,
  isBriefingOpen: false,
  isFollowsOpen: false,
  isWeeklyOpen: false,
  analyticsTab: 'overview',
  isSearchOpen: false,
  isLoginOpen: false,
  isNewsDetailOpen: false,
  newsDetailId: null,
  isPlaybackActive: false,
  isLoadingScreenVisible: true,

  openNewsPanel: () => {
    // 打开新闻面板时自动关闭"只看收藏/只看未读"过滤，确保显示当前选中国家/大洲的新闻
    // （「我的收藏」入口需要保留收藏过滤，请在调用本方法之后再 setBookmarkFilter(true)）
    const news = useNewsStore.getState();
    if (news.bookmarkFilterActive) news.setBookmarkFilter(false);
    if (news.unreadOnly) news.toggleUnreadOnly();
    // 右侧同时只保留一个面板：否则开着的分析/事件等面板会盖住 420px 的新面板，点击像丢了
    set({
      isNewsPanelOpen: true,
      isAnalyticsOpen: false,
      isEventPanelOpen: false,
      isBriefingOpen: false,
      isFollowsOpen: false,
      isWeeklyOpen: false,
    });
  },
  closeNewsPanel: () => {
    // 关闭面板时同步关闭收藏/未读过滤，避免下次打开时残留
    const news = useNewsStore.getState();
    if (news.bookmarkFilterActive) news.setBookmarkFilter(false);
    if (news.unreadOnly) news.toggleUnreadOnly();
    set({ isNewsPanelOpen: false });
  },

  toggleAnalytics: () => {
    const isOpen = get().isAnalyticsOpen;
    if (isOpen) {
      set({ isAnalyticsOpen: false });
    } else {
      // 右侧同时只保留一个面板
      set({ isAnalyticsOpen: true, isEventPanelOpen: false, isBriefingOpen: false, isFollowsOpen: false, isWeeklyOpen: false, analyticsTab: 'overview' });
    }
  },

  closeAnalytics: () => set({ isAnalyticsOpen: false }),

  toggleEventPanel: () => {
    const isOpen = get().isEventPanelOpen;
    if (isOpen) {
      set({ isEventPanelOpen: false });
    } else {
      set({ isEventPanelOpen: true, isAnalyticsOpen: false, isNewsPanelOpen: false, isBriefingOpen: false, isFollowsOpen: false, isWeeklyOpen: false });
    }
  },

  // 幂等打开：跳转类入口（关注列表「查看动态」等）应打开而非翻转
  openEventPanel: () => {
    if (get().isEventPanelOpen) return;
    set({ isEventPanelOpen: true, isAnalyticsOpen: false, isNewsPanelOpen: false, isBriefingOpen: false, isFollowsOpen: false, isWeeklyOpen: false });
  },

  closeEventPanel: () => set({ isEventPanelOpen: false }),

  toggleBriefing: () => {
    if (get().isBriefingOpen) {
      set({ isBriefingOpen: false });
    } else {
      // 简报是全天候视图，打开时收起其它侧栏，避免地图被挤成一条缝
      set({ isBriefingOpen: true, isAnalyticsOpen: false, isEventPanelOpen: false, isNewsPanelOpen: false, isFollowsOpen: false, isWeeklyOpen: false });
    }
  },

  closeBriefing: () => set({ isBriefingOpen: false }),

  toggleFollows: () => {
    if (get().isFollowsOpen) {
      set({ isFollowsOpen: false });
    } else {
      set({ isFollowsOpen: true, isAnalyticsOpen: false, isEventPanelOpen: false, isNewsPanelOpen: false, isBriefingOpen: false, isWeeklyOpen: false });
    }
  },

  closeFollows: () => set({ isFollowsOpen: false }),

  toggleWeekly: () => {
    if (get().isWeeklyOpen) {
      set({ isWeeklyOpen: false });
    } else {
      set({ isWeeklyOpen: true, isAnalyticsOpen: false, isEventPanelOpen: false, isNewsPanelOpen: false, isBriefingOpen: false, isFollowsOpen: false });
    }
  },

  closeWeekly: () => set({ isWeeklyOpen: false }),

  setAnalyticsTab: (tab) => set({ analyticsTab: tab }),

  openSearch: () => set({ isSearchOpen: true }),
  closeSearch: () => set({ isSearchOpen: false }),

  openLogin: () => set({ isLoginOpen: true }),
  closeLogin: () => set({ isLoginOpen: false }),

  openNewsDetail: (id) => {
    // 打开详情即视为已读（已读状态存在浏览器本地，见 readStore）
    useReadStore.getState().markRead(id);
    set({ isNewsDetailOpen: true, newsDetailId: id });
  },
  closeNewsDetail: () => set({ isNewsDetailOpen: false, newsDetailId: null }),

  togglePlayback: () => set((s) => {
    if (s.isPlaybackActive) {
      // 退出回放必须清掉历史日期，否则 useAllNews 的 queryKey 残留，
      // 地图/侧栏计数/新闻面板会永久停留在历史快照（任何关闭途径都要清理）
      useNewsStore.getState().setPlaybackDate(null);
      return { isPlaybackActive: false };
    }
    return { isPlaybackActive: true };
  }),

  hideLoadingScreen: () => set({ isLoadingScreenVisible: false }),
}));
