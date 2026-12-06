import { useEffect, useMemo, useRef, useState } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useT } from '@/i18n';
import { useNewsStore } from '@/stores/newsStore';
import { useNewsSearch } from '@/hooks/useNewsData';
import { useMapStore } from '@/stores/mapStore';
import { normalizeCountryName } from '@/data/countryAliases';
import { continents } from '@/data/continents';
import styles from './SearchOverlay.module.css';

/** 关键词高亮：命中片段包上 <mark>（黄底黑字终端风） */
function Highlight({ text, keyword }: { text: string; keyword: string }) {
  const kw = keyword.trim();
  if (!kw) return <>{text}</>;
  // 转义正则特殊字符，支持空格分词的 OR 匹配
  const parts = kw.split(/\s+/).map((p) => p.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'));
  if (parts.length === 0) return <>{text}</>;
  const splitRe = new RegExp(`(${parts.join('|')})`, 'gi');
  // 独立的无 g 标志正则做精确判定（g 标志的 test 有 lastIndex 状态陷阱）
  const testRe = new RegExp(`^(?:${parts.join('|')})$`, 'i');
  const segments = text.split(splitRe);
  return (
    <>
      {segments.map((seg, i) =>
        testRe.test(seg) ? (
          <mark key={i} className={styles.mark}>{seg}</mark>
        ) : (
          <span key={i}>{seg}</span>
        ),
      )}
    </>
  );
}

export function SearchOverlay() {
  const t = useT();
  const isOpen = useUiStore((s) => s.isSearchOpen);
  const closeSearch = useUiStore((s) => s.closeSearch);
  const keyword = useNewsStore((s) => s.searchKeyword);
  const setViewport = useMapStore((s) => s.setViewport);
  const focusCountry = useMapStore((s) => s.focusCountry);
  const selectCountry = useMapStore((s) => s.selectCountry);
  const countryToContinentMap = useMapStore((s) => s.countryToContinentMap);
  const openNewsPanel = useUiStore((s) => s.openNewsPanel);

  const { data: results } = useNewsSearch(keyword);
  // 组件卸载/重开时清掉未执行的跳转，避免路由已切换后仍在后台打开面板
  const timerRef = useRef<ReturnType<typeof setTimeout>>(null);
  useEffect(() => () => clearTimeout(timerRef.current ?? undefined), []);

  // 二次过滤：分类 + 国家（基于当前结果集）
  const [tagFilter, setTagFilter] = useState('ALL');
  const [countryFilter, setCountryFilter] = useState('ALL');
  // 关闭弹窗时重置过滤（渲染期调整模式，避免 effect 内同步 setState）
  const [wasOpen, setWasOpen] = useState(isOpen);
  if (wasOpen !== isOpen) {
    setWasOpen(isOpen);
    if (!isOpen) {
      setTagFilter('ALL');
      setCountryFilter('ALL');
    }
  }

  const tagOptions = useMemo(
    () => Array.from(new Set((results ?? []).map((r) => r.tag))),
    [results],
  );
  const countryOptions = useMemo(
    () => Array.from(new Set((results ?? []).map((r) => r.countryCode))),
    [results],
  );

  const filtered = useMemo(() => {
    let list = results ?? [];
    if (tagFilter !== 'ALL') list = list.filter((r) => r.tag === tagFilter);
    if (countryFilter !== 'ALL') list = list.filter((r) => r.countryCode === countryFilter);
    return list;
  }, [results, tagFilter, countryFilter]);

  const handleResultClick = (countryCode: string) => {
    closeSearch();
    const normalized = normalizeCountryName(countryCode);
    // 优先国家级聚焦（按国家面积自适应缩放）；无中心坐标时降级为大洲预设视角
    if (!focusCountry(normalized)) {
      const continentKey = countryToContinentMap[normalized];
      if (continentKey && continents[continentKey]) {
        setViewport(continents[continentKey]);
      }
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
          <span className={styles.title}>{filtered.length} RESULTS FOUND</span>
          <span className={styles.closeBtn} onClick={closeSearch}>✕</span>
        </div>
        {/* 二次过滤条：分类 / 国家下拉 */}
        {(tagOptions.length > 1 || countryOptions.length > 1) && (
          <div className={styles.filterBar}>
            <span className={styles.filterLabel}>// FILTER</span>
            {tagOptions.length > 1 && (
              <select
                className={styles.filterSelect}
                value={tagFilter}
                onChange={(e) => setTagFilter(e.target.value)}
              >
                <option value="ALL">{t('searchAllTags')}</option>
                {tagOptions.map((t) => (
                  <option key={t} value={t}>{t}</option>
                ))}
              </select>
            )}
            {countryOptions.length > 1 && (
              <select
                className={styles.filterSelect}
                value={countryFilter}
                onChange={(e) => setCountryFilter(e.target.value)}
              >
                <option value="ALL">{t('searchAllCountries')}</option>
                {countryOptions.map((c) => (
                  <option key={c} value={c}>{c}</option>
                ))}
              </select>
            )}
          </div>
        )}
        <div className={styles.list}>
          {filtered.length === 0 ? (
            <div className={styles.empty}>未找到匹配新闻</div>
          ) : (
            filtered.map((item) => (
              <div
                key={item.id}
                className={styles.resultItem}
                onClick={() => handleResultClick(item.countryCode)}
              >
                <div className={styles.resultTitle}>
                  <Highlight text={item.title} keyword={keyword} />
                </div>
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
