import { useState } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useSettingsStore } from '@/stores/settingsStore';
import { useThemeStore } from '@/stores/themeStore';
import { useNotesStore, notesStorageBytes, storageLocationInfo } from '@/stores/notesStore';
import { toast } from '@/stores/toastStore';
import { useT } from '@/i18n';
import styles from './SettingsOverlay.module.css';

/** 偏好设置覆盖层（fz.wiki 偏好设置风格）：语言（中/英）+ 主题（深/浅）+ 地图快捷键 + 随笔存储管理 */
export function SettingsOverlay() {
  const isOpen = useUiStore((s) => s.isSettingsOpen);
  const closeSettings = useUiStore((s) => s.closeSettings);
  const lang = useSettingsStore((s) => s.lang);
  const setLang = useSettingsStore((s) => s.setLang);
  const theme = useThemeStore((s) => s.theme);
  const setTheme = useThemeStore((s) => s.set);
  const panKeys = useSettingsStore((s) => s.panKeys);
  const setPanKeys = useSettingsStore((s) => s.setPanKeys);
  const zoomMode = useSettingsStore((s) => s.zoomMode);
  const setZoomMode = useSettingsStore((s) => s.setZoomMode);
  const noteCount = useNotesStore((s) => s.notes.length);
  const clearAllNotes = useNotesStore((s) => s.clearAll);
  const t = useT();

  // 随笔存储：文件位置展示（浏览器安全限制下网页无法直接打开本地文件夹，展示精确路径 + 复制）
  const [showLocation, setShowLocation] = useState(false);
  // 清理确认态：首次点击进入"确认清理"，3 秒未确认自动还原
  const [confirmClear, setConfirmClear] = useState(false);

  if (!isOpen) return null;

  const bytes = notesStorageBytes();
  const kb = (bytes / 1024).toFixed(1);
  const loc = storageLocationInfo();

  const handleLocate = () => setShowLocation((v) => !v);

  const handleCopyPath = async () => {
    try {
      await navigator.clipboard.writeText(loc.path);
      toast(t('notesPathCopied'));
    } catch {
      toast(t('notesPathCopyFail'), 'err');
    }
  };

  const handleClear = () => {
    if (!confirmClear) {
      setConfirmClear(true);
      setTimeout(() => setConfirmClear(false), 3000);
      return;
    }
    clearAllNotes();
    setConfirmClear(false);
    setShowLocation(false);
    toast(t('notesCleared'));
  };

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

        <div className={styles.section}>
          <div className={styles.sectionTitle}>{t('sectionKeys')}</div>
          <p className={styles.sectionDesc}>{t('keysDesc')}</p>
          <div className={styles.sectionTitle}>{t('keysPan')}</div>
          <div className={styles.optionRow}>
            <button
              className={`${styles.option} ${panKeys === 'wasd' ? styles.optionActive : ''}`}
              onClick={() => setPanKeys('wasd')}
              title={t('keysHintWasd')}
            >
              {t('keysPanWasd')}
              <span className={styles.optionMark}>{panKeys === 'wasd' ? '●' : '○'}</span>
            </button>
            <button
              className={`${styles.option} ${panKeys === 'arrows' ? styles.optionActive : ''}`}
              onClick={() => setPanKeys('arrows')}
              title={t('keysHintArrows')}
            >
              {t('keysPanArrows')}
              <span className={styles.optionMark}>{panKeys === 'arrows' ? '●' : '○'}</span>
            </button>
          </div>
          <div className={`${styles.sectionTitle} ${styles.keysGap}`}>{t('keysZoom')}</div>
          <div className={styles.optionRow}>
            <button
              className={`${styles.option} ${zoomMode === 'wheel' ? styles.optionActive : ''}`}
              onClick={() => setZoomMode('wheel')}
              title={t('keysHintWheel')}
            >
              {t('keysZoomWheel')}
              <span className={styles.optionMark}>{zoomMode === 'wheel' ? '●' : '○'}</span>
            </button>
            <button
              className={`${styles.option} ${zoomMode === 'keys' ? styles.optionActive : ''}`}
              onClick={() => setZoomMode('keys')}
              title={t('keysHintKeys')}
            >
              {t('keysZoomKeys')}
              <span className={styles.optionMark}>{zoomMode === 'keys' ? '●' : '○'}</span>
            </button>
          </div>
        </div>

        <div className={styles.section}>
          <div className={styles.sectionTitle}>{t('notesStorageTitle')}</div>
          <div className={styles.storageStats}>
            <span>{t('notesStorageDocs', { n: noteCount })}</span>
            <span>{t('notesStorageSize', { size: kb })}</span>
          </div>
          <div className={styles.optionRow}>
            <button className={styles.option} onClick={handleLocate}>
              {t('notesLocate')}
              <span className={styles.optionMark}>{showLocation ? '▲' : '▼'}</span>
            </button>
            <button
              className={`${styles.option} ${confirmClear ? styles.optionDanger : ''}`}
              onClick={handleClear}
            >
              {confirmClear ? t('notesClearConfirm') : t('notesClear')}
              <span className={styles.optionMark}>{confirmClear ? '!' : '○'}</span>
            </button>
          </div>
          {showLocation && (
            <div className={styles.locationBox}>
              <div className={styles.locationRow}>
                <span className={styles.locationLabel}>{t('notesStorageWhere')}</span>
                <span className={styles.locationValue}>{t('notesStorageWhereValue', { browser: loc.browser })}</span>
              </div>
              <div className={styles.locationRow}>
                <span className={styles.locationLabel}>{t('notesStorageKey')}</span>
                <span className={styles.locationValue}>{loc.key}</span>
              </div>
              <div className={styles.locationRow}>
                <span className={styles.locationLabel}>{t('notesStoragePath')}</span>
                <span className={styles.locationValue}>{loc.path}</span>
              </div>
              <div className={styles.locationHint}>{t('notesStorageHint')}</div>
              <button className={styles.copyBtn} onClick={handleCopyPath}>
                {t('notesCopyPath')}
              </button>
            </div>
          )}
        </div>

        <div className={styles.footerHint}>ESC / {t('close')}</div>
      </div>
    </div>
  );
}
