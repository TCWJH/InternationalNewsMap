import { useUiStore, type LibraryTab } from '@/stores/uiStore';
import { useT } from '@/i18n';
import { FollowsView } from './FollowsView';
import { BookmarksView } from './BookmarksView';
import styles from './LibraryPanel.module.css';

const TABS: { key: LibraryTab; labelKey: 'libraryTabFollows' | 'libraryTabBookmarks'; sub: string }[] = [
  { key: 'follows', labelKey: 'libraryTabFollows', sub: 'FOLLOW' },
  { key: 'bookmarks', labelKey: 'libraryTabBookmarks', sub: 'BOOKMARK' },
];

/**
 * 关注与收藏合并面板：一个覆盖层，顶部标签在「关注频道 / 收藏新闻」间切换。
 * 打开时按 uiStore.libraryTab 定位；侧边栏入口 → 关注频道，顶栏 ☆ → 收藏新闻。
 */
export function LibraryPanel() {
  const t = useT();
  const isOpen = useUiStore((s) => s.isLibraryOpen);
  const libraryTab = useUiStore((s) => s.libraryTab);
  const openLibrary = useUiStore((s) => s.openLibrary);
  const closeLibrary = useUiStore((s) => s.closeLibrary);

  return (
    <div className={`ovl ${isOpen ? 'ovl-open' : 'ovl-hidden'}`}>
      <div className="ovl-header">
        <span className="ovl-title">{t('libraryTitle')}</span>
        <div className={styles.tabs}>
          {TABS.map(({ key, labelKey, sub }) => (
            <button
              key={key}
              type="button"
              className={`${styles.tab} ${libraryTab === key ? styles.tabActive : ''}`}
              onClick={() => openLibrary(key)}
            >
              {t(labelKey)}
              <span className={styles.tabSub}>{sub}</span>
            </button>
          ))}
        </div>
        <span className="ovl-stamp" />
        <button className="ovl-close" onClick={closeLibrary} title={t('close')}>
          ✕
        </button>
      </div>

      {libraryTab === 'follows' ? <FollowsView /> : <BookmarksView />}
    </div>
  );
}
