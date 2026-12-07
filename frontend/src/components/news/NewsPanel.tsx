import { useMemo } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useMapStore } from '@/stores/mapStore';
import { useNewsStore } from '@/stores/newsStore';
import { useAllNews, useCountryNews } from '@/hooks/useNewsData';
import { useReadStore } from '@/stores/readStore';
import { useAuthStore } from '@/stores/authStore';
import { useFollows, useFollowMutations } from '@/hooks/useFollows';
import { useCountry } from '@/hooks/useCountryData';
import { normalizeCountryName } from '@/data/countryAliases';
import { useT, type I18nKey } from '@/i18n';
import type { NewsItemDTO } from '@/types';
import { CountryDetailCard } from './CountryDetailCard';
import { NewsItemCard } from './NewsItemCard';
import styles from './NewsPanel.module.css';

export function NewsPanel() {
  const isOpen = useUiStore((s) => s.isNewsPanelOpen);
  const closePanel = useUiStore((s) => s.closeNewsPanel);
  const selectedCountry = useMapStore((s) => s.selectedCountry);
  const selectedContinentKey = useMapStore((s) => s.selectedContinentKey);
  const countryToContinentMap = useMapStore((s) => s.countryToContinentMap);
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

  // 大洲模式（WORLD 层级点击选中）：从全局新闻分组派生该大洲全部国家的新闻，
  // 与地图/回放同一份 query 数据源，保证数据一致且不额外请求
  const isContinentMode = !!selectedContinentKey && !selectedCountry;
  const { data: allNews } = useAllNews();
  const continentItems = useMemo(() => {
    if (!selectedContinentKey || !allNews) return [];
    const out: NewsItemDTO[] = [];
    Object.entries(allNews).forEach(([country, items]) => {
      if (countryToContinentMap[normalizeCountryName(country)] === selectedContinentKey) {
        out.push(...items);
      }
    });
    return out
      .filter(
        (n) =>
          (activeTag === 'ALL' || n.tag === activeTag) &&
          (activeSeverity === 'ALL' || n.severity === activeSeverity)
      )
      .sort((a, b) => (b.publishedAt ?? '').localeCompare(a.publishedAt ?? '') || b.id - a.id);
  }, [selectedContinentKey, allNews, countryToContinentMap, activeTag, activeSeverity]);

  const t = useT();
  const continentTitle = selectedContinentKey
    ? t(('region' + selectedContinentKey[0].toUpperCase() + selectedContinentKey.slice(1)) as I18nKey)
    : '';

  // 过滤收藏 / 已读（已读状态存在浏览器本地，见 readStore）
  const baseItems = isContinentMode ? continentItems : newsItems || [];
  let filteredItems = baseItems;
  if (bookmarkFilterActive) {
    filteredItems = filteredItems.filter((item) => bookmarkedIds.has(item.id));
  }
  if (unreadOnly) {
    filteredItems = filteredItems.filter((item) => readNews[String(item.id)] === undefined);
  }

  return (
    <div className={`${styles.panel} ${isOpen ? styles.open : ''}`}>
      {/* 切换选中国家/大洲时内容层整体淡入+滑入，消除硬切感 */}
      <div
        key={bookmarkFilterActive ? 'bookmarks' : isContinentMode ? `cont:${selectedContinentKey}` : selectedCountry || 'news'}
        className={styles.content}
      >
        <div className={styles.header}>
          <div className={styles.title}>
            {bookmarkFilterActive ? t('panelTitleBookmarks') : isContinentMode ? continentTitle : selectedCountry || t('panelTitleNews')}
          </div>
          <div className={styles.headerBtns}>
          {followTarget && (
            <button
              className={`${styles.unreadBtn} ${following ? styles.unreadActive : ''}`}
              onClick={handleFollow}
              title={following ? t('followedBtn') : t('followBtn')}
            >
              {following ? t('followedBtn') : t('followBtn')}
            </button>
          )}
          <button
            className={`${styles.unreadBtn} ${unreadOnly ? styles.unreadActive : ''}`}
            onClick={toggleUnreadOnly}
            title={t("onlyUnread")}
          >
            {t('unreadBtn')}
          </button>
          <button className={styles.closeBtn} onClick={closePanel}>✕</button>
        </div>
      </div>

      {!bookmarkFilterActive && selectedCountry && countryInfo && (
        <CountryDetailCard country={countryInfo} />
      )}

      <div className={styles.filters}>
        {([
          { key: 'ALL', label: t('fAll') },
          { key: 'TECH', label: t('fTech') },
          { key: 'ECONOMY', label: t('fEconomy') },
          { key: 'ENERGY', label: t('fEnergy') },
          { key: 'POLITICS', label: t('fPolitics') },
          { key: 'HEALTH', label: t('fHealth') },
          { key: 'DEFENSE', label: t('fDefense') },
          { key: 'DISASTER', label: t('fDisaster') },
          { key: 'JUSTICE', label: t('fJustice') },
          { key: 'SPORTS', label: t('fSports') },
          { key: 'ENTERTAINMENT', label: t('fEntertainment') },
          { key: 'GENERAL', label: t('fGeneral') },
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
          { key: 'ALL', label: t('fAll') },
          { key: 'CRIT', label: t('sevCRIT') },
          { key: 'WARN', label: t('sevWARN') },
          { key: 'STBL', label: t('sevSTBL') },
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
          <div className={styles.empty}>{t('panelEmpty')}</div>
        ) : (
          filteredItems.map((item) => (
            <NewsItemCard key={item.id} item={item} queue={filteredItems.map((n) => n.id)} />
          ))
        )}
      </div>
      </div>
    </div>
  );
}