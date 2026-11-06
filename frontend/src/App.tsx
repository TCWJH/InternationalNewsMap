import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { QueryClientProvider } from '@tanstack/react-query';
import { useEffect } from 'react';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import { useSSE } from '@/hooks/useSSE';
import { queryClient } from '@/api/queryClient';
import { DashboardPage } from '@/pages/DashboardPage';
import { AdminPage } from '@/pages/AdminPage';
import { ProfilePage } from '@/pages/ProfilePage';
import { LoginOverlay } from '@/components/auth/LoginOverlay';
import { SearchOverlay } from '@/components/common/SearchOverlay';
import { NewsDetail } from '@/components/news/NewsDetail';
import { LoadingScreen } from '@/components/common/LoadingScreen';
import '@/styles/global.css';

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
  const openSearch = useUiStore((s) => s.openSearch);
  const closeSearch = useUiStore((s) => s.closeSearch);
  const closeLogin = useUiStore((s) => s.closeLogin);
  const closeNewsDetail = useUiStore((s) => s.closeNewsDetail);

  // 初始化认证状态和 CSRF
  useEffect(() => {
    checkStatus();
    loadCsrf();
  }, [checkStatus, loadCsrf]);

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
      // Escape 关闭所有覆盖层
      if (e.key === 'Escape') {
        closeSearch();
        closeLogin();
        closeNewsDetail();
      }
    };
    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [openSearch, closeSearch, closeLogin, closeNewsDetail]);

  return (
    <>
      <LoadingScreen />
      <Routes>
        <Route path="/" element={<DashboardPage />} />
        <Route path="/admin" element={<ProtectedRoute requireAdmin><AdminPage /></ProtectedRoute>} />
        <Route path="/profile" element={<ProtectedRoute><ProfilePage /></ProtectedRoute>} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
      <LoginOverlay />
      <SearchOverlay />
      <NewsDetail />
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