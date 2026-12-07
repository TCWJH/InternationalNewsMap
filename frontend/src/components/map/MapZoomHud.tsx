/**
 * 缩放层级指示器：WORLD / CONTINENT / COUNTRY 三格 + 复位按钮
 * （左上角，避免被右侧新闻面板遮挡）。
 */
import { useT } from '@/i18n';
import styles from './WorldMap.module.css';
import type { LodLevel } from './worldMapUtils';

const HUD_LEVELS = ['world', 'continent', 'country'] as const;

interface MapZoomHudProps {
  lod: LodLevel;
  onReset: () => void;
}

export function MapZoomHud({ lod, onReset }: MapZoomHudProps) {
  const t = useT();
  return (
    <div className={styles.zoomHud}>
      {HUD_LEVELS.map((l) => (
        <span key={l} className={`${styles.zoomCell} ${lod === l ? styles.zoomCellActive : ''}`}>
          {l === 'world' ? t('hudWorld') : l === 'continent' ? t('hudContinent') : t('hudCountry')}
        </span>
      ))}
      <button className={styles.zoomReset} onClick={onReset} title={t('resetView')}>
        {t('hudReset')}
      </button>
    </div>
  );
}
