import { useUiStore } from '@/stores/uiStore';
import { useMapStore } from '@/stores/mapStore';
import { useNewsStore } from '@/stores/newsStore';
import { useCountryNews } from '@/hooks/useNewsData';
import { useReadStore } from '@/stores/readStore';
import { useAuthStore } from '@/stores/authStore';
import { useFollows, useFollowMutations } from '@/hooks/useFollows';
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
  const unreadOnly = useNewsStore((s) => s.unreadOnly);
  const toggleUnreadOnly = useNewsStore((s) => s.toggleUnreadOnly);
  const readNews = useReadStore((s) => s.readNews);
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const openLogin = useUiStore((s) => s.openLogin);
  const { data: follows } = useFollows();
  const { add: addFollow } = useFollowMutations();

  const severityFilter = activeSeverity === 'ALL' ? undefined : activeSeverity;
  // 关注目标：选中了国家就关注国家，否则若选了主题就关注主题
  const followTarget = selectedCountry
    ? { type: 'COUNTRY' as const, value: selectedCountry, label: selectedCountry }
    : activeTag !== 'ALL'
      ? { type: 'TAG' as const, value: activeTag, label: '' }
      : null;
  const following = !!followTarget && (follows ?? []).some(
    (f) => f.type === followTarget.type && f.targetValue === followTarget.value
  );

  const handleFollow = () => {
    if (!isAuthenticated) { openLogin(); return; }
    if (followTarget && !following) addFollow.mutate({ type: followTarget.type, targetValue: followTarget.value });
  };

  const { data: countryInfo } = useCountry(selectedCountry);
  const { data: newsItems } = useCountryNews(
    selectedCountry,
    activeTag === 'ALL' ? undefined : activeTag,
    severityFilter
  );

  // 过滤收藏 / 已读（已读状态存在浏览器本地，见 readStore）
  let filteredItems = newsItems || [];
  if (bookmarkFilterActive) {
    filteredItems = filteredItems.filter((item) => bookmarkedIds.has(item.id));
  }
  if (unreadOnly) {
    filteredItems = filteredItems.filter((item) => readNews[String(item.id)] === undefined);
  }

  return (
    <div className={`${styles.panel} ${isOpen ? styles.open : ''}`}>
      <div className={styles.header}>
        <div className={styles.title}>
          {bookmarkFilterActive ? '收藏' : selectedCountry || '新闻'}
        </div>
        <div className={styles.headerBtns}>
          {followTarget && (
            <button
              className={`${styles.unreadBtn} ${following ? styles.unreadActive : ''}`}
              onClick={handleFollow}
              title={following ? '已关注，在关注订阅面板管理' : '关注，有新进展时提示'}
            >
              {following ? '✦ 已关注' : '☆ 关注'}
            </button>
          )}
          <button
            className={`${styles.unreadBtn} ${unreadOnly ? styles.unreadActive : ''}`}
            onClick={toggleUnreadOnly}
            title="只显示未读新闻"
          >
            未读
          </button>
          <button className={styles.closeBtn} onClick={closePanel}>✕</button>
        </div>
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
          { key: 'POLITICS', label: '政治' },
          { key: 'HEALTH', label: '卫生' },
          { key: 'DEFENSE', label: '防务' },
          { key: 'DISASTER', label: '灾害' },
          { key: 'JUSTICE', label: '司法' },
          { key: 'SPORTS', label: '体育' },
          { key: 'ENTERTAINMENT', label: '娱乐' },
          { key: 'GENERAL', label: '综合' },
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
            <NewsItemCard key={item.id} item={item} queue={filteredItems.map((n) => n.id)} />
          ))
        )}
      </div>
    </div>
  );
}