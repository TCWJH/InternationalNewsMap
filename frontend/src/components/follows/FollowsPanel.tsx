import { useEffect } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useAuthStore } from '@/stores/authStore';
import { useNewsStore } from '@/stores/newsStore';
import { useMapStore } from '@/stores/mapStore';
import { useFollows, useFollowMutations } from '@/hooks/useFollows';
import { openNewsDetailFromList } from '@/components/follows/followUtils';
import type { FollowItem, Tag } from '@/types';
import styles from './FollowsPanel.module.css';

const TYPE_META: Record<string, { label: string; cls: string }> = {
  COUNTRY: { label: '国家', cls: styles.typeCountry },
  TAG: { label: '主题', cls: styles.typeTag },
  EVENT: { label: '事件', cls: styles.typeEvent },
};

/** 点「查看动态」：推进已读时间 + 打开对应视图 */
function openFeed(follow: FollowItem) {
  const ui = useUiStore.getState();
  const news = useNewsStore.getState();
  const map = useMapStore.getState();
  if (follow.type === 'COUNTRY') {
    map.selectCountry(follow.targetValue);
    ui.openNewsPanel();
  } else if (follow.type === 'TAG') {
    // 后端历史数据可能是非法标签（如小写/已废弃值），直接塞进 activeTag 会导致侧栏高亮丢失 + 过滤查空
    const TAG_KEYS: readonly string[] = ['TECH', 'ECONOMY', 'ENERGY', 'POLITICS', 'HEALTH', 'DEFENSE', 'DISASTER', 'JUSTICE', 'SPORTS', 'ENTERTAINMENT', 'GENERAL'];
    if (TAG_KEYS.includes(follow.targetValue)) {
      news.setTag(follow.targetValue as Tag);
      ui.openNewsPanel();
    }
  } else if (follow.type === 'EVENT') {
    // 事件订阅 → 打开事件脉络面板（幂等打开：面板已开时不应被关掉）
    ui.openEventPanel();
  }
  if (follow.newCount > 0) {
    // 未读报道逐条标记为本地已读，避免列表里反复压暗提示
    openNewsDetailFromList(follow.newsIds);
  }
}

export function FollowsPanel() {
  const isOpen = useUiStore((s) => s.isFollowsOpen);
  const closeFollows = useUiStore((s) => s.closeFollows);
  const openLogin = useUiStore((s) => s.openLogin);
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);

  const { data: follows, isLoading } = useFollows();
  const { remove, markSeen, markAllSeen } = useFollowMutations();

  // 打开面板即把全部订阅标记已读（进展已经看过列表了）
  useEffect(() => {
    if (isOpen && isAuthenticated && follows?.some((f) => f.newCount > 0) && !markAllSeen.isPending) {
      markAllSeen.mutate();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isOpen, isAuthenticated, follows]);

  const items = follows ?? [];
  const totalNew = items.reduce((acc, f) => acc + f.newCount, 0);

  return (
    <div className={`${styles.overlay} ${isOpen ? styles.open : ''}`}>
      <div className={styles.header}>
        <div>
          <h2 className={styles.title}>关注订阅 FOLLOW</h2>
          <p className={styles.subtitle}>
            {isAuthenticated
              ? `共 ${items.length} 项关注${totalNew > 0 ? ` · ${totalNew} 条新进展` : ''}`
              : '登录后可关注国家 / 主题 / 事件，有新进展时提示'}
          </p>
        </div>
        <button className={styles.closeBtn} onClick={closeFollows}>✕</button>
      </div>

      <div className={styles.body}>
        {!isAuthenticated ? (
          <div className={styles.empty}>
            <p>关注功能需要登录使用</p>
            <button className={styles.loginBtn} onClick={openLogin}>立即登录</button>
          </div>
        ) : isLoading ? (
          <p className={styles.empty}>加载中...</p>
        ) : items.length === 0 ? (
          <div className={styles.empty}>
            <p>还没有关注任何目标</p>
            <p className={styles.emptyHint}>
              在事件脉络里点 ☆ 关注事件，或在新闻面板顶部关注当前国家 / 主题
            </p>
          </div>
        ) : (
          <ul className={styles.list}>
            {items.map((f) => {
              const meta = TYPE_META[f.type] ?? { label: f.type, cls: '' };
              return (
                <li key={f.id} className={`${styles.row} ${f.newCount > 0 ? styles.rowNew : ''}`}>
                  <span className={`${styles.typeBadge} ${meta.cls}`}>{meta.label}</span>
                  <div className={styles.main}>
                    <span className={styles.label}>{f.label || f.targetValue}</span>
                    {f.newCount > 0 && (
                      <span className={styles.newCount}>{f.newCount} 条新进展</span>
                    )}
                  </div>
                  <div className={styles.actions}>
                    <button
                      className={styles.actionBtn}
                      onClick={() => { markSeen.mutate(f.id); openFeed(f); }}
                    >
                      查看动态
                    </button>
                    <button
                      className={`${styles.actionBtn} ${styles.danger}`}
                      onClick={() => remove.mutate(f.id)}
                    >
                      取消
                    </button>
                  </div>
                </li>
              );
            })}
          </ul>
        )}
      </div>
    </div>
  );
}
