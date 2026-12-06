import { useNewsStore } from '@/stores/newsStore';
import { useReadStore } from '@/stores/readStore';
import { useUiStore } from '@/stores/uiStore';
import { useAuthStore } from '@/stores/authStore';
import { useT } from '@/i18n';
import type { NewsItemDTO } from '@/types';
import styles from './NewsItemCard.module.css';

interface Props {
  item: NewsItemDTO;
  /** 所在列表的显示顺序：详情 ← → 按此顺序切换（不传则退回全量新闻） */
  queue?: number[];
}

export function NewsItemCard({ item, queue }: Props) {
  const toggleBookmark = useNewsStore((s) => s.toggleBookmark);
  // 细粒度订阅：只关注本条的收藏状态，isBookmarked 函数引用变化不会触发重渲染
  const bookmarked = useNewsStore((s) => s.bookmarkedIds.has(item.id));
  const openNewsDetail = useUiStore((s) => s.openNewsDetail);
  const openLogin = useUiStore((s) => s.openLogin);
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const read = useReadStore((s) => s.readNews[String(item.id)] !== undefined);
  const t = useT();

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
    <div
      className={`${styles.item} ${read ? styles.itemRead : ''}`}
      onClick={() => openNewsDetail(item.id, queue)}
    >
      <div className={styles.header}>
        <span className={`${styles.tag} ${tagClass}`}>{item.tag}</span>
        <span className={`${styles.severity} ${sevClass}`}>{item.severity}</span>
        {read && <span className={styles.readTag}>{t('itemRead')}</span>}
        <span
          className={`${styles.bookmarkBtn} ${bookmarked ? styles.active : ''}`}
          title={isAuthenticated ? (bookmarked ? t('bookmarkRemove') : t('bookmarkAdd')) : t('bookmarkNeedLogin')}
          onClick={(e) => {
            e.stopPropagation();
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
      </div>
      <div className={styles.title}>{item.title}</div>
      {item.summary && <div className={styles.summary}>{item.summary}</div>}
      <div className={styles.meta}>{item.time}</div>
    </div>
  );
}