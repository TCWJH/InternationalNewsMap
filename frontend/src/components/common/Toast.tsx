import { useToastStore } from '@/stores/toastStore';
import styles from './Toast.module.css';

/**
 * 全局通知播报：挂在 App 根部，读取 toastStore 渲染右下角堆叠条目。
 */
export function Toast() {
  const toasts = useToastStore((s) => s.toasts);
  const remove = useToastStore((s) => s.remove);

  if (toasts.length === 0) return null;

  return (
    <div className={styles.wrap}>
      {toasts.map((t) => (
        <div
          key={t.id}
          className={`${styles.item} ${t.kind === 'err' ? styles.err : ''}`}
          onClick={() => remove(t.id)}
        >
          <span className={styles.prefix}>{t.kind === 'err' ? '!!' : '>>'}</span>
          {t.message}
        </div>
      ))}
    </div>
  );
}
