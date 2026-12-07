/**
 * 悬浮情报框（纯展示）：位置/翻转由 useMapHover 计算，内容为国家或大洲情报。
 * 始终渲染占位节点，仅通过 visible/flip class 控制显隐与翻转，保持过渡动画。
 */
import type { CSSProperties } from 'react';
import { useT } from '@/i18n';
import styles from './WorldMap.module.css';
import type { PopupData, PopupPos } from './worldMapTypes';

interface MapPopupProps {
  pos: PopupPos | null;
  data: PopupData | null;
}

export function MapPopup({ pos, data }: MapPopupProps) {
  const t = useT();
  return (
    <div
      className={`${styles.popup} ${pos ? styles.visible : ''} ${pos?.flipX ? styles.popupFlipX : ''} ${pos?.flipY ? styles.popupFlipY : ''}`}
      style={{ left: pos?.x ?? 0, top: pos?.y ?? 0, '--popup-accent': data?.color } as CSSProperties}
    >
      <div className={styles.popupName}>{data?.name}</div>
      {data?.nameCn && <div className={styles.popupCn}>{data.nameCn}</div>}
      <div className={styles.popupCount}>{t('mapNewsCount', { n: data?.count ?? 0 })}</div>
      {data?.modeLine && (
        <div className={styles.popupMode}>{data.modeLine}</div>
      )}
      <div className={styles.popupHint}>
        {data?.isContinent ? t('mapContinentHint') : t('mapClickHint')}
      </div>
    </div>
  );
}
