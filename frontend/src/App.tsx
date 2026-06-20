import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { useEffect } from 'react';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import { useSSE } from '@/hooks/useSSE';
import { DashboardPage } from '@/pages/DashboardPage';
import { AdminPage } from '@/pages/AdminPage';
import { ProfilePage } from '@/pages/ProfilePage';
import { LoginOverlay } from '@/components/auth/LoginOverlay';
import { SearchOverlay } from '@/components/common/SearchOverlay';
import { NewsDetail } from '@/components/news/NewsDetail';
import { LoadingScreen } from '@/components/common/LoadingScreen';
import '@/styles/global.css';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      refetchOnWindowFocus: false,
      retry: 1,
    },
  },
});

function ProtectedRoute({ children, requireAdmin = false }: { children: React.ReactNode; requireAdmin?: boolean }) {
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const role = useAuthStore((s) => s.role);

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