import { useUiStore } from '@/stores/uiStore';
import { useMapStore } from '@/stores/mapStore';
import { useNewsStore } from '@/stores/newsStore';
import { useCountryNews } from '@/hooks/useNewsData';
import { useCountry } from '@/hooks/useCountryData';
import { CountryDetailCard } from './CountryDetailCard';
import { NewsItemCard } from './NewsItemCard';
import styles from './NewsPanel.module.css';

export function NewsPanel() {
  const isOpen = useUiStore((s) => s.isNewsPanelOpen);
  const closePanel = useUiStore((s) => s.closeNewsPanel);
  const selectedCountry = useMapStore((s) => s.selectedCountry);
  const activeTag = useNewsStore((s) => s.activeTag);
  const activeSeverity = useNewsStore((s) => s.activeSeverity);
  const setTag = useNewsStore((s) => s.setTag);
  const setSeverity = useNewsStore((s) => s.setSeverity);
  const bookmarkFilterActive = useNewsStore((s) => s.bookmarkFilterActive);
  const bookmarkedIds = useNewsStore((s) => s.bookmarkedIds);

  const severityFilter = activeSeverity === 'ALL' ? undefined : activeSeverity;
  const { data: countryInfo } = useCountry(selectedCountry);
  const { data: newsItems } = useCountryNews(
    selectedCountry,
    activeTag === 'ALL' ? undefined : activeTag,
    severityFilter
  );

  // 过滤收藏
  let filteredItems = newsItems || [];
  if (bookmarkFilterActive) {
    filteredItems = filteredItems.filter((item) => bookmarkedIds.has(item.id));
  }

  return (
    <div className={`${styles.panel} ${isOpen ? styles.open : ''}`}>
      <div className={styles.header}>
        <div className={styles.title}>
          {bookmarkFilterActive ? '收藏' : selectedCountry || '新闻'}
        </div>
        <button className={styles.closeBtn} onClick={closePanel}>✕</button>
      </div>

      {!bookmarkFilterActive && selectedCountry && countryInfo && (
        <CountryDetailCard country={countryInfo} />
      )}

      <div className={styles.filters}>
        {([
          { key: 'ALL', label: '全部' },
          { key: 'TECH', label: '科技' },
          { key: 'ECONOMY', label: '经济' },
          { key: 'ENERGY', label: '能源' },
        ] as const).map(({ key, label }) => (
          <button
            key={key}
            className={`${styles.filterBtn} ${activeTag === key ? styles.active : ''}`}
            onClick={() => setTag(key)}
          >
            {label}
          </button>
        ))}
      </div>

      <div className={styles.filters}>
        {([
          { key: 'ALL', label: '全部' },
          { key: 'CRIT', label: '危急' },
          { key: 'WARN', label: '警告' },
          { key: 'STBL', label: '稳定' },
        ] as const).map(({ key, label }) => (
          <button
            key={key}
            className={`${styles.filterBtn} ${activeSeverity === key ? styles.active : ''}`}
            onClick={() => setSeverity(key)}
          >
            {label}
          </button>
        ))}
      </div>

      <div className={styles.list}>
        {filteredItems.length === 0 ? (
          <div className={styles.empty}>暂无相关新闻</div>
        ) : (
          filteredItems.map((item) => (
            <NewsItemCard key={item.id} item={item} />
          ))
        )}
      </div>
    </div>
  );
}