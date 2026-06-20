import { useNewsStore } from '@/stores/newsStore';
import { useUiStore } from '@/stores/uiStore';
import type { NewsItemDTO } from '@/types';
import styles from './NewsItemCard.module.css';

interface Props {
  item: NewsItemDTO;
}

export function NewsItemCard({ item }: Props) {
  const toggleBookmark = useNewsStore((s) => s.toggleBookmark);
  const isBookmarked = useNewsStore((s) => s.isBookmarked);
  const openNewsDetail = useUiStore((s) => s.openNewsDetail);
  const bookmarked = isBookmarked(item.id);

  const tagClass =
    item.tag === 'TECH' ? styles.tagTech :
    item.tag === 'ECONOMY' ? styles.tagEconomy : styles.tagEnergy;

  const sevClass =
    item.severity === 'CRIT' ? styles.sevCrit :
    item.severity === 'WARN' ? styles.sevWarn : styles.sevStbl;

  return (
    <div className={styles.item} onClick={() => openNewsDetail(item.id)}>
      <div className={styles.header}>
        <span className={`${styles.tag} ${tagClass}`}>{item.tag}</span>
        <span className={`${styles.severity} ${sevClass}`}>{item.severity}</span>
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
      <div className={styles.meta}>{item.time}</div>
    </div>
  );
}