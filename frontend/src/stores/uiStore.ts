import { create } from 'zustand';
import { useNewsStore } from './newsStore';
import { useReadStore } from './readStore';

type AnalyticsTab = 'overview' | 'trend' | 'correlation';

/** 分类/区域/态势新闻总览覆盖层：mode tag=新闻分类，region=区域视角，sev=态势等级 */
export interface OverviewTarget {
  mode: 'tag' | 'region' | 'sev';
  key: string;
}

interface UiState {
  isNewsPanelOpen: boolean;
  isAnalyticsOpen: boolean;
  isEventPanelOpen: boolean;
  isBriefingOpen: boolean;
  isFollowsOpen: boolean;
  isWeeklyOpen: boolean;
  isBookmarkCenterOpen: boolean;
  isSettingsOpen: boolean;
  /** 随笔面板（终端功能）：文档列表 + 可拖拽缩放的写作弹窗 */
  isNotesOpen: boolean;
  analyticsTab: AnalyticsTab;
  isSearchOpen: boolean;
  isLoginOpen: boolean;
  isNewsDetailOpen: boolean;
  newsDetailId: number | null;
  /** 详情 ←→ 导航队列：按打开来源（覆盖层/新闻列表）的显示顺序切换；null = 退回全量列表 */
  newsQueue: number[] | null;
  isPlaybackActive: boolean;
  isLoadingScreenVisible: boolean;
  overview: OverviewTarget | null;

  openOverview: (target: OverviewTarget) => void;
  closeOverview: () => void;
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
  toggleBookmarkCenter: () => void;
  closeBookmarkCenter: () => void;
  toggleSettings: () => void;
  closeSettings: () => void;
  toggleNotes: () => void;
  closeNotes: () => void;
  setAnalyticsTab: (tab: AnalyticsTab) => void;
  openSearch: () => void;
  closeSearch: () => void;
  openLogin: () => void;
  closeLogin: () => void;
  openNewsDetail: (id: number, queue?: number[]) => void;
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
  isBookmarkCenterOpen: false,
  isSettingsOpen: false, isNotesOpen: false,
  analyticsTab: 'overview',
  isSearchOpen: false,
  isLoginOpen: false,
  isNewsDetailOpen: false,
  newsDetailId: null,
  newsQueue: null,
  isPlaybackActive: false,
  isLoadingScreenVisible: true,
  overview: null,

  // 分类/区域总览：覆盖层形式。全站覆盖层互斥——打开时收起所有其它面板，
  // 避免两层覆盖层叠在同一 z-index 上互相遮挡（表现为点击"没反应"）
  openOverview: (target) => {
    set({
      overview: target,
      isNewsPanelOpen: false,
      isAnalyticsOpen: false,
      isEventPanelOpen: false,
      isBriefingOpen: false,
      isFollowsOpen: false,
      isWeeklyOpen: false, isBookmarkCenterOpen: false, isSettingsOpen: false, isNotesOpen: false,
    });
  },
  closeOverview: () => set({ overview: null }),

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
      isWeeklyOpen: false, isBookmarkCenterOpen: false, isSettingsOpen: false, isNotesOpen: false,
      overview: null,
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
      set({ isAnalyticsOpen: true, isEventPanelOpen: false, isBriefingOpen: false, isFollowsOpen: false, isWeeklyOpen: false, isBookmarkCenterOpen: false, isSettingsOpen: false, isNotesOpen: false, analyticsTab: 'overview', overview: null });
    }
  },

  closeAnalytics: () => set({ isAnalyticsOpen: false }),

  toggleEventPanel: () => {
    const isOpen = get().isEventPanelOpen;
    if (isOpen) {
      set({ isEventPanelOpen: false });
    } else {
      set({ isEventPanelOpen: true, isAnalyticsOpen: false, isNewsPanelOpen: false, isBriefingOpen: false, isFollowsOpen: false, isWeeklyOpen: false, isBookmarkCenterOpen: false, isSettingsOpen: false, isNotesOpen: false, overview: null });
    }
  },

  // 幂等打开：跳转类入口（关注列表「查看动态」等）应打开而非翻转
  openEventPanel: () => {
    if (get().isEventPanelOpen) return;
    set({ isEventPanelOpen: true, isAnalyticsOpen: false, isNewsPanelOpen: false, isBriefingOpen: false, isFollowsOpen: false, isWeeklyOpen: false, isBookmarkCenterOpen: false, isSettingsOpen: false, isNotesOpen: false, overview: null });
  },

  closeEventPanel: () => set({ isEventPanelOpen: false }),

  toggleBriefing: () => {
    if (get().isBriefingOpen) {
      set({ isBriefingOpen: false });
    } else {
      // 简报是全天候视图，打开时收起其它侧栏，避免地图被挤成一条缝
      set({ isBriefingOpen: true, isAnalyticsOpen: false, isEventPanelOpen: false, isNewsPanelOpen: false, isFollowsOpen: false, isWeeklyOpen: false, isBookmarkCenterOpen: false, isSettingsOpen: false, isNotesOpen: false, overview: null });
    }
  },

  closeBriefing: () => set({ isBriefingOpen: false }),

  toggleFollows: () => {
    if (get().isFollowsOpen) {
      set({ isFollowsOpen: false });
    } else {
      set({ isFollowsOpen: true, isAnalyticsOpen: false, isEventPanelOpen: false, isNewsPanelOpen: false, isBriefingOpen: false, isWeeklyOpen: false, isBookmarkCenterOpen: false, isSettingsOpen: false, isNotesOpen: false, overview: null });
    }
  },

  closeFollows: () => set({ isFollowsOpen: false }),

  toggleWeekly: () => {
    if (get().isWeeklyOpen) {
      set({ isWeeklyOpen: false });
    } else {
      set({ isWeeklyOpen: true, isAnalyticsOpen: false, isEventPanelOpen: false, isNewsPanelOpen: false, isBriefingOpen: false, isFollowsOpen: false, isSettingsOpen: false, isNotesOpen: false, overview: null });
    }
  },

  closeWeekly: () => set({ isWeeklyOpen: false }),

  toggleBookmarkCenter: () => {
    if (get().isBookmarkCenterOpen) {
      set({ isBookmarkCenterOpen: false });
    } else {
      // 与其余面板互斥：收藏中心是覆盖层，打开时收起所有侧栏面板
      set({
        isBookmarkCenterOpen: true,
        isNewsPanelOpen: false,
        isAnalyticsOpen: false,
        isEventPanelOpen: false,
        isBriefingOpen: false,
        isFollowsOpen: false,
        isWeeklyOpen: false,
        isSettingsOpen: false, isNotesOpen: false,
        overview: null,
      });
    }
  },
  closeBookmarkCenter: () => set({ isBookmarkCenterOpen: false }),

  toggleSettings: () => {
    if (get().isSettingsOpen) {
      set({ isSettingsOpen: false });
    } else {
      // 设置覆盖层与其余面板互斥
      set({
        isSettingsOpen: true,
        isNewsPanelOpen: false,
        isAnalyticsOpen: false,
        isEventPanelOpen: false,
        isBriefingOpen: false,
        isFollowsOpen: false,
        isWeeklyOpen: false,
        isBookmarkCenterOpen: false,
        overview: null,
      });
    }
  },
  closeSettings: () => set({ isSettingsOpen: false }),

  // 随笔面板：与其余面板互斥（编辑弹窗是面板内部状态，不影响互斥链）
  toggleNotes: () => {
    if (get().isNotesOpen) {
      set({ isNotesOpen: false });
    } else {
      set({
        isNotesOpen: true,
        isNewsPanelOpen: false,
        isAnalyticsOpen: false,
        isEventPanelOpen: false,
        isBriefingOpen: false,
        isFollowsOpen: false,
        isWeeklyOpen: false,
        isBookmarkCenterOpen: false,
        isSettingsOpen: false,
        overview: null,
      });
    }
  },
  closeNotes: () => set({ isNotesOpen: false }),

  setAnalyticsTab: (tab) => set({ analyticsTab: tab }),

  openSearch: () => set({ isSearchOpen: true }),
  closeSearch: () => set({ isSearchOpen: false }),

  openLogin: () => set({ isLoginOpen: true }),
  closeLogin: () => set({ isLoginOpen: false }),

  openNewsDetail: (id, queue) => {
    // 打开详情即视为已读（已读状态存在浏览器本地，见 readStore）
    useReadStore.getState().markRead(id);
    // 记录来源列表顺序（覆盖层/新闻面板传入），← → 导航按该顺序切换
    set((s) => ({ isNewsDetailOpen: true, newsDetailId: id, newsQueue: queue ?? s.newsQueue }));
  },
  closeNewsDetail: () => set({ isNewsDetailOpen: false, newsDetailId: null, newsQueue: null }),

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
