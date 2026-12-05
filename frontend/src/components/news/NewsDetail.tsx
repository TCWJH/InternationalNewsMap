import { useEffect, useMemo, useRef } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useNewsItem, useAllNews } from '@/hooks/useNewsData';
import { useNewsStore } from '@/stores/newsStore';
import { useReadStore } from '@/stores/readStore';
import { useAuthStore } from '@/stores/authStore';
import { useFocusTrap } from '@/hooks/useFocusTrap';
import styles from './NewsDetail.module.css';

export function NewsDetail() {
  const isOpen = useUiStore((s) => s.isNewsDetailOpen);
  const newsDetailId = useUiStore((s) => s.newsDetailId);
  // 来源队列：从覆盖层/新闻列表打开时按其显示顺序切换 ←→，而非全量新闻
  const newsQueue = useUiStore((s) => s.newsQueue);
  const closeDetail = useUiStore((s) => s.closeNewsDetail);
  const openNewsDetail = useUiStore((s) => s.openNewsDetail);
  const openLogin = useUiStore((s) => s.openLogin);
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const toggleBookmark = useNewsStore((s) => s.toggleBookmark);
  // 直接订阅 bookmarkedIds：isBookmarked 是稳定函数引用，订阅它收藏星标不会重渲染
  const bookmarked = useNewsStore((s) => (newsDetailId != null ? s.bookmarkedIds.has(newsDetailId) : false));
  // 已读状态：打开详情即标记，头部显示 READ 戳
  const isRead = useReadStore((s) => (newsDetailId != null ? s.readNews[String(newsDetailId)] !== undefined : false));
  const markRead = useReadStore((s) => s.markRead);

  const { data: item } = useNewsItem(isOpen ? newsDetailId : null);
  const { data: allNews } = useAllNews();

  const detailRef = useRef<HTMLDivElement>(null);
  useFocusTrap(isOpen, detailRef);

  // 全量新闻扁平列表（按 id 定位前后条目，实现 ← → 导航）
  const flatList = useMemo(() => (allNews ? Object.values(allNews).flat() : []), [allNews]);

  // 导航列表：优先用打开来源的队列（覆盖层当前分类/区域的显示顺序），否则退回全量新闻
  const navList = useMemo(() => {
    if (newsQueue && newsQueue.length > 0) return newsQueue;
    return flatList.map((n) => n.id);
  }, [newsQueue, flatList]);

  const { prevId, nextId } = useMemo(() => {
    if (!newsDetailId || navList.length === 0) return { prevId: null as number | null, nextId: null as number | null };
    const idx = navList.indexOf(newsDetailId);
    if (idx < 0) return { prevId: null, nextId: null };
    return {
      prevId: idx > 0 ? navList[idx - 1] : null,
      nextId: idx < navList.length - 1 ? navList[idx + 1] : null,
    };
  }, [navList, newsDetailId]);

  // 打开详情即标记已读
  useEffect(() => {
    if (isOpen && newsDetailId != null) markRead(newsDetailId);
  }, [isOpen, newsDetailId, markRead]);

  // ← → 键切换上一条 / 下一条
  useEffect(() => {
    if (!isOpen) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'ArrowLeft' && prevId != null) {
        e.preventDefault();
        openNewsDetail(prevId);
      } else if (e.key === 'ArrowRight' && nextId != null) {
        e.preventDefault();
        openNewsDetail(nextId);
      }
    };
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [isOpen, prevId, nextId, openNewsDetail]);

  // 相关新闻：同国家或同分类的其它新闻，最多 3 条
  const related = useMemo(() => {
    if (!item) return [];
    return flatList
      .filter((n) => n.id !== item.id && (n.countryCode === item.countryCode || n.tag === item.tag))
      .slice(0, 3);
  }, [flatList, item]);

  if (!isOpen || !item) return null;

  const tagClasses: Record<string, string> = {
    TECH: styles.tagTech,
    ECONOMY: styles.tagEconomy,
    ENERGY: styles.tagEnergy,
    POLITICS: styles.tagPolitics,
    HEALTH: styles.tagHealth,
    DEFENSE: styles.tagDefense,
    DISASTER: styles.tagDisaster,
    JUSTICE: styles.tagJustice,
    SPORTS: styles.tagSports,
    ENTERTAINMENT: styles.tagEntertainment,
    GENERAL: styles.tagGeneral,
  };
  const tagClass = tagClasses[item.tag] ?? styles.tagGeneral;

  const sevClass =
    item.severity === 'CRIT' ? styles.sevCrit :
    item.severity === 'WARN' ? styles.sevWarn : styles.sevStbl;

  return (
    <div className={`${styles.overlay} ${isOpen ? styles.open : ''}`} onClick={closeDetail}>
      {/* sevClass 挂在容器上驱动左侧严重度色条（--sev-c） */}
      <div ref={detailRef} className={`${styles.detail} ${sevClass}`} onClick={(e) => e.stopPropagation()}>
        <div className="ovl-header">
          <span className={styles.serial}>NEWS-{String(item.id).padStart(6, '0')}</span>
          {isRead && <span className={styles.readStamp}>READ</span>}
          <span className={`${styles.detailTag} ${tagClass}`}>{item.tag}</span>
          <span className={`${styles.detailSev} ${sevClass}`}>{item.severity}</span>
          <span className={`${styles.tagAccent} ${tagClass}`} aria-hidden />
          <span className="ovl-stamp">{item.publishedAt || item.time}</span>
          {/* 上一条 / 下一条导航 */}
          <span className={styles.navGroup}>
            <button
              className={`${styles.navBtn} ${prevId == null ? styles.navDisabled : ''}`}
              onClick={() => prevId != null && openNewsDetail(prevId)}
              disabled={prevId == null}
              title="上一条 (←)"
            >
              ◀
            </button>
            <button
              className={`${styles.navBtn} ${nextId == null ? styles.navDisabled : ''}`}
              onClick={() => nextId != null && openNewsDetail(nextId)}
              disabled={nextId == null}
              title="下一条 (→)"
            >
              ▶
            </button>
          </span>
          <span
            className={`${styles.bmBtn} ${bookmarked ? styles.bmActive : ''}`}
            title={isAuthenticated ? (bookmarked ? '取消收藏' : '收藏') : '登录后才能收藏'}
            onClick={() => {
              // 收藏需登录：未登录时弹出登录框而不执行收藏
              if (!isAuthenticated) {
                openLogin();
                return;
              }
              toggleBookmark(item.id);
            }}
          >
            {bookmarked ? '★' : '☆'}
          </span>
          <button className="ovl-close" onClick={closeDetail} aria-label="关闭">✕</button>
        </div>

        <div className={`${styles.body} ovl-body`}>
          <h2 className={styles.title}>{item.title}</h2>

          {item.summary && (
            <>
              <div className={styles.secLabel}>
                NEWS SUMMARY <span>/ 新闻摘要</span>
              </div>
              <div className={styles.summary}>{item.summary}</div>
            </>
          )}

          <div className={styles.meta}>
            <span><i>//</i>SOURCE: {item.countryCode}</span>
            <span><i>//</i>TIME: {item.time}</span>
            {item.publishedAt && <span><i>//</i>PUB: {item.publishedAt}</span>}
          </div>

          <div className={styles.actions}>
            {item.sourceUrl ? (
              <a href={item.sourceUrl} target="_blank" rel="noopener" className={styles.srcBtn}>
                查看来源 →
              </a>
            ) : (
              <span className={styles.noSrc}>// 暂无外部来源链接</span>
            )}
          </div>

          {related.length > 0 && (
            <>
              <div className={styles.secLabel}>
                RELATED <span>/ 相关新闻</span>
              </div>
              <div className={styles.relList}>
                {related.map((n, i) => (
                  <div
                    key={n.id}
                    className={styles.relItem}
                    onClick={() => openNewsDetail(n.id)}
                    title="点击查看该新闻详情"
                  >
                    <span className={styles.relIdx}>{String(i + 1).padStart(2, '0')}</span>
                    <span className={styles.relTitle}>{n.title}</span>
                    <span className={styles.relMeta}>{n.countryCode} · {n.time}</span>
                  </div>
                ))}
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
