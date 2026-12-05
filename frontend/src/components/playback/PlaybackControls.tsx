import { useState, useEffect } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useNewsStore } from '@/stores/newsStore';
import styles from './PlaybackControls.module.css';

/** 本地时区 yyyy-MM-dd（toISOString 是 UTC，东八区凌晨会偏到「昨天」） */
const localDateStr = (d: Date) => {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
};

/**
 * 历史回放控件：支持「按日 / 按周」两种粒度。
 * 后端 /news/history 返回的是截至指定日期的累积快照，
 * 因此按周回放只是把滑杆步长改为 7 天（展示该周结束时世界的样子），无需后端配合。
 */
export function PlaybackControls() {
  const isActive = useUiStore((s) => s.isPlaybackActive);
  const togglePlayback = useUiStore((s) => s.togglePlayback);
  const setPlaybackDate = useNewsStore((s) => s.setPlaybackDate);
  const [granularity, setGranularity] = useState<'day' | 'week'>('day');
  const [offset, setOffset] = useState(0); // 按日：天数；按周：周数
  const [isPlaying, setIsPlaying] = useState(false);

  const stepDays = granularity === 'day' ? 1 : 7;
  const maxOffset = granularity === 'day' ? 30 : 12;

  // 计算目标日期（快照截止日）
  const targetDate = new Date();
  targetDate.setDate(targetDate.getDate() - offset * stepDays);
  const dateStr = localDateStr(targetDate);

  // 按周模式展示日期范围（周起始 ~ 截止日）
  const rangeLabel = (() => {
    if (granularity !== 'week') return dateStr;
    const start = new Date(targetDate);
    start.setDate(start.getDate() - 6);
    return `${localDateStr(start)} ~ ${dateStr}`;
  })();

  // 粒度切换时把 offset 归零，避免「第 20 周」这类越界值
  const handleGranularity = (g: 'day' | 'week') => {
    setGranularity(g);
    setOffset(0);
  };

  // 同步日期到 store，让 useAllNews 自动切换历史数据
  useEffect(() => {
    if (isActive) {
      setPlaybackDate(dateStr);
    }
  }, [isActive, dateStr, setPlaybackDate]);

  // 关闭时清除 playbackDate（日期清理已收敛进 uiStore.togglePlayback，任何关闭途径都生效）
  const handleClose = () => {
    setIsPlaying(false);
    togglePlayback();
  };

  // 兜底：无论从哪条路径退出回放（Esc/Header 按钮），重置播放动画与滑杆位置
  // （渲染期调整模式，避免 effect 内同步 setState）
  const [wasActive, setWasActive] = useState(isActive);
  if (wasActive !== isActive) {
    setWasActive(isActive);
    if (!isActive) {
      setIsPlaying(false);
      setOffset(0);
    }
  }

  // 播放动画
  useEffect(() => {
    if (!isPlaying) return;
    const timer = setInterval(() => {
      setOffset((prev) => (prev >= maxOffset ? 0 : prev + 1));
    }, granularity === 'day' ? 2000 : 4000);
    return () => clearInterval(timer);
  }, [isPlaying, maxOffset, granularity]);

  if (!isActive) return null;

  return (
    <div className={`${styles.controls} ${isActive ? styles.visible : ''}`}>
      <div className={styles.granularity}>
        <button
          className={`${styles.granBtn} ${granularity === 'day' ? styles.granActive : ''}`}
          onClick={() => handleGranularity('day')}
        >
          日
        </button>
        <button
          className={`${styles.granBtn} ${granularity === 'week' ? styles.granActive : ''}`}
          onClick={() => handleGranularity('week')}
        >
          周
        </button>
      </div>
      <span className={styles.dateLabel}>{rangeLabel}</span>
      <input
        type="range"
        className={styles.slider}
        min={0}
        max={maxOffset}
        value={offset}
        onChange={(e) => setOffset(parseInt(e.target.value))}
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
