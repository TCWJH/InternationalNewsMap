import { useMapStore } from '@/stores/mapStore';
import { useNewsStore } from '@/stores/newsStore';
import { useUiStore } from '@/stores/uiStore';
import { useAllNews } from '@/hooks/useNewsData';
import { continents } from '@/data/continents';
import styles from './Sidebar.module.css';

export function Sidebar() {
  const activeTag = useNewsStore((s) => s.activeTag);
  const setTag = useNewsStore((s) => s.setTag);
  const activeSeverity = useNewsStore((s) => s.activeSeverity);
  const setSeverity = useNewsStore((s) => s.setSeverity);
  const isGlobalView = useMapStore((s) => s.isGlobalView);
  const setViewport = useMapStore((s) => s.setViewport);
  const resetToGlobal = useMapStore((s) => s.resetToGlobal);
  const { data: newsMap } = useAllNews();
  const isAnalyticsOpen = useUiStore((s) => s.isAnalyticsOpen);
  const toggleAnalytics = useUiStore((s) => s.toggleAnalytics);

  // 计算各标签计数
  const counts = { ALL: 0, TECH: 0, ECONOMY: 0, ENERGY: 0 };
  const sevCounts = { CRIT: 0, WARN: 0, STBL: 0 };
  if (newsMap) {
    Object.values(newsMap).forEach((items) => {
      items.forEach((item) => {
        counts.ALL++;
        if (counts[item.tag as keyof typeof counts] !== undefined) {
          counts[item.tag as keyof typeof counts]++;
        }
        if (sevCounts[item.severity as keyof typeof sevCounts] !== undefined) {
          sevCounts[item.severity as keyof typeof sevCounts]++;
        }
      });
    });
  }

  return (
    <aside className={styles.sidebar}>
      {/* 分类过滤器 */}
      {([
        { key: 'ALL' as const, label: '全部' },
        { key: 'TECH' as const, label: '科技' },
        { key: 'ECONOMY' as const, label: '经济' },
        { key: 'ENERGY' as const, label: '能源' },
      ]).map(({ key, label }) => (
        <button
          key={key}
          className={`${styles.filterBtn} ${activeTag === key ? styles.active : ''}`}
          onClick={() => setTag(key)}
          title={label}
        >
          {label}
          {counts[key] > 0 && <span className={styles.badge}>{counts[key]}</span>}
        </button>
      ))}

      <div className={styles.divider} />

      {/* 严重度标签 */}
      {([
        { key: 'CRIT' as const, label: '危急' },
        { key: 'WARN' as const, label: '警告' },
        { key: 'STBL' as const, label: '稳定' },
      ]).map(({ key, label }) => (
        <button
          key={key}
          className={`${styles.severityBtn} ${
            key === 'CRIT' ? styles.severityCrit :
            key === 'WARN' ? styles.severityWarn : styles.severityStbl
          } ${activeSeverity === key ? styles.active : ''}`}
          onClick={() => setSeverity(activeSeverity === key ? 'ALL' : key)}
          title={label}
        >
          {label}
        </button>
      ))}

      <div className={styles.divider} />

      {/* 视口切换 */}
      {Object.entries(continents).map(([key, conf]) => (
        <button
          key={key}
          className={styles.viewportBtn}
          onClick={() => setViewport(conf)}
          title={conf.name}
        >
          {conf.name.length > 2 ? conf.name.slice(0, 2) : conf.name}
        </button>
      ))}

      {/* 重置按钮 */}
      <button
        className={styles.resetBtn}
        onClick={resetToGlobal}
        title={isGlobalView ? 'RESET' : 'BACK'}
      >
        {isGlobalView ? '◉' : '←'}
      </button>

      <div className={styles.divider} />

      {/* 分析面板按钮 */}
      <button
        className={`${styles.filterBtn} ${isAnalyticsOpen ? styles.active : ''}`}
        onClick={toggleAnalytics}
        title="ANALYTICS"
      >
        ANALYTICS
      </button>
    </aside>
  );
}
