import { AppLayout } from '@/components/layout/AppLayout';
import { WorldMap } from '@/components/map/WorldMap';
import { NewsPanel } from '@/components/news/NewsPanel';
import { AnalyticsPanel } from '@/components/analytics/AnalyticsPanel';
import { PlaybackControls } from '@/components/playback/PlaybackControls';

export function DashboardPage() {
  return (
    <AppLayout>
      <WorldMap />
      <NewsPanel />
      <AnalyticsPanel />
      <PlaybackControls />
    </AppLayout>
  );
}