import { useEffect, useRef } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useNewsStore } from '@/stores/newsStore';
import { useNewsSearch } from '@/hooks/useNewsData';
import { useMapStore } from '@/stores/mapStore';
import { normalizeCountryName } from '@/data/countryAliases';
import { continents } from '@/data/continents';
import styles from './SearchOverlay.module.css';

export function SearchOverlay() {
  const isOpen = useUiStore((s) => s.isSearchOpen);
  const closeSearch = useUiStore((s) => s.closeSearch);
  const keyword = useNewsStore((s) => s.searchKeyword);
  const setViewport = useMapStore((s) => s.setViewport);
  const selectCountry = useMapStore((s) => s.selectCountry);
  const countryToContinentMap = useMapStore((s) => s.countryToContinentMap);
  const openNewsPanel = useUiStore((s) => s.openNewsPanel);

  const { data: results } = useNewsSearch(keyword);
  // 组件卸载/重开时清掉未执行的跳转，避免路由已切换后仍在后台打开面板
  const timerRef = useRef<ReturnType<typeof setTimeout>>(null);
  useEffect(() => () => clearTimeout(timerRef.current ?? undefined), []);

  const handleResultClick = (countryCode: string) => {
    closeSearch();
    const normalized = normalizeCountryName(countryCode);
    const continentKey = countryToContinentMap[normalized];
    if (continentKey && continents[continentKey]) {
      setViewport(continents[continentKey]);
    }
    timerRef.current = setTimeout(() => {
      selectCountry(normalized);
      openNewsPanel();
    }, 450);
  };

  return (
    <div className={`${styles.overlay} ${isOpen ? styles.open : ''}`} onClick={closeSearch}>
      <div className={styles.container} onClick={(e) => e.stopPropagation()}>
        <div className={styles.header}>
          <span className={styles.title}>{results?.length || 0} RESULTS FOUND</span>
          <span className={styles.closeBtn} onClick={closeSearch}>✕</span>
        </div>
        <div className={styles.list}>
          {!results || results.length === 0 ? (
            <div className={styles.empty}>未找到匹配新闻</div>
          ) : (
            results.map((item) => (
              <div
                key={item.id}
                className={styles.resultItem}
                onClick={() => handleResultClick(item.countryCode)}
              >
                <div className={styles.resultTitle}>{item.title}</div>
                <div className={styles.resultMeta}>
                  <span>{item.tag}</span>
                  <span>{item.severity}</span>
                  <span>{item.countryCode}</span>
                  <span>{item.time}</span>
                </div>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}