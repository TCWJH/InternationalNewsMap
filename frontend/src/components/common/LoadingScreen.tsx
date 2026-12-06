import { useState, useEffect, useRef } from 'react';
import { useUiStore } from '@/stores/uiStore';
import styles from './LoadingScreen.module.css';

/**
 * 开屏动画 — 严格复刻终末地官网 __00-Loading 组件（扒取的真实 CSS/JS 参数）：
 *   container #141414；背景图 boot-bg.jpg（官网原始等高线地形图）blur 随进度 8→0px
 *   Logo 白色方块 left:64.45% top:30.7%，尺寸 264×268px@2560（10.3vw）
 *   moreDeco（黄三角 + deco 点阵 + 分隔线 + 标语）left:64.45% top:66%
 *   进度：左侧 20px 黄竖条从上往下填充，数字沿竖条右侧 top=progress% 下移（tween .5s）
 *   离场：opacity 1s delay 1.4s
 * 文案为本项目世界新闻主题，视觉结构/动效/资源对齐官网。
 */
export function LoadingScreen() {
  const isVisible = useUiStore((s) => s.isLoadingScreenVisible);
  const hide = useUiStore((s) => s.hideLoadingScreen);
  const [progress, setProgress] = useState(0);
  const [hidden, setHidden] = useState(false);
  const valueRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!isVisible) return;
    // 卡顿根因是每帧 JS 重算全屏 blur，已改为纯 CSS animation（见 module.css）。
    // 进度间隔保持 60ms，与 blur 动画(1.8s)同步走完；数字/竖条由 CSS transition 平滑跟随。
    const timer = setInterval(() => {
      setProgress((prev) => {
        const next = prev + Math.floor(Math.random() * 6) + 1;
        return next >= 100 ? 100 : next;
      });
    }, 60);
    return () => clearInterval(timer);
  }, [isVisible]);

  useEffect(() => {
    if (progress < 100) return;
    if (valueRef.current) valueRef.current.textContent = '100';
    // 到 100% 后短暂停留即开始淡出；hide 时机与 leaving 动画时长(0.6s)对齐，避免淡出没播完就硬切卸载。
    const t1 = setTimeout(() => setHidden(true), 350);
    const t2 = setTimeout(() => hide(), 350 + 600);
    return () => { clearTimeout(t1); clearTimeout(t2); };
  }, [progress, hide]);

  if (!isVisible && hidden) return null;

  return (
    <div className={`${styles.container} ${hidden ? styles.leaving : ''}`}>
      {/* 官网原始等高线地形背景：模糊度递减改为 CSS animation（8→0px），不随每帧 progress 重算 filter，避免掉帧 */}
      <div className={styles.bg} />

      {/* 官网 Logo 结构：白色艺术字直接压底（无白框）+ 右下角实心白色方块内嵌深色英文 */}
      <div className={styles.logo}>
        <div className={styles.logoSeries}>国际新闻地图</div>
        <div className={styles.titleMain}>
          <div className={styles.titleRow1}>寰宇</div>
          <div className={styles.titleRow2}>
            <span className={styles.titleChar}>志</span>
            <div className={styles.sideBlock}>
              <span>GLOBAL</span>
              <span>CHRONICLE</span>
            </div>
          </div>
        </div>
      </div>

      {/* 官网 moreDeco：left 64.45% / top 66% —— 黄三角 + deco 点阵 + 分隔线 + 标语 */}
      <div className={styles.moreDeco}>
        <span className={styles.triangles} aria-hidden="true" />
        <div className={styles.decoRow}>
          <span className={styles.deco} aria-hidden="true" />
          <span className={styles.subText}>WORLD NEWS · LIVE FEED</span>
        </div>
        <div className={styles.divider} />
        <div className={styles.slogan}>OVER THE WORLD / INTO THE NEWS</div>
      </div>

      {/* 官网 progress：左侧 20px 竖条 + 数字 top=progress% 沿条下移 */}
      <div className={styles.progress}>
        <div className={styles.progressBar} style={{ height: `${progress}%` }} />
        <div className={styles.progressText} style={{ top: `${progress}%` }}>
          <div className={styles.core}>
            <div className={styles.tick} />
            <div className={styles.valueRow}>
              <div className={styles.value} ref={valueRef}>{progress}</div>
              <div className={styles.symbol}>%</div>
            </div>
            <div className={styles.loadingText}>loading...</div>
          </div>
        </div>
      </div>
    </div>
  );
}
