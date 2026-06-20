import { useState, useEffect } from 'react';
import { useUiStore } from '@/stores/uiStore';
import styles from './LoadingScreen.module.css';

export function LoadingScreen() {
  const isVisible = useUiStore((s) => s.isLoadingScreenVisible);
  const hide = useUiStore((s) => s.hideLoadingScreen);
  const [progress, setProgress] = useState(0);
  const [hidden, setHidden] = useState(false);

  useEffect(() => {
    if (!isVisible) return;

    const timer = setInterval(() => {
      setProgress((prev) => {
        const next = prev + Math.floor(Math.random() * 12) + 1;
        if (next >= 100) {
          clearInterval(timer);
          setTimeout(() => {
            setHidden(true);
            hide();
          }, 600);
          return 100;
        }
        return next;
      });
    }, 60);

    return () => clearInterval(timer);
  }, [isVisible, hide]);

  if (!isVisible && hidden) return null;

  return (
    <div className={`${styles.loadingScreen} ${hidden ? styles.hidden : ''}`}>
      <div className={styles.logo}>NEWSMAP</div>
      <div className={styles.subtitle}>GLOBAL INTELLIGENCE SYSTEM</div>
      <div className={styles.progressTrack}>
        <div className={styles.progressFill} style={{ width: `${progress}%` }} />
      </div>
      <div className={styles.percent}>{progress}%</div>
    </div>
  );
}