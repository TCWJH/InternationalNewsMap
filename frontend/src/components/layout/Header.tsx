import { useState, useEffect, useMemo } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useNewsStore } from '@/stores/newsStore';
import { useMapStore } from '@/stores/mapStore';
import { useAuthStore } from '@/stores/authStore';
import { useThemeStore } from '@/stores/themeStore';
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
  const openOverview = useUiStore((s) => s.openOverview);
  const selectCountry = useMapStore((s) => s.selectCountry);
  // 亮/暗主题：订阅 theme 触发图标重渲染，toggle 持久化到 localStorage
  const theme = useThemeStore((s) => s.theme);
  const toggleTheme = useThemeStore((s) => s.toggle);
  const { data: briefing } = useBriefing();
  const readNews = useReadStore((s) => s.readNews);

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
          placeholder="搜索条目：新闻、国家、分类..."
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
          title="全球流：无法归属单一国家的新闻（美联储降息、OpenAI 发模型、国际油价等）"
        >
          ◍
        </button>
        <button className={styles.iconBtn} onClick={togglePlayback} title="历史回放">
          ⏪
        </button>
        <button className={styles.iconBtn} onClick={toggleBriefing} title="每日简报">
          ▤
          {briefingUnread > 0 && <span className={styles.iconDot}>{briefingUnread > 99 ? '99+' : briefingUnread}</span>}
        </button>
        <button className={styles.iconBtn} onClick={toggleBookmarkCenter} title="收藏中心">
          ☆
          {bookmarkCount > 0 && <span className={styles.iconDot}>{bookmarkCount > 99 ? '99+' : bookmarkCount}</span>}
        </button>
        <button
          className={styles.iconBtn}
          onClick={toggleTheme}
          title={theme === 'dark' ? '切换亮色主题' : '切换暗色主题'}
        >
          {theme === 'dark' ? '☾' : '☀'}
        </button>
      </div>

      <div className={styles.statusCol}>
        <span className={styles.clock}>{clock}</span>
      </div>

      <div className={styles.userSection}>
        {isAuthenticated ? (
          <UserDropdown />
        ) : (
          <button className={styles.loginBtn} onClick={openLogin} title="登录">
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
            <span>登录</span>
          </button>
        )}
      </div>
    </header>
  );
}
