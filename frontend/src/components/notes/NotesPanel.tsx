import { useEffect, useRef, useState } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useNotesStore, type NoteDoc } from '@/stores/notesStore';
import { toast } from '@/stores/toastStore';
import { useT } from '@/i18n';
import { NoteEditor } from './NoteEditor';
import styles from './NotesPanel.module.css';

/** 格式化时间：MM-DD HH:mm */
function fmtTime(ts: number): string {
  const d = new Date(ts);
  const p = (n: number) => String(n).padStart(2, '0');
  return `${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`;
}

/**
 * 随笔面板（终端功能）：存储用户自写的看法文档（浏览器本地 localStorage）。
 * 「新建文档」弹出可拖拽缩放的写作弹窗；点击已有文档进入编辑。
 */
export function NotesPanel() {
  const isOpen = useUiStore((s) => s.isNotesOpen);
  const closeNotes = useUiStore((s) => s.closeNotes);
  const notes = useNotesStore((s) => s.notes);
  const removeNote = useNotesStore((s) => s.remove);
  const t = useT();

  // 编辑中的文档 id：null=无弹窗，'new'=新建，其它=编辑既有文档
  const [editingId, setEditingId] = useState<string | null>(null);
  const [editingDoc, setEditingDoc] = useState<NoteDoc | null>(null);
  // 二次确认删除的文档 id（按钮文字切换确认态）
  const [confirmDeleteId, setConfirmDeleteId] = useState<string | null>(null);
  const confirmTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  // 面板关闭时清掉编辑弹窗与确认态（订阅 uiStore 变化，不在 effect 体内直接 setState）
  useEffect(() => {
    return useUiStore.subscribe((state, prev) => {
      if (prev.isNotesOpen && !state.isNotesOpen) {
        setEditingId(null);
        setEditingDoc(null);
        setConfirmDeleteId(null);
      }
    });
  }, []);

  useEffect(() => () => {
    if (confirmTimer.current) clearTimeout(confirmTimer.current);
  }, []);

  const openEditor = (doc: NoteDoc | null) => {
    setEditingDoc(doc);
    setEditingId(doc ? doc.id : 'new');
  };

  const handleDelete = (id: string) => {
    if (confirmDeleteId === id) {
      removeNote(id);
      setConfirmDeleteId(null);
      toast(t('notesDeleted'));
      return;
    }
    // 首次点击进入确认态，3 秒后自动还原
    setConfirmDeleteId(id);
    if (confirmTimer.current) clearTimeout(confirmTimer.current);
    confirmTimer.current = setTimeout(() => setConfirmDeleteId(null), 3000);
  };

  if (!isOpen) return null;

  return (
    <div className={styles.overlay} onClick={closeNotes}>
      <div className={styles.panel} onClick={(e) => e.stopPropagation()}>
        <div className={styles.panelHeader}>
          <span className={styles.panelTitle}>{t('notesTitle')}</span>
          <span className={styles.panelCount}>DOCS: {notes.length}</span>
        </div>
        <p className={styles.panelDesc}>{t('notesDesc')}</p>
        <div className={styles.divider} />
        <button className={styles.closeBtn} onClick={closeNotes} title={t('close')}>✕</button>

        <div className={styles.toolbar}>
          <button className={styles.newBtn} onClick={() => openEditor(null)}>
            + {t('notesNew')}
          </button>
        </div>

        <div className={styles.list}>
          {notes.length === 0 ? (
            <div className={styles.empty}>{t('notesEmpty')}</div>
          ) : (
            [...notes]
              .sort((a, b) => b.updatedAt - a.updatedAt)
              .map((doc) => (
                <div key={doc.id} className={styles.item}>
                  <button className={styles.itemMain} onClick={() => openEditor(doc)}>
                    <span className={styles.itemTitle}>{doc.title || t('notesUntitled')}</span>
                    <span className={styles.itemSnippet}>
                      {doc.content.slice(0, 60) || t('notesEmptyDoc')}
                    </span>
                    <span className={styles.itemMeta}>
                      {fmtTime(doc.updatedAt)} · {doc.content.length} chars
                    </span>
                  </button>
                  <button
                    className={`${styles.delBtn} ${confirmDeleteId === doc.id ? styles.delBtnConfirm : ''}`}
                    onClick={(e) => {
                      e.stopPropagation();
                      handleDelete(doc.id);
                    }}
                    title={t('notesDelete')}
                  >
                    {confirmDeleteId === doc.id ? '✓' : '✕'}
                  </button>
                </div>
              ))
          )}
        </div>

        <div className={styles.footerHint}>ESC / {t('close')}</div>
      </div>

      {editingId !== null && (
        <NoteEditor
          doc={editingDoc}
          onClose={() => {
            setEditingId(null);
            setEditingDoc(null);
          }}
        />
      )}
    </div>
  );
}
