import { create } from 'zustand';

export type Lang = 'zh' | 'en';

const LS_KEY = 'newsmap_lang';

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

interface SettingsState {
  lang: Lang;
  setLang: (lang: Lang) => void;
}

/** 偏好设置（语言）：仅保存在当前浏览器，换设备不同步（与主题持久化策略一致） */
export const useSettingsStore = create<SettingsState>((set) => ({
  lang: initialLang(),
  setLang: (lang) => {
    applyLang(lang);
    try {
      localStorage.setItem(LS_KEY, lang);
    } catch {
      /* ignore */
    }
    set({ lang });
  },
}));
