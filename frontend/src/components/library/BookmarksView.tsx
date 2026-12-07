import { useMemo, useState, type CSSProperties } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useNewsStore } from '@/stores/newsStore';
import { useAuthStore } from '@/stores/authStore';
import { useT, tagI18nKey } from '@/i18n';
import { useAllNews, useNewsByIds } from '@/hooks/useNewsData';
import { TAG_LABELS } from '@/data/tagLabels';
import { toast } from '@/stores/toastStore';
import type { NewsItemDTO } from '@/types';
import styles from './BookmarksView.module.css';

function download(name: string, content: string, mime: string) {
  const blob = new Blob([content], { type: mime });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = name;
  a.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}

function stamp() {
  return new Date().toISOString().slice(0, 10);
}

/**
 * 收藏新闻视图：合并面板的「收藏新闻」标签页内容。
 * 按分类整理、勾选批量取消、CSV/JSON 导出（fz 终端档案柜风格）。
 * 标签页切换时整体卸载，勾选状态自然重置，无需监听面板开关。
 */
export function BookmarksView() {
  const t = useT();
  const openNewsDetail = useUiStore((s) => s.openNewsDetail);
  const openLogin = useUiStore((s) => s.openLogin);
  const bookmarkedIds = useNewsStore((s) => s.bookmarkedIds);
  const removeBookmarks = useNewsStore((s) => s.removeBookmarks);
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const { data: newsMap, isLoading } = useAllNews();

  // 收藏可能早于首页时间窗（7 天），这些条目不在 newsMap 里，必须按 id 回查，
  // 否则"收藏的新闻过几天自己消失"。
  const windowItems = useMemo(() => Object.values(newsMap ?? {}).flat(), [newsMap]);
  const windowIds = useMemo(() => new Set(windowItems.map((n) => n.id)), [windowItems]);
  const missingIds = useMemo(
    () => [...bookmarkedIds].filter((id) => !windowIds.has(id)),
    [bookmarkedIds, windowIds]
  );
  const { data: extraItems } = useNewsByIds(missingIds);

  const [tagFilter, setTagFilter] = useState('ALL');
  const [keyword, setKeyword] = useState('');
  const [selected, setSelected] = useState<Set<number>>(() => new Set());

  const items = useMemo(() => {
    const merged = new Map<number, NewsItemDTO>();
    windowItems.forEach((n) => merged.set(n.id, n));
    (extraItems ?? []).forEach((n) => merged.set(n.id, n));
    return [...merged.values()].filter((n) => bookmarkedIds.has(n.id));
  }, [windowItems, extraItems, bookmarkedIds]);

  // 出现过的分类（按全局标签顺序排列），供分类轨道与分组使用
  const tags = useMemo(() => {
    const present = new Set<string>(items.map((n) => n.tag));
    return Object.keys(TAG_LABELS).filter((t) => t !== 'ALL' && present.has(t));
  }, [items]);

  const visible = useMemo(() => {
    const q = keyword.trim().toLowerCase();
    return items
      .filter((n) => {
        if (tagFilter !== 'ALL' && n.tag !== tagFilter) return false;
        if (!q) return true;
        return n.title.toLowerCase().includes(q) || n.countryCode.toLowerCase().includes(q);
      })
      .sort((a, b) => {
        const ta = new Date(a.publishedAt ?? a.time).getTime() || 0;
        const tb = new Date(b.publishedAt ?? b.time).getTime() || 0;
        return tb - ta;
      });
  }, [items, tagFilter, keyword]);

  // 按分类分组（ALL 时展示所有分组；选定分类时只有一组）
  const groups = useMemo(() => {
    const map = new Map<string, NewsItemDTO[]>();
    visible.forEach((n) => {
      const list = map.get(n.tag) ?? [];
      list.push(n);
      map.set(n.tag, list);
    });
    return [...map.entries()].sort(
      (a, b) => Object.keys(TAG_LABELS).indexOf(a[0]) - Object.keys(TAG_LABELS).indexOf(b[0])
    );
  }, [visible]);

  const toggleOne = (id: number) => {
    const next = new Set(selected);
    if (next.has(id)) next.delete(id);
    else next.add(id);
    setSelected(next);
  };

  const selectAll = () => setSelected(new Set(visible.map((n) => n.id)));
  const clearSelection = () => setSelected(new Set());

  const batchRemove = () => {
    if (selected.size === 0) return;
    removeBookmarks([...selected]);
    clearSelection();
  };

  const exportCsv = () => {
    const cell = (value: string) => `"${value.replace(/"/g, '""')}"`;
    const head = [t('bmColCategory'), t('bmColSeverity'), t('bmColTitle'), t('bmColCountry'), t('bmColTime'), t('bmColSource')];
    const rows = visible.map((n) => [
      t(tagI18nKey(n.tag)),
      n.severity,
      n.title,
      n.countryCode,
      n.publishedAt ?? n.time,
      n.sourceUrl ?? '',
    ].map((v) => cell(String(v))).join(','));
    download(`bookmarks-${stamp()}.csv`, '\uFEFF' + [head.join(','), ...rows].join('\r\n'), 'text/csv;charset=utf-8');
    toast(t('bmExportedCsv', { n: visible.length }));
  };

  const exportJson = () => {
    const payload = visible.map((n) => ({
      id: n.id,
      category: t(tagI18nKey(n.tag)),
      severity: n.severity,
      title: n.title,
      country: n.countryCode,
      time: n.publishedAt ?? n.time,
      url: n.sourceUrl ?? '',
    }));
    download(`bookmarks-${stamp()}.json`, JSON.stringify(payload, null, 2), 'application/json;charset=utf-8');
    toast(t('bmExportedJson', { n: visible.length }));
  };

  // 收藏功能需登录：未登录时整个标签页只展示登录引导（与关注频道一致）
  if (!isAuthenticated) {
    return (
      <div className={`ovl-body ${styles.body}`}>
        <div className={styles.hint}>
          <span className={styles.gateIcon}>☆</span>
          <br />
          {t('bmLoginTitle')}
          <br />
          <span className={styles.hintSub}>{t('bmLoginDesc')}</span>
          <br />
          <button type="button" className={styles.loginBtn} onClick={openLogin}>
            {t('login')} →
          </button>
        </div>
      </div>
    );
  }

  return (
    <>
      <div className={styles.toolbar}>
        <div className={styles.tagRail}>
          <button
            className={`${styles.tagBtn} ${tagFilter === 'ALL' ? styles.tagBtnActive : ''}`}
            onClick={() => setTagFilter('ALL')}
          >
            {t('fAll')} <span className={styles.tagNum}>{items.length}</span>
          </button>
          {tags.map((tag) => (
            <button
              key={tag}
              className={`${styles.tagBtn} ${tagFilter === tag ? styles.tagBtnActive : ''}`}
              onClick={() => setTagFilter(tag)}
            >
              {t(tagI18nKey(tag))} <span className={styles.tagNum}>{items.filter((n) => n.tag === tag).length}</span>
            </button>
          ))}
        </div>
        <input
          className={styles.search}
          type="text"
          placeholder={t('bmSearchPlaceholder')}
          value={keyword}
          onChange={(e) => setKeyword(e.target.value)}
        />
        <button className={styles.exportBtn} onClick={exportCsv} disabled={visible.length === 0} title={t('bmExportCsvTitle')}>
          {t('bmExportCsv')}
        </button>
        <button className={styles.exportBtn} onClick={exportJson} disabled={visible.length === 0} title={t('bmExportJsonTitle')}>
          {t('bmExportJson')}
        </button>
      </div>

      <div className={styles.bulkBar}>
        <span className={styles.bulkInfo}>
          {t('bulkSelected', { n: selected.size, m: visible.length })}
        </span>
        <button className={styles.bulkBtn} onClick={selectAll} disabled={visible.length === 0}>{t('bulkSelectAll')}</button>
        <button className={styles.bulkBtn} onClick={clearSelection} disabled={selected.size === 0}>{t('bulkClearSel')}</button>
        <button className={styles.dangerBtn} onClick={batchRemove} disabled={selected.size === 0}>
          {t('bmBatchRemove')}
        </button>
      </div>

      <div className={`ovl-body ${styles.body}`}>
        {isLoading && <div className={styles.hint}>{t('bmLoading')}</div>}

        {!isLoading && items.length === 0 && (
          <div className={styles.hint}>
            {t('bmEmpty')}
            <br />
            <span className={styles.hintSub}>{t('bmEmptyHint')}</span>
          </div>
        )}

        {!isLoading && items.length > 0 && visible.length === 0 && (
          <div className={styles.hint}>
            {t('bmNoMatch')}
            <br />
            <span className={styles.hintSub}>{t('bmNoMatchHint')}</span>
          </div>
        )}

        {groups.map(([tag, list]) => (
          <section key={tag} className={styles.group}>
            <div className={styles.groupHead}>
              <span className={styles.groupTitle}>{t(tagI18nKey(tag))}</span>
              <span className={styles.groupCount}>{String(list.length).padStart(2, '0')}</span>
              <span className={styles.groupRule} />
            </div>
            {list.map((n) => (
              <div key={n.id} className={`${styles.row} ${selected.has(n.id) ? styles.rowSelected : ''}`}>
                <input
                  className={styles.check}
                  type="checkbox"
                  checked={selected.has(n.id)}
                  onChange={() => toggleOne(n.id)}
                  aria-label={t('bmSelectAria', { title: n.title })}
                />
                <span className={styles.tag} style={{ '--tag-c': `var(--tag-${n.tag.toLowerCase()})` } as CSSProperties}>
                  {t(tagI18nKey(n.tag))}
                </span>
                <span className={styles.severity} style={{ '--sev-c': `var(--sev-${n.severity.toLowerCase()})` } as CSSProperties}>
                  {n.severity}
                </span>
                <button
                  className={styles.title}
                  onClick={() => openNewsDetail(n.id, visible.map((v) => v.id))}
                  title={n.title}
                >
                  {n.title}
                </button>
                <span className={styles.meta}>{n.countryCode}</span>
                <span className={styles.time}>{String(n.time).slice(0, 16)}</span>
              </div>
            ))}
          </section>
        ))}
      </div>
    </>
  );
}
