import { create } from 'zustand';

export type ThemeMode = 'dark' | 'light';

interface ThemeState {
  theme: ThemeMode;
  toggle: () => void;
  set: (t: ThemeMode) => void;
}

const STORAGE_KEY = 'newsmap_theme';

/** 应用初始主题：localStorage 优先，默认深色（PRTS 终端原色） */
function applyTheme(t: ThemeMode) {
  document.documentElement.dataset.theme = t;
}

function initial(): ThemeMode {
  try {
    const saved = localStorage.getItem(STORAGE_KEY);
    if (saved === 'light' || saved === 'dark') {
      applyTheme(saved);
      return saved;
    }
  } catch {
    /* ignore */
  }
  applyTheme('dark');
  return 'dark';
}

export const useThemeStore = create<ThemeState>((set, get) => ({
  theme: initial(),
  toggle: () => {
    const next: ThemeMode = get().theme === 'dark' ? 'light' : 'dark';
    applyTheme(next);
    try {
      localStorage.setItem(STORAGE_KEY, next);
    } catch {
      /* ignore */
    }
    set({ theme: next });
  },
  set: (t) => {
    applyTheme(t);
    try {
      localStorage.setItem(STORAGE_KEY, t);
    } catch {
      /* ignore */
    }
    set({ theme: t });
  },
}));

/** ECharts 画布颜色令牌：随主题切换返回对应色板（图表组件订阅 theme 后重建 option） */
export function chartTheme(t: ThemeMode) {
  if (t === 'light') {
    return {
      textPrimary: '#2a2a28',
      textSecondary: '#55544f',
      textMuted: '#8c8c88',
      splitLine: 'rgba(0, 0, 0, 0.08)',
      axisLabel: '#6b6b66',
      tooltipBg: '#ffffff',
      tooltipBorder: '#c9c9c3',
      mapArea: '#d2d2ca',
      mapBorder: '#ababa3',
      mapHover: '#b8960c',
      // 地图标签描边：亮色下用浅色晕（暗字+白晕）避免黑块
      mapLabelBorder: 'rgba(255, 255, 255, 0.9)',
    };
  }
  return {
    textPrimary: '#e6edf3',
    textSecondary: '#8b949e',
    textMuted: '#484f58',
    splitLine: 'rgba(255, 255, 255, 0.05)',
    axisLabel: '#484f58',
    tooltipBg: '#1f1f1f',
    tooltipBorder: '#2b3136',
      mapArea: '#232326',
      mapBorder: '#3a3a40',
      mapHover: '#f2cc00',
      // 地图标签描边：暗色下用黑色晕（亮字+黑晕）
      mapLabelBorder: 'rgba(0, 0, 0, 0.8)',
    };
}
