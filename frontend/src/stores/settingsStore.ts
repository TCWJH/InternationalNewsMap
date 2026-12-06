import { create } from 'zustand';

export type Lang = 'zh' | 'en';
/** 地图键盘平移键位方案：WASD（默认）或方向键 */
export type PanKeyMode = 'wasd' | 'arrows';
/** 地图缩放方式：鼠标滚轮（默认）或键盘加减键 */
export type ZoomMode = 'wheel' | 'keys';

const LS_KEY = 'newsmap_lang';
const LS_KEYS_KEY = 'newsmap_shortcuts';

/** 应用初始语言：localStorage 优先，默认中文 */
function initialLang(): Lang {
  try {
    return localStorage.getItem(LS_KEY) === 'en' ? 'en' : 'zh';
  } catch {
    return 'zh';
  }
}

function applyLang(lang: Lang) {
  document.documentElement.lang = lang === 'en' ? 'en' : 'zh-CN';
}

/** 快捷键偏好：localStorage 优先，缺省 WASD + 鼠标滚轮 */
function initialShortcuts(): { panKeys: PanKeyMode; zoomMode: ZoomMode } {
  const fallback = { panKeys: 'wasd' as PanKeyMode, zoomMode: 'wheel' as ZoomMode };
  try {
    const raw = localStorage.getItem(LS_KEYS_KEY);
    if (!raw) return fallback;
    const parsed = JSON.parse(raw) as Partial<{ panKeys: PanKeyMode; zoomMode: ZoomMode }>;
    return {
      panKeys: parsed.panKeys === 'arrows' ? 'arrows' : 'wasd',
      zoomMode: parsed.zoomMode === 'keys' ? 'keys' : 'wheel',
    };
  } catch {
    return fallback;
  }
}

function persistShortcuts(s: { panKeys: PanKeyMode; zoomMode: ZoomMode }) {
  try {
    localStorage.setItem(LS_KEYS_KEY, JSON.stringify(s));
  } catch {
    /* ignore */
  }
}

interface SettingsState {
  lang: Lang;
  /** 地图键盘平移键位：wasd（默认）/ arrows */
  panKeys: PanKeyMode;
  /** 地图缩放方式：wheel 鼠标滚轮（默认）/ keys 加减键 */
  zoomMode: ZoomMode;
  setLang: (lang: Lang) => void;
  setPanKeys: (mode: PanKeyMode) => void;
  setZoomMode: (mode: ZoomMode) => void;
}

/** 偏好设置（语言/地图快捷键）：仅保存在当前浏览器，换设备不同步（与主题持久化策略一致） */
export const useSettingsStore = create<SettingsState>((set) => {
  const shortcuts = initialShortcuts();
  return {
    lang: initialLang(),
    panKeys: shortcuts.panKeys,
    zoomMode: shortcuts.zoomMode,
    setLang: (lang) => {
      applyLang(lang);
      try {
        localStorage.setItem(LS_KEY, lang);
      } catch {
        /* ignore */
      }
      set({ lang });
    },
    setPanKeys: (mode) => {
      set({ panKeys: mode });
      persistShortcuts({ panKeys: mode, zoomMode: useSettingsStore.getState().zoomMode });
    },
    setZoomMode: (mode) => {
      set({ zoomMode: mode });
      persistShortcuts({ panKeys: useSettingsStore.getState().panKeys, zoomMode: mode });
    },
  };
});
