import { useState, useEffect } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useNewsStore } from '@/stores/newsStore';
import styles from './PlaybackControls.module.css';

export function PlaybackControls() {
  const isActive = useUiStore((s) => s.isPlaybackActive);
  const togglePlayback = useUiStore((s) => s.togglePlayback);
  const setPlaybackDate = useNewsStore((s) => s.setPlaybackDate);
  const [dayOffset, setDayOffset] = useState(0);
  const [isPlaying, setIsPlaying] = useState(false);

  // 计算日期
  const targetDate = new Date();
  targetDate.setDate(targetDate.getDate() - dayOffset);
  const dateStr = targetDate.toISOString().substring(0, 10);

  // 同步日期到 store，让 useAllNews 自动切换历史数据
  useEffect(() => {
    if (isActive) {
      setPlaybackDate(dateStr);
    }
  }, [isActive, dateStr, setPlaybackDate]);

  // 关闭时清除 playbackDate
  const handleClose = () => {
    setPlaybackDate(null);
    setIsPlaying(false);
    togglePlayback();
  };

  // 播放动画
  useEffect(() => {
    if (!isPlaying) return;
    const timer = setInterval(() => {
      setDayOffset((prev) => (prev >= 30 ? 0 : prev + 1));
    }, 2000);
    return () => clearInterval(timer);
  }, [isPlaying]);

  if (!isActive) return null;

  return (
    <div className={`${styles.controls} ${isActive ? styles.visible : ''}`}>
      <span className={styles.dateLabel}>{dateStr}</span>
      <input
        type="range"
        className={styles.slider}
        min={0}
        max={30}
        value={dayOffset}
        onChange={(e) => setDayOffset(parseInt(e.target.value))}
      />
      <button
        className={`${styles.btn} ${isPlaying ? styles.active : ''}`}
        onClick={() => setIsPlaying(!isPlaying)}
      >
        {isPlaying ? '■ STOP' : '▶ PLAY'}
      </button>
      <button className={styles.btn} onClick={handleClose}>
        CLOSE
      </button>
    </div>
  );
}
