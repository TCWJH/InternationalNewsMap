import { useEffect, useRef, useState } from 'react';
import { useNotesStore, useNotesEditorStore, type NoteDoc } from '@/stores/notesStore';
import { toast } from '@/stores/toastStore';
import { useT } from '@/i18n';
import styles from './NoteEditor.module.css';

/** 写作弹窗默认/最小尺寸 */
const INIT_W = 640;
const INIT_H = 460;
const MIN_W = 420;
const MIN_H = 300;

/**
 * 随笔写作弹窗（全局独立层外壳）：从 notesEditorStore 读取开关状态。
 * 独立于随笔面板——打开其它面板/新闻详情时弹窗保持开启，可边浏览边记录；
 * 每次打开以 seq 为 key 重挂载内部窗口，输入状态全新。
 */
export function NoteEditor() {
  const open = useNotesEditorStore((s) => s.open);
  const doc = useNotesEditorStore((s) => s.doc);
  const seq = useNotesEditorStore((s) => s.seq);
  const closeEditor = useNotesEditorStore((s) => s.closeEditor);

  if (!open) return null;
  return <NoteEditorWindow key={seq} doc={doc} onClose={closeEditor} />;
}

/**
 * 写作窗口本体：可拖拽（标题栏）+ 可缩放（右下角手柄，置于包裹层避免被窗口切角裁掉点击区）。
 * 保存写入 localStorage（notesStore）；Ctrl+S / 保存按钮保存后自动关闭；
 * Esc 关闭弹窗（capture 阶段拦截，不冒泡到全局 Esc 链，避免连带关闭其它覆盖层）。
 */
function NoteEditorWindow({ doc, onClose }: { doc: NoteDoc | null; onClose: () => void }) {
  const create = useNotesStore((s) => s.create);
  const update = useNotesStore((s) => s.update);
  const t = useT();

  const [title, setTitle] = useState(doc?.title ?? '');
  const [content, setContent] = useState(doc?.content ?? '');
  // 首次保存后由"新建"转为"编辑"，继续保存复用同一 id
  const [currentId, setCurrentId] = useState<string | null>(doc?.id ?? null);
  const [savedAt, setSavedAt] = useState<number | null>(null);

  // 弹窗位置与尺寸：挂载时按视口居中惰性初始化（无需 effect）
  const winRef = useRef<HTMLDivElement>(null);
  const [pos, setPos] = useState<{ x: number; y: number }>(() => ({
    x: Math.max(16, Math.round((window.innerWidth - INIT_W) / 2)),
    y: Math.max(16, Math.round((window.innerHeight - INIT_H) / 2.4)),
  }));
  const [size, setSize] = useState({ w: INIT_W, h: INIT_H });

  // ---- 拖拽（标题栏）----
  const dragRef = useRef<{ startX: number; startY: number; baseX: number; baseY: number } | null>(null);

  const onDragStart = (e: React.PointerEvent) => {
    (e.target as HTMLElement).setPointerCapture(e.pointerId);
    dragRef.current = { startX: e.clientX, startY: e.clientY, baseX: pos.x, baseY: pos.y };
  };

  const onDragMove = (e: React.PointerEvent) => {
    const d = dragRef.current;
    if (!d) return;
    const w = winRef.current?.offsetWidth ?? size.w;
    const maxX = window.innerWidth - w - 8;
    setPos({
      x: Math.min(Math.max(8, d.baseX + e.clientX - d.startX), Math.max(8, maxX)),
      y: Math.min(Math.max(8, d.baseY + e.clientY - d.startY), window.innerHeight - 60),
    });
  };

  const onDragEnd = () => {
    dragRef.current = null;
  };

  // ---- 缩放（右下角手柄）----
  const resizeRef = useRef<{ startX: number; startY: number; baseW: number; baseH: number } | null>(null);

  const onResizeStart = (e: React.PointerEvent) => {
    (e.target as HTMLElement).setPointerCapture(e.pointerId);
    resizeRef.current = { startX: e.clientX, startY: e.clientY, baseW: size.w, baseH: size.h };
  };

  const onResizeMove = (e: React.PointerEvent) => {
    const r = resizeRef.current;
    if (!r) return;
    setSize({
      w: Math.max(MIN_W, r.baseW + e.clientX - r.startX),
      h: Math.max(MIN_H, r.baseH + e.clientY - r.startY),
    });
  };

  const onResizeEnd = () => {
    resizeRef.current = null;
  };

  // ---- 保存 / 关闭 ----
  // 保存后自动关闭弹窗（按钮与 Ctrl+S 共用此逻辑）
  const handleSave = () => {
    const now = Date.now();
    if (currentId) {
      update(currentId, { title: title.trim() || t('notesUntitled'), content });
    } else {
      const created = create(title.trim() || t('notesUntitled'), content);
      setCurrentId(created.id);
    }
    setSavedAt(now);
    toast(t('notesSaved'));
    onClose();
  };

  // Ctrl+S 保存；Esc 只关弹窗（capture 阶段拦截，避免全局 Esc 链连带关闭其它覆盖层）
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        e.preventDefault();
        e.stopPropagation();
        onClose();
      } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 's') {
        e.preventDefault();
        e.stopPropagation();
        handleSave();
      }
    };
    document.addEventListener('keydown', onKey, true);
    return () => document.removeEventListener('keydown', onKey, true);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [title, content, currentId]);

  const fmt = (ts: number) => {
    const d = new Date(ts);
    const p = (n: number) => String(n).padStart(2, '0');
    return `${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`;
  };

  return (
    <div
      ref={winRef}
      className={styles.winWrap}
      style={{ left: pos.x, top: pos.y, width: size.w, height: size.h }}
      onClick={(e) => e.stopPropagation()}
    >
      <div className={styles.win}>
        {/* 标题栏：按住拖动 */}
        <div
          className={styles.titleBar}
          onPointerDown={onDragStart}
          onPointerMove={onDragMove}
          onPointerUp={onDragEnd}
          onPointerCancel={onDragEnd}
          onDoubleClick={onClose}
        >
          <span className={styles.titleGlyph}>✎</span>
          <span className={styles.winTitle}>{currentId ? t('notesEdit') : t('notesWriting')}</span>
          <button className={styles.winClose} onClick={onClose} title={t('close')}>✕</button>
        </div>

        <input
          className={styles.titleInput}
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          placeholder={t('notesTitlePlaceholder')}
          autoFocus
        />

        <textarea
          className={styles.contentInput}
          value={content}
          onChange={(e) => setContent(e.target.value)}
          placeholder={t('notesContentPlaceholder')}
        />

        <div className={styles.footer}>
          <span className={styles.charCount}>{content.length} chars{savedAt ? ` · ${t('notesSavedAt')} ${fmt(savedAt)}` : ''}</span>
          <span className={styles.footerHintBar}>CTRL+S {t('notesSave')} / DRAG · RESIZE</span>
          <button className={styles.saveBtn} onClick={handleSave}>
            {t('notesSave')}
          </button>
        </div>
      </div>

      {/* 右下角缩放手柄：置于包裹层，避免被窗口切角 clip-path 裁掉点击区 */}
      <div
        className={styles.resizeHandle}
        onPointerDown={onResizeStart}
        onPointerMove={onResizeMove}
        onPointerUp={onResizeEnd}
        onPointerCancel={onResizeEnd}
      />
    </div>
  );
}
