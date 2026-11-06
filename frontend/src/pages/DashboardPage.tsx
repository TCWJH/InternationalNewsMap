import { AppLayout } from '@/components/layout/AppLayout';
import { WorldMap } from '@/components/map/WorldMap';
import { NewsPanel } from '@/components/news/NewsPanel';
import { AnalyticsPanel } from '@/components/analytics/AnalyticsPanel';
import { PlaybackControls } from '@/components/playback/PlaybackControls';
import { EventTreePanel } from '@/components/events/EventTreePanel';
import { BriefingPanel } from '@/components/briefing/BriefingPanel';
import { FollowsPanel } from '@/components/follows/FollowsPanel';
import { WeeklyPanel } from '@/components/weekly/WeeklyPanel';

export function DashboardPage() {
  return (
    <AppLayout>
      <WorldMap />
      <NewsPanel />
      <AnalyticsPanel />
      <EventTreePanel />
      <BriefingPanel />
      <FollowsPanel />
      <WeeklyPanel />
      <PlaybackControls />
    </AppLayout>
  );
}