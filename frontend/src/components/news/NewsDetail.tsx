import { useUiStore } from '@/stores/uiStore';
import { useNewsItem } from '@/hooks/useNewsData';
import { useNewsStore } from '@/stores/newsStore';
import styles from './NewsDetail.module.css';

export function NewsDetail() {
  const isOpen = useUiStore((s) => s.isNewsDetailOpen);
  const newsDetailId = useUiStore((s) => s.newsDetailId);
  const closeDetail = useUiStore((s) => s.closeNewsDetail);
  const toggleBookmark = useNewsStore((s) => s.toggleBookmark);
  const isBookmarked = useNewsStore((s) => s.isBookmarked);

  const { data: item } = useNewsItem(isOpen ? newsDetailId : null);

  if (!isOpen || !item) return null;

  const tagClass =
    item.tag === 'TECH' ? styles.tagTech :
    item.tag === 'ECONOMY' ? styles.tagEconomy : styles.tagEnergy;

  const sevClass =
    item.severity === 'CRIT' ? styles.sevCrit :
    item.severity === 'WARN' ? styles.sevWarn : styles.sevStbl;

  const bookmarked = isBookmarked(item.id);

  return (
    <div className={`${styles.overlay} ${isOpen ? styles.open : ''}`} onClick={closeDetail}>
      <div className={styles.detail} onClick={(e) => e.stopPropagation()}>
        <div className={styles.detailHeader}>
          <span className={`${styles.detailTag} ${tagClass}`}>{item.tag}</span>
          <span className={`${styles.detailSev} ${sevClass}`}>{item.severity}</span>
          <span
            className={styles.bookmarkBtn}
            onClick={() => toggleBookmark(item.id)}
          >
            {bookmarked ? '★' : '☆'}
          </span>
          <span className={styles.closeBtn} onClick={closeDetail}>✕</span>
        </div>
        <div className={styles.detailTitle}>{item.title}</div>
        <div className={styles.detailMeta}>
          <span>{item.countryCode}</span>
          <span>{item.time}</span>
          {item.publishedAt && <span>{item.publishedAt}</span>}
        </div>
        {item.sourceUrl && (
          <a href={item.sourceUrl} target="_blank" rel="noopener" className={styles.detailLink}>
            查看来源 →
          </a>
        )}
      </div>
    </div>
  );
}