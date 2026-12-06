import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { QueryClientProvider } from '@tanstack/react-query';
import { useEffect, lazy, Suspense } from 'react';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import { useNewsStore } from '@/stores/newsStore';
import { useSSE } from '@/hooks/useSSE';
import { queryClient } from '@/api/queryClient';
import { LoginOverlay } from '@/components/auth/LoginOverlay';
import { SearchOverlay } from '@/components/common/SearchOverlay';
import { NewsDetail } from '@/components/news/NewsDetail';
import { Toast } from '@/components/common/Toast';
import { LoadingScreen } from '@/components/common/LoadingScreen';
import '@/styles/global.css';

// 路由级/面板级代码分割：低频页面与管理后台不进首屏包体
// DashboardPage 也懒加载：开屏期间不加载 echarts/地图等重模块，避免阻塞开屏动画主线程。
const DashboardPage = lazy(() => import('@/pages/DashboardPage').then((m) => ({ default: m.DashboardPage })));
const AdminPage = lazy(() => import('@/pages/admin/AdminPage').then((m) => ({ default: m.AdminPage })));
const ProfilePage = lazy(() => import('@/pages/ProfilePage').then((m) => ({ default: m.ProfilePage })));
const SettingsOverlay = lazy(() => import('@/components/layout/SettingsOverlay').then((m) => ({ default: m.SettingsOverlay })));
const NotesPanel = lazy(() => import('@/components/notes/NotesPanel').then((m) => ({ default: m.NotesPanel })));
const NoteEditor = lazy(() => import('@/components/notes/NoteEditor').then((m) => ({ default: m.NoteEditor })));

function ProtectedRoute({ children, requireAdmin = false }: { children: React.ReactNode; requireAdmin?: boolean }) {
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const role = useAuthStore((s) => s.role);
  // 会话恢复是异步的：初始化完成前不做重定向，否则刷新 /admin 会被踢回首页
  const initialized = useAuthStore((s) => s.initialized);

  if (!initialized) {
    return null; // 等待 checkStatus 完成（页面很短，无需骨架屏）
  }
  if (!isAuthenticated) {
    return <Navigate to="/" replace />;
  }
  if (requireAdmin && role !== 'ADMIN') {
    return <Navigate to="/" replace />;
  }
  return <>{children}</>;
}

function AppContent() {
  const checkStatus = useAuthStore((s) => s.checkStatus);
  const loadCsrf = useAuthStore((s) => s.loadCsrf);
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const openSearch = useUiStore((s) => s.openSearch);
  // 开屏期间不挂载主界面：WorldMap/echarts(600KB+) 与多面板初始化会抢占主线程，
  // 导致开屏进度条定时器回调积压、冻结后突跳（卡顿根因）。开屏结束后再挂载，动画流畅独占主线程。
  const splashVisible = useUiStore((s) => s.isLoadingScreenVisible);

  // 初始化认证状态和 CSRF
  useEffect(() => {
    checkStatus();
    loadCsrf();
  }, [checkStatus, loadCsrf]);

  // 登录态变化 → 收藏云同步（登录后拉取合并；登出后重置标记，下次登录重新同步）
  useEffect(() => {
    if (isAuthenticated) {
      useNewsStore.getState().syncBookmarksFromCloud();
    } else {
      useNewsStore.setState({ bookmarkSynced: false });
    }
  }, [isAuthenticated]);

  // 会话过期（任意接口 401）：清 React Query 缓存并重新校验状态，
  // 避免 UI 停留在「假登录」态（头像/管理入口还在，但所有请求都失败）
  useEffect(() => {
    const onExpired = () => {
      queryClient.clear();
      checkStatus();
    };
    window.addEventListener('auth:expired', onExpired);
    return () => window.removeEventListener('auth:expired', onExpired);
  }, [checkStatus]);

  // SSE 实时推送
  useSSE();

  // 全局键盘快捷键
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      // Ctrl+K 或 / 打开搜索
      if ((e.ctrlKey && e.key === 'k') || (e.key === '/' && !(e.target instanceof HTMLInputElement || e.target instanceof HTMLTextAreaElement))) {
        e.preventDefault();
        openSearch();
      }
      // Escape 分层关闭：只关最顶层（详情→覆盖层→面板→主界面），不再一键全关
      if (e.key === 'Escape') {
        e.preventDefault();
        const ui = useUiStore.getState();
        if (ui.isLoginOpen) {
          ui.closeLogin();
        } else if (ui.isSearchOpen) {
          ui.closeSearch();
        } else if (ui.isNewsDetailOpen) {
          ui.closeNewsDetail();
        } else if (ui.isSettingsOpen) {
          ui.closeSettings();
        } else if (ui.overview) {
          ui.closeOverview();
        } else if (ui.isBookmarkCenterOpen) {
          ui.closeBookmarkCenter();
        } else if (ui.isBriefingOpen) {
          ui.closeBriefing();
        } else if (ui.isWeeklyOpen) {
          ui.closeWeekly();
        } else if (ui.isAnalyticsOpen) {
          ui.closeAnalytics();
        } else if (ui.isEventPanelOpen) {
          ui.closeEventPanel();
        } else if (ui.isFollowsOpen) {
          ui.closeFollows();
        } else if (ui.isNotesOpen) {
          ui.closeNotes();
        } else if (ui.isNewsPanelOpen) {
          ui.closeNewsPanel();
        }
      }
    };
    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [openSearch]);

  return (
    <>
      <LoadingScreen />
      <Routes>
        <Route
          path="/"
          element={splashVisible ? null : (
            <Suspense fallback={null}>
              <DashboardPage />
            </Suspense>
          )}
        />
        <Route
          path="/admin"
          element={
            <ProtectedRoute requireAdmin>
              <Suspense fallback={null}>
                <AdminPage />
              </Suspense>
            </ProtectedRoute>
          }
        />
        <Route
          path="/profile"
          element={
            <ProtectedRoute>
              <Suspense fallback={null}>
                <ProfilePage />
              </Suspense>
            </ProtectedRoute>
          }
        />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
      <LoginOverlay />
      <SearchOverlay />
      <NewsDetail />
      {splashVisible ? null : (
        <Suspense fallback={null}>
          <SettingsOverlay />
        </Suspense>
      )}
      {splashVisible ? null : (
        <Suspense fallback={null}>
          <NotesPanel />
        </Suspense>
      )}
      {/* 随笔写作弹窗：全局独立层，浏览新闻/切换面板时保持开启（内部自管开关状态） */}
      {splashVisible ? null : (
        <Suspense fallback={null}>
          <NoteEditor />
        </Suspense>
      )}
      <Toast />
    </>
  );
}

export default function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter basename="/InternationalNewsMap">
        <AppContent />
      </BrowserRouter>
    </QueryClientProvider>
  );
}
