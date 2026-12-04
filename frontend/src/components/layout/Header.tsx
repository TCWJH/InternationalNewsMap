import { useState, useEffect, useMemo } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useNewsStore } from '@/stores/newsStore';
import { useMapStore } from '@/stores/mapStore';
import { useAuthStore } from '@/stores/authStore';
import { authApi } from '@/api/client';
import { UserDropdown } from '@/components/auth/UserDropdown';
import { useBriefing } from '@/hooks/useBriefing';
import { useReadStore } from '@/stores/readStore';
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
  const toggleBriefing = useUiStore((s) => s.toggleBriefing);
  const openNewsPanel = useUiStore((s) => s.openNewsPanel);
  const selectedCountry = useMapStore((s) => s.selectedCountry);
  const selectCountry = useMapStore((s) => s.selectCountry);
  const { data: briefing } = useBriefing();
  const readNews = useReadStore((s) => s.readNews);

  // 简报里尚未读过的条数（点过详情即算已读；计数逻辑收敛在 readStore.unreadCount）
  const briefingUnread = useMemo(() => {
    if (!briefing || briefing.empty) return 0;
    const ids = new Set<number>();
    briefing.highlights.forEach((h) => h.newsIds.forEach((id) => ids.add(id)));
    briefing.sections.forEach((s) => s.events.forEach((e) => e.newsIds.forEach((id) => ids.add(id))));
    return useReadStore.getState().unreadCount([...ids]);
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

      <button
        className={`${styles.briefBtn} ${selectedCountry === 'GLOBAL' ? styles.globalActive : ''}`}
        onClick={() => { selectCountry('GLOBAL'); openNewsPanel(); }}
        title="全球流：无法归属单一国家的新闻（美联储降息、OpenAI 发模型、国际油价等）"
      >
        <span className={styles.briefIcon}>◍</span>
        <span className={styles.briefText}>全球</span>
      </button>

      <button className={styles.briefBtn} onClick={toggleBriefing} title="每日简报">
        <span className={styles.briefIcon}>▤</span>
        <span className={styles.briefText}>简报</span>
        {briefingUnread > 0 && <span className={styles.briefDot}>{briefingUnread}</span>}
      </button>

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
