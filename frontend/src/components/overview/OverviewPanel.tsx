import { useEffect, useMemo, useState } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useT, tagI18nKey } from '@/i18n';
import type { OverviewTarget } from '@/stores/uiStore';
import { useMapStore } from '@/stores/mapStore';
import { useReadStore } from '@/stores/readStore';
import { useAllNews } from '@/hooks/useNewsData';
import { useAuthStore } from '@/stores/authStore';
import { useFollows, useFollowMutations } from '@/hooks/useFollows';
import { normalizeCountryName } from '@/data/countryAliases';
import { continents } from '@/data/continents';
import type { NewsItemDTO } from '@/types';
import { tagBadgeClass } from '@/utils/tagBadge';
import styles from './OverviewPanel.module.css';


const TAG_EN: Record<string, string> = {
  ALL: 'ALL NEWS',
  TECH: 'TECHNOLOGY',
  ECONOMY: 'ECONOMY',
  ENERGY: 'ENERGY',
  POLITICS: 'POLITICS',
  HEALTH: 'HEALTH',
  DEFENSE: 'DEFENSE',
  DISASTER: 'DISASTER',
  JUSTICE: 'JUSTICE',
  SPORTS: 'SPORTS',
  ENTERTAINMENT: 'ENTERTAINMENT',
  GENERAL: 'GENERAL',
};

const SEV_LABELS: Record<string, string> = {
  ALL: '全部级别',
  CRIT: '危急事件',
  WARN: '警告事件',
  STBL: '稳定事件',
};

const SEV_EN: Record<string, string> = {
  ALL: 'ALL SEVERITY',
  CRIT: 'CRITICAL',
  WARN: 'WARNING',
  STBL: 'STABLE',
};

const PAGE_SIZE = 200;

function useCountUp(target: number, duration = 800): number {
  const [value, setValue] = useState(0);
  useEffect(() => {
    const start = performance.now();
    let raf = 0;
    const tick = (t: number) => {
      const p = Math.min(1, (t - start) / duration);
      setValue(Math.round(target * (1 - Math.pow(1 - p, 3))));
      if (p < 1) raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [target, duration]);
  return value;
}

function fmtTime(item: NewsItemDTO): string {
  const t = item.publishedAt || item.time;
  return t ? t.replace('T', ' ').slice(5, 16) : '';
}

export function OverviewPanel() {
  const t = useT();
  const overview = useUiStore((s) => s.overview);
  const closeOverview = useUiStore((s) => s.closeOverview);
  const openNewsDetail = useUiStore((s) => s.openNewsDetail);
  const openLogin = useUiStore((s) => s.openLogin);
  const openLibrary = useUiStore((s) => s.openLibrary);
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const { data: follows } = useFollows();
  const { add: addFollow } = useFollowMutations();
  const countryToContinentMap = useMapStore((s) => s.countryToContinentMap);
  const { data: newsMap } = useAllNews();

  // 分页（全球全部新闻可能上千条，避免一次性渲染卡死）
  const [limit, setLimit] = useState(PAGE_SIZE);
  // 内置筛选：态势级别（原侧边栏"态势等级"分组并入覆盖层）+ 国家/地区
  const [sevFilter, setSevFilter] = useState<'ALL' | 'CRIT' | 'WARN' | 'STBL'>('ALL');
  const [countryFilter, setCountryFilter] = useState('ALL');
  // 切换分类/区域时重置分页与筛选（渲染期调整模式，避免 effect 内同步 setState）
  const scope = overview ? `${overview.mode}:${overview.key}` : '';
  const [prevScope, setPrevScope] = useState(scope);
  if (prevScope !== scope) {
    setPrevScope(scope);
    setLimit(PAGE_SIZE);
    setSevFilter('ALL');
    setCountryFilter('ALL');
  }

  const baseItems = useMemo(() => {
    if (!overview || !newsMap) return [];
    const all: { country: string; item: NewsItemDTO }[] = [];
    Object.entries(newsMap).forEach(([country, newsItems]) => {
      newsItems.forEach((item) => {
        if (overview.mode === 'tag') {
          if (overview.key === 'ALL' || item.tag === overview.key) {
            all.push({ country, item });
          }
        } else if (overview.mode === 'sev') {
          if (overview.key === 'ALL' || item.severity === overview.key) {
            all.push({ country, item });
          }
        } else {
          // region：GLOBAL=全部，否则按大洲归属过滤
          if (overview.key === 'GLOBAL') {
            all.push({ country, item });
          } else if (countryToContinentMap[normalizeCountryName(country)] === overview.key) {
            all.push({ country, item });
          }
        }
      });
    });
    all.sort((a, b) => {
      const ta = a.item.publishedAt || a.item.time || '';
      const tb = b.item.publishedAt || b.item.time || '';
      return tb.localeCompare(ta);
    });
    return all;
  }, [overview, newsMap, countryToContinentMap]);

  // 国家/地区选项：当前范围（分类/区域）内实际有新闻的国家，按新闻量降序
  const countryOptions = useMemo(() => {
    const m = new Map<string, number>();
    baseItems.forEach(({ country }) => m.set(country, (m.get(country) || 0) + 1));
    return [...m.entries()].sort((a, b) => b[1] - a[1]);
  }, [baseItems]);

  // 国家筛选（级别筛选不作用于统计条，保证危急/警告/稳定分布始终可见）
  const countryItems = useMemo(
    () => (countryFilter === 'ALL' ? baseItems : baseItems.filter(({ country }) => country === countryFilter)),
    [baseItems, countryFilter],
  );

  // 级别筛选后的列表（展示用）
  const items = useMemo(
    () => (sevFilter === 'ALL' ? countryItems : countryItems.filter(({ item }) => item.severity === sevFilter)),
    [countryItems, sevFilter],
  );

  // 统计与滚动数字（hooks 必须在条件 return 之前）
  const stats = useMemo(() => {
    const countries = new Set<string>();
    let crit = 0;
    let warn = 0;
    let stbl = 0;
    countryItems.forEach(({ country, item }) => {
      countries.add(item.countryCode || country);
      if (item.severity === 'CRIT') crit++;
      else if (item.severity === 'WARN') warn++;
      else stbl++;
    });
    return { total: countryItems.length, countries: countries.size, crit, warn, stbl };
  }, [countryItems]);

  const statNews = useCountUp(stats.total);
  const statCrit = useCountUp(stats.crit);
  const statWarn = useCountUp(stats.warn);
  const statStbl = useCountUp(stats.stbl);

  if (!overview) return null;

  const target: OverviewTarget = overview;
  const isOpen = true;

  const title =
    target.mode === 'tag'
      ? t(tagI18nKey(target.key))
      : target.mode === 'sev'
        ? (SEV_LABELS[target.key] || target.key)
        : target.key === 'GLOBAL'
          ? '全球新闻'
          : (continents[target.key]?.name || target.key);
  const sub =
    target.mode === 'tag'
      ? (TAG_EN[target.key] || target.key)
      : target.mode === 'sev'
        ? (SEV_EN[target.key] || target.key)
        : target.key === 'GLOBAL'
          ? 'GLOBAL'
          : target.key.toUpperCase();

  const shown = items.slice(0, limit);

  // 按分类浏览时可一键订阅该类事务（后端 FollowService 校验 TAG 目标，11 类全支持）
  const isTagScope = target.mode === 'tag' && target.key !== 'ALL';
  const tagFollowed = isTagScope && (follows ?? []).some((f) => f.type === 'TAG' && f.targetValue === target.key);

  const handleTagFollow = () => {
    if (!isAuthenticated) { openLogin(); return; }
    if (tagFollowed) { openLibrary('follows'); return; }
    addFollow.mutate({ type: 'TAG', targetValue: target.key });
  };

  return (
    <div className={`ovl ${isOpen ? 'ovl-open' : 'ovl-hidden'}`}>
      <div className="ovl-header">
        <span className="ovl-title">{title}</span>
        <span className="ovl-sub">{sub}</span>
        <span className="ovl-stamp">
          共 {stats.total} 条 · 最新 {items[0] ? fmtTime(items[0].item) : '--'}
        </span>
        {isTagScope && (
          <button
            className={`${styles.followBtn} ${tagFollowed ? styles.followBtnActive : ''}`}
            onClick={handleTagFollow}
            disabled={addFollow.isPending}
            title={tagFollowed
              ? `已订阅「${title}」的新进展，点击前往关注频道`
              : `订阅「${title}」这一类事务，有新报道时在关注频道提醒`}
          >
            {tagFollowed ? '✦ 已关注' : addFollow.isPending ? '订阅中...' : '☆ 关注此类'}
          </button>
        )}
        <button className="ovl-close" onClick={closeOverview} title="关闭">
          ✕
        </button>
      </div>

      {/* 统计条即筛选器：国家/地区为下拉，危急/警告/稳定点击切换（再点取消回全部） */}
      <div className={styles.statBar}>
        <div className={styles.stat}>
          <span className={styles.statValue}>{statNews}</span>
          <span className={styles.statLabel}>条报道</span>
        </div>
        <div className={`${styles.stat} ${styles.statSelectWrap}`}>
          <select
            className={styles.statSelect}
            value={countryFilter}
            onChange={(e) => setCountryFilter(e.target.value)}
            title={t('ovCountryTitle')}
          >
            <option value="ALL">{t('ovCountryOpt', { n: countryOptions.length })}</option>
            {countryOptions.map(([name, count]) => (
              <option key={name} value={name}>
                {name}（{count}）
              </option>
            ))}
          </select>
        </div>
        {(['CRIT', 'WARN', 'STBL'] as const).map((key) => {
          const toneCls = key === 'CRIT' ? styles.statDanger : key === 'WARN' ? styles.statWarn : styles.statStbl;
          const active = sevFilter === key;
          return (
            <button
              key={key}
              className={`${styles.stat} ${styles.statBtn} ${toneCls} ${active ? styles.statActive : ''}`}
              onClick={() => setSevFilter((v) => (v === key ? 'ALL' : key))}
              title={active ? '再次点击取消筛选，显示全部' : `只看${SEV_LABELS[key].slice(2)}`}
            >
              <span className={`${styles.statValue} ${toneCls}`}>{key === 'CRIT' ? statCrit : key === 'WARN' ? statWarn : statStbl}</span>
              <span className={styles.statLabel}>{key === 'CRIT' ? '危急' : key === 'WARN' ? '警告' : '稳定'}</span>
            </button>
          );
        })}
      </div>

      <div className={styles.body}>
        {items.length === 0 && (
          <div className={styles.hint}>该范围下暂无新闻</div>
        )}

        {shown.map(({ country, item }) => (
          <OverviewRow
            key={item.id}
            country={country}
            item={item}
            /* 传入当前显示顺序：详情 ← → 按覆盖层列表顺序切换 */
            onOpen={(id) => openNewsDetail(id, shown.map((s) => s.item.id))}
          />
        ))}

        {items.length > limit && (
          <button className={styles.moreBtn} onClick={() => setLimit((v) => v + PAGE_SIZE)}>
            加载更多（剩余 {items.length - limit} 条）
          </button>
        )}
        {items.length > PAGE_SIZE && items.length <= limit && (
          <div className={styles.hint}>已显示全部 {items.length} 条</div>
        )}
      </div>
    </div>
  );
}

/** 覆盖层新闻行：已读的标题灰显 + 行尾 READ 标记（细粒度订阅 readStore 避免全列表重渲染） */
function OverviewRow({
  country,
  item,
  onOpen,
}: {
  country: string;
  item: NewsItemDTO;
  onOpen: (id: number) => void;
}) {
  const read = useReadStore((s) => s.readNews[String(item.id)] !== undefined);
  const t = useT();
  return (
    <div className={styles.row} onClick={() => onOpen(item.id)}>
      <span
        className={`${styles.sevBar} ${item.severity === 'CRIT' ? styles.sevCrit : item.severity === 'WARN' ? styles.sevWarn : styles.sevStbl}`}
      />
      <div className={styles.rowMain}>
        <div className={styles.rowTop}>
          <span className={`${styles.rowTag} ${tagBadgeClass(item.tag)}`}>{t(tagI18nKey(item.tag))}</span>
          <span className={styles.rowCountry}>{country}</span>
          <span className={styles.rowTime}>{fmtTime(item)}</span>
          {read && <span className={styles.rowRead}>READ</span>}
        </div>
        <div className={`${styles.rowTitle} ${read ? styles.rowTitleRead : ''}`}>{item.title}</div>
        {item.summary && <div className={styles.rowSummary}>{item.summary}</div>}
      </div>
    </div>
  );
}
