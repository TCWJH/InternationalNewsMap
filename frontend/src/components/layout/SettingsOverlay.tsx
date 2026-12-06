import { useUiStore } from '@/stores/uiStore';
import { useSettingsStore } from '@/stores/settingsStore';
import { useThemeStore } from '@/stores/themeStore';
import { useT } from '@/i18n';
import styles from './SettingsOverlay.module.css';

/** 偏好设置覆盖层（fz.wiki 偏好设置风格）：语言（中/英）+ 主题（深/浅），仅存当前浏览器 */
export function SettingsOverlay() {
  const isOpen = useUiStore((s) => s.isSettingsOpen);
  const closeSettings = useUiStore((s) => s.closeSettings);
  const lang = useSettingsStore((s) => s.lang);
  const setLang = useSettingsStore((s) => s.setLang);
  const theme = useThemeStore((s) => s.theme);
  const setTheme = useThemeStore((s) => s.set);
  const t = useT();

  if (!isOpen) return null;

  return (
    <div className={styles.overlay} onClick={closeSettings}>
      <div className={styles.panel} onClick={(e) => e.stopPropagation()}>
        <div className={styles.panelHeader}>
          <span className={styles.panelTitle}>{t('prefsTitle')}</span>
        </div>
        <p className={styles.panelDesc}>{t('prefsDesc')}</p>
        <div className={styles.divider} />
        <button className={styles.closeBtn} onClick={closeSettings} title={t('close')}>✕</button>

        <div className={styles.section}>
          <div className={styles.sectionTitle}>{t('sectionLanguage')}</div>
          <div className={styles.optionRow}>
            <button
              className={`${styles.option} ${lang === 'zh' ? styles.optionActive : ''}`}
              onClick={() => setLang('zh')}
            >
              {t('langZh')}
              <span className={styles.optionMark}>{lang === 'zh' ? '●' : '○'}</span>
            </button>
            <button
              className={`${styles.option} ${lang === 'en' ? styles.optionActive : ''}`}
              onClick={() => setLang('en')}
            >
              {t('langEn')}
              <span className={styles.optionMark}>{lang === 'en' ? '●' : '○'}</span>
            </button>
          </div>
        </div>

        <div className={styles.section}>
          <div className={styles.sectionTitle}>{t('sectionTheme')}</div>
          <div className={styles.optionRow}>
            <button
              className={`${styles.option} ${theme === 'dark' ? styles.optionActive : ''}`}
              onClick={() => setTheme('dark')}
            >
              {t('themeDark')}
              <span className={styles.optionMark}>{theme === 'dark' ? '●' : '○'}</span>
            </button>
            <button
              className={`${styles.option} ${theme === 'light' ? styles.optionActive : ''}`}
              onClick={() => setTheme('light')}
            >
              {t('themeLight')}
              <span className={styles.optionMark}>{theme === 'light' ? '●' : '○'}</span>
            </button>
          </div>
        </div>

        <div className={styles.footerHint}>ESC / {t('close')}</div>
      </div>
    </div>
  );
}
