import { useState, useEffect } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useNewsStore } from '@/stores/newsStore';
import { useAuthStore } from '@/stores/authStore';
import { authApi } from '@/api/client';
import { UserDropdown } from '@/components/auth/UserDropdown';
import styles from './Header.module.css';

export function Header() {
  const [clock, setClock] = useState('');
  const [searchInput, setSearchInput] = useState('');
  const [onlineCount, setOnlineCount] = useState<number | null>(null);
  const openSearch = useUiStore((s) => s.openSearch);
  const setSearch = useNewsStore((s) => s.setSearch);
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const openLogin = useUiStore((s) => s.openLogin);
  const togglePlayback = useUiStore((s) => s.togglePlayback);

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

  // 轮询在线用户数（每 60 秒一次）
  useEffect(() => {
    let cancelled = false;
    const fetchOnline = async () => {
      try {
        const res = await authApi.getOnline();
        if (!cancelled) setOnlineCount(res.data.onlineCount);
      } catch {
        if (!cancelled) setOnlineCount(null);
      }
    };
    fetchOnline();
    const timer = setInterval(fetchOnline, 60000);
    return () => {
      cancelled = true;
      clearInterval(timer);
    };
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
      <div className={styles.logo}>NEWSMAP</div>
      <span className={styles.logoSub}>GLOBAL INTELLIGENCE</span>

      <div className={styles.searchBox}>
        <span className={styles.searchIcon}>⌕</span>
        <input
          type="text"
          placeholder="搜索新闻... (Ctrl+K)"
          value={searchInput}
          onChange={(e) => setSearchInput(e.target.value)}
          onKeyDown={handleKeyDown}
        />
      </div>

      {onlineCount !== null && (
        <div className={styles.onlineBadge} title="当前在线用户数">
          <span className={styles.onlineDot} />
          <span className={styles.onlineText}>ONLINE {onlineCount}</span>
        </div>
      )}

      <button className={styles.playbackBtn} onClick={togglePlayback} title="历史回放">
        ⏪
      </button>

      <div className={styles.clock}>{clock}</div>

      <div className={styles.userSection}>
        {isAuthenticated ? (
          <UserDropdown />
        ) : (
          <button
            className={styles.avatar}
            onClick={openLogin}
            title="登录"
          >
            ?
          </button>
        )}
      </div>
    </header>
  );
}
