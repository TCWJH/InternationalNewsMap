/**
 * 国家筹码条：非 world 层级显示当前大洲有新闻的国家（按条数降序），
 * 解决欧洲等区域小国难以点中的问题。
 */
import { useT, type I18nKey } from '@/i18n';
import type { CountryLayerDTO, CountryRiskDTO } from '@/types';
import styles from './WorldMap.module.css';
import type { ChipItem } from './worldMapTypes';

interface MapChipBarProps {
  continentKey: string;
  items: ChipItem[];
  riskMapData: Record<string, CountryRiskDTO>;
  layerData: Record<string, CountryLayerDTO>;
  onSelect: (country: string) => void;
}

export function MapChipBar({ continentKey, items, riskMapData, layerData, onSelect }: MapChipBarProps) {
  const t = useT();
  return (
    <div className={styles.chipBar}>
      <span className={styles.chipBarLabel}>
        {t(('region' + continentKey[0].toUpperCase() + continentKey.slice(1)) as I18nKey)}
      </span>
      <div className={styles.chipTrack}>
        {items.map(([name, count]) => {
          const cn = riskMapData[name]?.nameCn || layerData[name]?.nameCn || name;
          return (
            <button
              key={name}
              className={styles.chip}
              onClick={() => onSelect(name)}
              title={t('chipsNewsCount', { cn, n: count })}
            >
              {cn}
              <span className={styles.chipCount}>{count}</span>
            </button>
          );
        })}
      </div>
    </div>
  );
}
