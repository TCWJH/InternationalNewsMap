import { create } from 'zustand';

/**
 * 已读状态（本地存储）。
 *
 * 为什么放浏览器而不是后端：阅读状态是「这个人读到哪了」的私人数据，
 * 而本项目当前没有跨设备同步的需求。落 localStorage 能做到零依赖、零请求、
 * 断网也能用；将来要云同步时，只需把这里的读写换成接口调用。
 */

const STORAGE_KEY = 'prts_read_state';
/** 最多保留多少条已读记录，超出按时间淘汰最旧的（防止 localStorage 无限膨胀） */
const MAX_ENTRIES = 4000;

interface PersistedState {
  /** newsId -> 首次标记时间戳 */
  readNews: Record<string, number>;
  /** 最近一次查看简报的日期（yyyy-MM-dd） */
  lastBriefingSeen: string | null;
}

interface ReadState extends PersistedState {
  markRead: (id: number) => void;
  markManyRead: (ids: number[]) => void;
  unreadCount: (ids: number[]) => number;
  markBriefingSeen: (date: string) => void;
}

function load(): PersistedState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as Partial<PersistedState>;
      return {
        readNews: parsed.readNews && typeof parsed.readNews === 'object' ? parsed.readNews : {},
        lastBriefingSeen: parsed.lastBriefingSeen ?? null,
      };
    }
  } catch {
    /* 解析失败按空状态处理 */
  }
  return { readNews: {}, lastBriefingSeen: null };
}

function persist(state: PersistedState) {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  } catch {
    /* 存储不可用（隐私模式/超额）时静默降级为会话内状态 */
  }
}

/** 超出上限时按时间淘汰最旧的记录 */
function prune(readNews: Record<string, number>): Record<string, number> {
  const keys = Object.keys(readNews);
  if (keys.length <= MAX_ENTRIES) return readNews;
  const kept = keys
    .sort((a, b) => readNews[b] - readNews[a])
    .slice(0, MAX_ENTRIES);
  const next: Record<string, number> = {};
  kept.forEach((k) => {
    next[k] = readNews[k];
  });
  return next;
}

const initial = load();

export const useReadStore = create<ReadState>((set, get) => ({
  ...initial,

  markRead: (id) => {
    const key = String(id);
    if (get().readNews[key] !== undefined) return;
    const readNews = prune({ ...get().readNews, [key]: Date.now() });
    set({ readNews });
    persist({ readNews, lastBriefingSeen: get().lastBriefingSeen });
  },

  markManyRead: (ids) => {
    if (!ids.length) return;
    const now = Date.now();
    const readNews = { ...get().readNews };
    let changed = false;
    ids.forEach((id) => {
      const key = String(id);
      if (readNews[key] === undefined) {
        readNews[key] = now;
        changed = true;
      }
    });
    if (!changed) return;
    const pruned = prune(readNews);
    set({ readNews: pruned });
    persist({ readNews: pruned, lastBriefingSeen: get().lastBriefingSeen });
  },

  unreadCount: (ids) => {
    const readNews = get().readNews;
    return ids.reduce((n, id) => (readNews[String(id)] === undefined ? n + 1 : n), 0);
  },

  markBriefingSeen: (date) => {
    if (get().lastBriefingSeen === date) return;
    set({ lastBriefingSeen: date });
    persist({ readNews: get().readNews, lastBriefingSeen: date });
  },
}));
