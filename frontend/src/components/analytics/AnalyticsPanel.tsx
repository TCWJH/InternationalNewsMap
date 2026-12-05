import { useUiStore } from '@/stores/uiStore';
import { useMapStore, type RiskMapMode } from '@/stores/mapStore';
import { OverviewTab } from './OverviewTab';
import { TrendTab } from './TrendTab';
import { CorrelationTab } from './CorrelationTab';
import styles from './AnalyticsPanel.module.css';

export function AnalyticsPanel() {
  const isOpen = useUiStore((s) => s.isAnalyticsOpen);
  const closeAnalytics = useUiStore((s) => s.closeAnalytics);
  const tab = useUiStore((s) => s.analyticsTab);
  const setTab = useUiStore((s) => s.setAnalyticsTab);
  const riskMapMode = useMapStore((s) => s.riskMapMode);
  const setRiskMapMode = useMapStore((s) => s.setRiskMapMode);

  const modes: { key: RiskMapMode; label: string }[] = [
    { key: 'heatmap', label: '风险' },
    { key: 'density', label: '密度' },
    { key: 'population', label: '人口' },
    { key: 'gdp', label: 'GDP' },
  ];

  return (
    <div className={`ovl ${isOpen ? 'ovl-open' : 'ovl-hidden'}`}>
      <div className="ovl-header">
        <span className="ovl-title">数据分析</span>
        <span className="ovl-sub">ANALYTICS</span>
        <span className="ovl-stamp">风险热力 / 密度 / 人口 / GDP 图层切换</span>
        <button className="ovl-close" onClick={closeAnalytics} title="关闭">✕</button>
      </div>

      <div className={styles.toolbar}>
        <div className={styles.tabs}>
          {([
            { key: 'overview' as const, label: '概览' },
            { key: 'trend' as const, label: '趋势' },
            { key: 'correlation' as const, label: '关联' },
          ]).map((t) => (
            <button
              key={t.key}
              className={`${styles.tab} ${tab === t.key ? styles.active : ''}`}
              onClick={() => setTab(t.key)}
            >
              {t.label}
            </button>
          ))}
        </div>
        <div className={styles.layerControls}>
          <span className={styles.layerLabel}>地图图层</span>
          {modes.map((m) => (
            <button
              key={m.key}
              className={`${styles.layerBtn} ${riskMapMode === m.key ? styles.active : ''}`}
              onClick={() => setRiskMapMode(m.key)}
            >
              {m.label}
            </button>
          ))}
        </div>
      </div>

      <div className={styles.content}>
        {tab === 'overview' && <OverviewTab />}
        {tab === 'trend' && <TrendTab />}
        {tab === 'correlation' && <CorrelationTab />}
      </div>
    </div>
  );
}