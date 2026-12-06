import { lazy, Suspense } from 'react';
import { AppLayout } from '@/components/layout/AppLayout';
import { WorldMap } from '@/components/map/WorldMap';
import { NewsPanel } from '@/components/news/NewsPanel';
import { PlaybackControls } from '@/components/playback/PlaybackControls';

// 面板级代码分割：首次打开对应面板时才加载对应 chunk（首屏包体显著瘦身）
const AnalyticsPanel = lazy(() => import('@/components/analytics/AnalyticsPanel').then((m) => ({ default: m.AnalyticsPanel })));
const EventTreePanel = lazy(() => import('@/components/events/EventTreePanel').then((m) => ({ default: m.EventTreePanel })));
const BriefingPanel = lazy(() => import('@/components/briefing/BriefingPanel').then((m) => ({ default: m.BriefingPanel })));
const FollowsPanel = lazy(() => import('@/components/follows/FollowsPanel').then((m) => ({ default: m.FollowsPanel })));
const WeeklyPanel = lazy(() => import('@/components/weekly/WeeklyPanel').then((m) => ({ default: m.WeeklyPanel })));
const OverviewPanel = lazy(() => import('@/components/overview/OverviewPanel').then((m) => ({ default: m.OverviewPanel })));
const BookmarkCenter = lazy(() => import('@/components/bookmarks/BookmarkCenter').then((m) => ({ default: m.BookmarkCenter })));

export function DashboardPage() {
  return (
    <AppLayout>
      <WorldMap />
      <NewsPanel />
      {/* 面板打开前不渲染（各自内部有 isOpen 判断），Suspense fallback 用 null 避免闪烁 */}
      <Suspense fallback={null}>
        <AnalyticsPanel />
        <EventTreePanel />
        <BriefingPanel />
        <FollowsPanel />
        <WeeklyPanel />
        <OverviewPanel />
        <BookmarkCenter />
      </Suspense>
      <PlaybackControls />
    </AppLayout>
  );
}
