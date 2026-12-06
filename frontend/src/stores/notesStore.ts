import { create } from 'zustand';

/**
 * 随笔存储：用户自写的看法/文档，保存在浏览器本地 localStorage。
 * - 键名 newsmap_notes.v1（设置面板「随笔存储」分区可查看/清理）
 * - 与书签/已读等本地数据同策略：换浏览器或清理浏览器数据后不会同步
 */

export interface NoteDoc {
  id: string;
  title: string;
  content: string;
  createdAt: number;
  updatedAt: number;
}

interface NotesState {
  notes: NoteDoc[];
  create: (title?: string, content?: string) => NoteDoc;
  update: (id: string, patch: { title?: string; content?: string }) => void;
  remove: (id: string) => void;
  clearAll: () => void;
}

/**
 * 写作弹窗全局状态：独立于随笔面板（面板与其它覆盖层互斥，开面板会被收起），
 * 编辑器提升为全局层后，浏览新闻/切换分类时弹窗保持开启，可随时回来记录内容。
 * doc=null 表示新建；否则为编辑既有文档的快照。
 */
interface NotesEditorState {
  open: boolean;
  doc: NoteDoc | null;
  /** 每次打开递增：写作弹窗以它为 key 重挂载，保证每次打开都是全新输入状态 */
  seq: number;
  openEditor: (doc: NoteDoc | null) => void;
  closeEditor: () => void;
}

export const useNotesEditorStore = create<NotesEditorState>((set) => ({
  open: false,
  doc: null,
  seq: 0,
  openEditor: (doc) => set((s) => ({ open: true, doc, seq: s.seq + 1 })),
  closeEditor: () => set({ open: false, doc: null }),
}));

const STORAGE_KEY = 'newsmap_notes.v1';

/** 从 localStorage 读取（损坏/缺失时回退空列表，不让一个坏键拖垮整个面板） */
function load(): NoteDoc[] {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw) as NoteDoc[];
    if (!Array.isArray(parsed)) return [];
    return parsed.filter((n) => n && typeof n.id === 'string');
  } catch (e) {
    console.warn('[notesStore] localStorage read failed:', e);
    return [];
  }
}

function persist(notes: NoteDoc[]) {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(notes));
  } catch (e) {
    console.warn('[notesStore] localStorage write failed:', e);
  }
}

export const useNotesStore = create<NotesState>((set, get) => ({
  notes: load(),

  create: (title = '', content = '') => {
    const now = Date.now();
    const doc: NoteDoc = {
      id: `note-${now.toString(36)}-${Math.random().toString(36).slice(2, 7)}`,
      title,
      content,
      createdAt: now,
      updatedAt: now,
    };
    const next = [doc, ...get().notes];
    persist(next);
    set({ notes: next });
    return doc;
  },

  update: (id, patch) => {
    const next = get().notes.map((n) =>
      n.id === id ? { ...n, ...patch, updatedAt: Date.now() } : n
    );
    persist(next);
    set({ notes: next });
  },

  remove: (id) => {
    const next = get().notes.filter((n) => n.id !== id);
    persist(next);
    set({ notes: next });
  },

  clearAll: () => {
    try {
      localStorage.removeItem(STORAGE_KEY);
    } catch (e) {
      console.warn('[notesStore] localStorage clear failed:', e);
    }
    set({ notes: [] });
  },
}));

/** 存储占用估算（UTF-16 每字符 2 字节） */
export function notesStorageBytes(): number {
  return new Blob([JSON.stringify(useNotesStore.getState().notes)]).size;
}

/**
 * 存储物理位置说明：浏览器把 localStorage 落在各自的 Profile 目录，
 * 按当前 UA 推断最可能的物理路径（网页无法直接打开本地文件夹，设置面板展示 + 复制）。
 */
export function storageLocationInfo(): { browser: string; path: string; key: string } {
  const ua = navigator.userAgent;
  let browser = 'Chrome';
  let path = 'C:\\Users\\<用户名>\\AppData\\Local\\Google\\Chrome\\User Data\\Default\\Local Storage\\leveldb';
  if (/Edg\//.test(ua)) {
    browser = 'Microsoft Edge';
    path = 'C:\\Users\\<用户名>\\AppData\\Local\\Microsoft\\Edge\\User Data\\Default\\Local Storage\\leveldb';
  } else if (/Firefox\//.test(ua)) {
    browser = 'Firefox';
    path = 'C:\\Users\\<用户名>\\AppData\\Roaming\\Mozilla\\Firefox\\Profiles\\<profile>\\webappsstore.sqlite';
  } else if (/Chrome\//.test(ua)) {
    browser = 'Chrome / Chromium';
  }
  return { browser, path, key: STORAGE_KEY };
}
