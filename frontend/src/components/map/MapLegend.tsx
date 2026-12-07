/**
 * 着色模式图例：随 heatmap/density/population/gdp 模式切换显示对应色带。
 * 所有层级可见（world 层级国家也有热力着色）。
 */
import { useT } from '@/i18n';
import type { RiskMapMode } from '@/stores/mapStore';
import styles from './WorldMap.module.css';

export function MapLegend({ mode }: { mode: RiskMapMode }) {
  const t = useT();
  if (mode === 'population' || mode === 'gdp') {
    const isPop = mode === 'population';
    return (
      <div className={styles.legend}>
        <div className={styles.legendTitle}>{isPop ? t('legendPopulation') : t('legendGdp')}</div>
        <div
          className={styles.legendBar}
          style={{
            background: isPop
              ? 'linear-gradient(90deg, rgba(242, 204, 0, 0.06), rgba(242, 204, 0, 0.45))'
              : 'linear-gradient(90deg, rgba(255, 165, 87, 0.06), rgba(255, 165, 87, 0.45))',
          }}
        />
        <div className={styles.legendLabels}>
          <span>{isPop ? '100万' : '$10B'}</span>
          <span>{isPop ? '15亿' : '$25T'}</span>
        </div>
      </div>
    );
  }
  const items =
    mode === 'heatmap'
      ? [
          { c: 'rgba(63, 185, 80, 0.55)', l: '低' },
          { c: 'rgba(210, 153, 34, 0.55)', l: '中' },
          { c: 'rgba(248, 81, 73, 0.4)', l: '高' },
          { c: 'rgba(248, 81, 73, 0.75)', l: '极高' },
        ]
      : [
          { c: 'rgba(63, 185, 80, 0.55)', l: '≤3' },
          { c: 'rgba(210, 153, 34, 0.55)', l: '4-8' },
          { c: 'rgba(248, 81, 73, 0.4)', l: '9-15' },
          { c: 'rgba(248, 81, 73, 0.75)', l: '>15' },
        ];
  return (
    <div className={styles.legend}>
      <div className={styles.legendTitle}>
        {mode === 'heatmap' ? t('legendRisk') : t('legendDensity')}
      </div>
      <div className={styles.legendSwatches}>
        {items.map((it) => (
          <span key={it.l} className={styles.legendItem}>
            <i className={styles.legendSwatch} style={{ background: it.c }} />
            {it.l}
          </span>
        ))}
      </div>
    </div>
  );
}
