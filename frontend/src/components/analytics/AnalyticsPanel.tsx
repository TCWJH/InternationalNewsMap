import { useUiStore } from '@/stores/uiStore';
import { useMapStore, type RiskMapMode } from '@/stores/mapStore';
import { useT } from '@/i18n';
import { OverviewTab } from './OverviewTab';
import { TrendTab } from './TrendTab';
import { CorrelationTab } from './CorrelationTab';
import styles from './AnalyticsPanel.module.css';

export function AnalyticsPanel() {
  const t = useT();
  const isOpen = useUiStore((s) => s.isAnalyticsOpen);
  const closeAnalytics = useUiStore((s) => s.closeAnalytics);
  const tab = useUiStore((s) => s.analyticsTab);
  const setTab = useUiStore((s) => s.setAnalyticsTab);
  const riskMapMode = useMapStore((s) => s.riskMapMode);
  const setRiskMapMode = useMapStore((s) => s.setRiskMapMode);

  const modes: { key: RiskMapMode; label: string }[] = [
    { key: 'heatmap', label: t('anaModeRisk') },
    { key: 'density', label: t('anaModeDensity') },
    { key: 'population', label: t('anaModePopulation') },
    { key: 'gdp', label: 'GDP' },
  ];

  return (
    <div className={`ovl ${isOpen ? 'ovl-open' : 'ovl-hidden'}`}>
      <div className="ovl-header">
        <span className="ovl-title">{t('fnAnalytics')}</span>
        <span className="ovl-sub">ANALYTICS</span>
        <span className="ovl-stamp">{t('anaStamp')}</span>
        <button className="ovl-close" onClick={closeAnalytics} title={t('close')}>✕</button>
      </div>

      <div className={styles.toolbar}>
        <div className={styles.tabs}>
          {([
            { key: 'overview' as const, label: t('anaTabOverview') },
            { key: 'trend' as const, label: t('anaTabTrend') },
            { key: 'correlation' as const, label: t('anaTabCorrelation') },
          ]).map((tb) => (
            <button
              key={tb.key}
              className={`${styles.tab} ${tab === tb.key ? styles.active : ''}`}
              onClick={() => setTab(tb.key)}
            >
              {tb.label}
            </button>
          ))}
        </div>
        <div className={styles.layerControls}>
          <span className={styles.layerLabel}>{t('anaMapLayer')}</span>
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