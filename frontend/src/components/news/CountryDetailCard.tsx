import type { CountryDTO } from '@/types';
import { useT } from '@/i18n';
import styles from './CountryDetailCard.module.css';

interface Props {
  country: CountryDTO;
}

export function CountryDetailCard({ country }: Props) {
  const t = useT();
  const riskScore = country.riskScore ?? 0;
  const riskClass =
    riskScore >= 40 ? styles.riskHigh :
    riskScore >= 20 ? styles.riskMid : styles.riskLow;

  return (
    <div className={styles.card}>
      <div className={styles.flagRow}>
        {country.flagEmoji && <span className={styles.flag}>{country.flagEmoji}</span>}
        <span className={styles.nameEn}>{country.nameEn}</span>
      </div>
      <div className={styles.infoGrid}>
        {country.capitalCity && (
          <div className={styles.infoItem}>
            <span className={styles.infoLabel}>{t('capCapital')}</span>
            <span className={styles.infoValue}>{country.capitalCity}</span>
          </div>
        )}
        {country.population && (
          <div className={styles.infoItem}>
            <span className={styles.infoLabel}>{t('capPopulation')}</span>
            <span className={styles.infoValue}>
              {(country.population / 1e6).toFixed(1)}M
            </span>
          </div>
        )}
        {country.gdpBillions && (
          <div className={styles.infoItem}>
            <span className={styles.infoLabel}>{t('capGdp')}</span>
            <span className={styles.infoValue}>${country.gdpBillions.toFixed(0)}B</span>
          </div>
        )}
        {/* 全球流不是国家，没有风险分可比，显示 0/100 会误导 */}
        {!country.global && country.riskScore != null && (
          <div className={styles.infoItem}>
            <span className={styles.infoLabel}>{t('capRisk')}</span>
            <span className={`${styles.infoValue} ${riskClass}`}>
              {country.riskScore}/100
            </span>
          </div>
        )}
      </div>
    </div>
  );
}
