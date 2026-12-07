import { useState, useRef, useEffect } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuthStore } from '@/stores/authStore';
import { useUiStore } from '@/stores/uiStore';
import { useNewsStore } from '@/stores/newsStore';
import { useT } from '@/i18n';
import styles from './UserDropdown.module.css';
import { toast } from '@/stores/toastStore';

export function UserDropdown() {
  const t = useT();
  const [visible, setVisible] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);
  const navigate = useNavigate();
  const username = useAuthStore((s) => s.username);
  const role = useAuthStore((s) => s.role);
  const profile = useAuthStore((s) => s.profile);
  const logout = useAuthStore((s) => s.logout);
  const setBookmarkFilter = useNewsStore((s) => s.setBookmarkFilter);
  const openNewsPanel = useUiStore((s) => s.openNewsPanel);

  useEffect(() => {
    function handleClickOutside(e: MouseEvent) {
      if (dropdownRef.current && !dropdownRef.current.contains(e.target as Node)) {
        setVisible(false);
      }
    }
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const handleLogout = async () => {
    await logout();
    setVisible(false);
    toast(t('logoutDone'));
    navigate('/');
  };

  return (
    <div ref={dropdownRef} className={styles.wrapper}>
      <button
        className={styles.trigger}
        onClick={() => setVisible(!visible)}
        title={username}
      >
        {profile?.avatarUrl ? (
          <img
            src={profile.avatarUrl}
            alt={username}
            className={styles.avatarImg}
          />
        ) : (
          '👤'
        )}
      </button>
      {visible && (
        <div className={styles.dropdown}>
          <div className={styles.item}>
            <span className={styles.username}>{username}</span>
            <span className={styles.role}> // {role}</span>
          </div>
          <div className={styles.itemDivider} />
          <div
            className={styles.item}
            onClick={() => {
              // 先 openNewsPanel（它会重置过滤器），再设置收藏过滤，否则会被立刻清掉
              openNewsPanel();
              setBookmarkFilter(true);
              setVisible(false);
            }}
          >
            {t('menuBookmarks')}
          </div>
          <div className={styles.itemDivider} />
          <Link
            to="/admin"
            className={styles.item}
            onClick={() => setVisible(false)}
          >
            {t('menuAdmin')}
          </Link>
          <Link
            to="/profile"
            className={styles.item}
            onClick={() => setVisible(false)}
          >
            {t('menuProfile')}
          </Link>
          <div className={styles.itemDivider} />
          <div className={styles.item} onClick={handleLogout}>
            {t('menuLogout')}
          </div>
        </div>
      )}
    </div>
  );
}
