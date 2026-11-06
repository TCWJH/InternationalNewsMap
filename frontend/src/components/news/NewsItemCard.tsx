import { useNewsStore } from '@/stores/newsStore';
import { useReadStore } from '@/stores/readStore';
import { useUiStore } from '@/stores/uiStore';
import type { NewsItemDTO } from '@/types';
import styles from './NewsItemCard.module.css';

interface Props {
  item: NewsItemDTO;
}

export function NewsItemCard({ item }: Props) {
  const toggleBookmark = useNewsStore((s) => s.toggleBookmark);
  // 细粒度订阅：只关注本条的收藏状态，isBookmarked 函数引用变化不会触发重渲染
  const bookmarked = useNewsStore((s) => s.bookmarkedIds.has(item.id));
  const openNewsDetail = useUiStore((s) => s.openNewsDetail);
  const read = useReadStore((s) => s.readNews[String(item.id)] !== undefined);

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
      onClick={() => openNewsDetail(item.id)}
    >
      <div className={styles.header}>
        <span className={`${styles.tag} ${tagClass}`}>{item.tag}</span>
        <span className={`${styles.severity} ${sevClass}`}>{item.severity}</span>
        {read && <span className={styles.readTag}>已读</span>}
        <span
          className={`${styles.bookmarkBtn} ${bookmarked ? styles.active : ''}`}
          onClick={(e) => {
            e.stopPropagation();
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