import { useState, useEffect, useMemo } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useNewsStore } from '@/stores/newsStore';
import { useMapStore } from '@/stores/mapStore';
import { useAuthStore } from '@/stores/authStore';
import { useThemeStore } from '@/stores/themeStore';
import { useT } from '@/i18n';
import { UserDropdown } from '@/components/auth/UserDropdown';
import { useBriefing } from '@/hooks/useBriefing';
import { useReadStore } from '@/stores/readStore';
import styles from './Header.module.css';

export function Header() {
  const [clock, setClock] = useState('');
  const [searchInput, setSearchInput] = useState('');
  const openSearch = useUiStore((s) => s.openSearch);
  const setSearch = useNewsStore((s) => s.setSearch);
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const openLogin = useUiStore((s) => s.openLogin);
  const togglePlayback = useUiStore((s) => s.togglePlayback);
  const toggleBriefing = useUiStore((s) => s.toggleBriefing);
  const toggleBookmarkCenter = useUiStore((s) => s.toggleBookmarkCenter);
  const bookmarkCount = useNewsStore((s) => s.bookmarkedIds.size);
  const toggleSettings = useUiStore((s) => s.toggleSettings);
  const openOverview = useUiStore((s) => s.openOverview);
  const selectCountry = useMapStore((s) => s.selectCountry);
  // 亮/暗主题：订阅 theme 触发图标重渲染，toggle 持久化到 localStorage
  const theme = useThemeStore((s) => s.theme);
  const toggleTheme = useThemeStore((s) => s.toggle);
  const { data: briefing } = useBriefing();
  const readNews = useReadStore((s) => s.readNews);
  const t = useT();

  // 简报里尚未读过的条数（点过详情即算已读；直接比对 readNews 使其成为真实依赖）
  const briefingUnread = useMemo(() => {
    if (!briefing || briefing.empty) return 0;
    const ids = new Set<number>();
    briefing.highlights.forEach((h) => h.newsIds.forEach((id) => ids.add(id)));
    briefing.sections.forEach((s) => s.events.forEach((e) => e.newsIds.forEach((id) => ids.add(id))));
    return [...ids].filter((id) => readNews[String(id)] === undefined).length;
  }, [briefing, readNews]);

  useEffect(() => {
    const update = () => {
      const now = new Date();
      const pad = (n: number) => n.toString().padStart(2, '0');
      setClock(
        `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())} ` +
        `${pad(now.getHours())}:${pad(now.getMinutes())}:${pad(now.getSeconds())}`
      );
    };
    update();
    const timer = setInterval(update, 1000);
    return () => clearInterval(timer);
  }, []);

  const handleSearch = () => {
    const keyword = searchInput.trim();
    if (!keyword) return;
    setSearch(keyword);
    openSearch();
  };

  const handleKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === 'Enter') handleSearch();
  };

  return (
    <header className={styles.header}>
      <div className={styles.logoWrap}>
        <span className={styles.logo}>NEWSMAP</span>
        <span className={styles.logoSub}>GLOBAL INTELLIGENCE</span>
      </div>

      <div className={styles.searchBox}>
        <span className={styles.searchIcon}>⌕</span>
        <input
          type="text"
          placeholder={t('searchPlaceholder')}
          value={searchInput}
          onChange={(e) => setSearchInput(e.target.value)}
          onKeyDown={handleKeyDown}
        />
        <kbd className={styles.searchKbd}>/</kbd>
      </div>

      {/* 功能图标组（fz.wiki 顶栏风格：无框图标 + 分组细分隔线） */}
      <div className={styles.iconGroup}>
        <button
          className={styles.iconBtn}
          onClick={() => { selectCountry('GLOBAL'); openOverview({ mode: 'region', key: 'GLOBAL' }); }}
          title={t('globalFeed')}
        >
          ◍
        </button>
        <button className={styles.iconBtn} onClick={togglePlayback} title={t('playback')}>
          ⏪
        </button>
        <button className={styles.iconBtn} onClick={toggleBriefing} title={t('dailyBriefing')}>
          ▤
          {briefingUnread > 0 && <span className={styles.iconDot}>{briefingUnread > 99 ? '99+' : briefingUnread}</span>}
        </button>
        <button className={styles.iconBtn} onClick={toggleBookmarkCenter} title={t('bookmarkCenter')}>
          ☆
          {bookmarkCount > 0 && <span className={styles.iconDot}>{bookmarkCount > 99 ? '99+' : bookmarkCount}</span>}
        </button>
        <button
          className={styles.iconBtn}
          onClick={toggleTheme}
          title={theme === 'dark' ? t('toggleTheme') : t('toggleThemeDark')}
        >
          {theme === 'dark' ? '☾' : '☀'}
        </button>
      </div>

      <div className={styles.statusCol}>
        <span className={styles.clock}>{clock}</span>
      </div>

      {/* 设置入口（齿轮）：时间与登录之间，打开偏好设置覆盖层（语言/主题） */}
      <div className={styles.userSection}>
        <button className={styles.iconBtn} onClick={toggleSettings} title={t('settings')}>
          <svg
            width="16"
            height="16"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
            aria-hidden
          >
            <circle cx="12" cy="12" r="3" />
            <path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09a1.65 1.65 0 0 0-1-1.51 1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09a1.65 1.65 0 0 0 1.51-1 1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33h.01a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82v.01a1.65 1.65 0 0 0 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z" />
          </svg>
        </button>
      </div>

      <div className={styles.userSection}>
        {isAuthenticated ? (
          <UserDropdown />
        ) : (
          <button className={styles.loginBtn} onClick={openLogin} title={t('login')}>
            <svg
              className={styles.loginIcon}
              width="15"
              height="15"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2.2"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden
            >
              <circle cx="12" cy="7.5" r="4" />
              <path d="M4.5 20.5c0-3.8 3.4-6.3 7.5-6.3s7.5 2.5 7.5 6.3" />
            </svg>
            <span>{t('login')}</span>
          </button>
        )}
      </div>
    </header>
  );
}
