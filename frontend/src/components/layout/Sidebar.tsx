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
  const isEventPanelOpen = useUiStore((s) => s.isEventPanelOpen);
  const toggleEventPanel = useUiStore((s) => s.toggleEventPanel);
  const isBriefingOpen = useUiStore((s) => s.isBriefingOpen);
  const toggleBriefing = useUiStore((s) => s.toggleBriefing);
  const isFollowsOpen = useUiStore((s) => s.isFollowsOpen);
  const toggleFollows = useUiStore((s) => s.toggleFollows);
  const isWeeklyOpen = useUiStore((s) => s.isWeeklyOpen);
  const toggleWeekly = useUiStore((s) => s.toggleWeekly);

  // 计算各标签计数
  const counts: Record<string, number> = { ALL: 0, TECH: 0, ECONOMY: 0, ENERGY: 0, POLITICS: 0, HEALTH: 0, DEFENSE: 0, DISASTER: 0, JUSTICE: 0, SPORTS: 0, ENTERTAINMENT: 0, GENERAL: 0 };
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
        { key: 'POLITICS' as const, label: '政治' },
        { key: 'HEALTH' as const, label: '卫生' },
        { key: 'DEFENSE' as const, label: '防务' },
        { key: 'DISASTER' as const, label: '灾害' },
        { key: 'JUSTICE' as const, label: '司法' },
        { key: 'SPORTS' as const, label: '体育' },
        { key: 'ENTERTAINMENT' as const, label: '娱乐' },
        { key: 'GENERAL' as const, label: '综合' },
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

      {/* 每日简报按钮 */}
      <button
        className={`${styles.briefBtn} ${isBriefingOpen ? styles.briefActive : ''}`}
        onClick={toggleBriefing}
        title="今日简报 DAILY BRIEF"
      >
        <span className={styles.briefIcon}>▤</span>
        <span className={styles.briefLabel}>BRIEF</span>
      </button>

      {/* 周报入口 */}
      <button
        className={`${styles.briefBtn} ${isWeeklyOpen ? styles.briefActive : ''}`}
        onClick={toggleWeekly}
        title="每周简报 WEEKLY"
      >
        <span className={styles.briefIcon}>▥</span>
        <span className={styles.briefLabel}>WEEK</span>
      </button>

      {/* 关注订阅入口 */}
      <button
        className={`${styles.briefBtn} ${isFollowsOpen ? styles.briefActive : ''}`}
        onClick={toggleFollows}
        title="关注订阅 FOLLOW"
      >
        <span className={styles.briefIcon}>✦</span>
        <span className={styles.briefLabel}>FOLLOW</span>
      </button>

      {/* 分析面板按钮 */}
      <button
        className={`${styles.filterBtn} ${isAnalyticsOpen ? styles.active : ''}`}
        onClick={toggleAnalytics}
        title="ANALYTICS"
      >
        ANALYTICS
      </button>

      {/* 事件脉络按钮 */}
      <button
        className={`${styles.filterBtn} ${isEventPanelOpen ? styles.active : ''}`}
        onClick={toggleEventPanel}
        title="EVENT CHAIN"
      >
        EVENTS
      </button>
    </aside>
  );
}
