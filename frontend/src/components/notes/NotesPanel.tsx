import { useEffect, useMemo, useRef, useState } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useNotesStore, useNotesEditorStore, type NoteDoc } from '@/stores/notesStore';
import { toast } from '@/stores/toastStore';
import { useT } from '@/i18n';
import styles from './NotesPanel.module.css';

/** 格式化时间：MM-DD HH:mm */
function fmtTime(ts: number): string {
  const d = new Date(ts);
  const p = (n: number) => String(n).padStart(2, '0');
  return `${p(d.getMonth() + 1)}-${p(d.getDate())} ${p(d.getHours())}:${p(d.getMinutes())}`;
}

/** 日期分组键：YYYY-MM-DD（本地时区） */
function dateKey(ts: number): string {
  const d = new Date(ts);
  const p = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

/** 与今天相差的整日数（按本地日历日） */
function daysAgo(ts: number): number {
  const a = new Date();
  const b = new Date(ts);
  a.setHours(0, 0, 0, 0);
  b.setHours(0, 0, 0, 0);
  return Math.round((a.getTime() - b.getTime()) / 86400000);
}

/**
 * 随笔面板（终端功能）：存储用户自写的看法文档（浏览器本地 localStorage）。
 * 文档按创建时间分组展示；「新建文档」/点击条目弹出全局写作弹窗（NoteEditor）——
 * 弹窗是独立层，切换到其它面板/新闻详情后仍保持开启，可边浏览边记录。
 */
export function NotesPanel() {
  const isOpen = useUiStore((s) => s.isNotesOpen);
  const closeNotes = useUiStore((s) => s.closeNotes);
  const notes = useNotesStore((s) => s.notes);
  const removeNote = useNotesStore((s) => s.remove);
  const openEditor = useNotesEditorStore((s) => s.openEditor);
  const t = useT();

  // 二次确认删除的文档 id（按钮文字切换确认态）
  const [confirmDeleteId, setConfirmDeleteId] = useState<string | null>(null);
  const confirmTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  // 按创建日期分组（新→旧），组内同样按创建时间新→旧
  const groups = useMemo(() => {
    const map = new Map<string, NoteDoc[]>();
    for (const doc of [...notes].sort((a, b) => b.createdAt - a.createdAt)) {
      const key = dateKey(doc.createdAt);
      const bucket = map.get(key);
      if (bucket) bucket.push(doc);
      else map.set(key, [doc]);
    }
    return [...map.entries()];
  }, [notes]);

  // 卸载时清理确认定时器
  useEffect(() => () => {
    if (confirmTimer.current) clearTimeout(confirmTimer.current);
  }, []);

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
            groups.map(([key, docs]) => {
              const ago = daysAgo(docs[0].createdAt);
              const label = ago <= 0 ? t('notesToday') : ago === 1 ? t('notesYesterday') : key;
              return (
                <div key={key} className={styles.group}>
                  <div className={styles.groupHeader}>
                    <span className={styles.groupDate}>// {label}</span>
                    <span className={styles.groupCount}>{docs.length} DOCS</span>
                  </div>
                  {docs.map((doc) => (
                    <div key={doc.id} className={styles.item}>
                      <button className={styles.itemMain} onClick={() => openEditor(doc)}>
                        <span className={styles.itemTitle}>{doc.title || t('notesUntitled')}</span>
                        <span className={styles.itemSnippet}>
                          {doc.content.slice(0, 60) || t('notesEmptyDoc')}
                        </span>
                        <span className={styles.itemMeta}>
                          {fmtTime(doc.createdAt)} · {doc.content.length} chars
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
                  ))}
                </div>
              );
            })
          )}
        </div>

        <div className={styles.footerHint}>ESC / {t('close')}</div>
      </div>
    </div>
  );
}
