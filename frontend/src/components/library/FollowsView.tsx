import { useEffect, useMemo, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { useUiStore } from '@/stores/uiStore';
import { useAuthStore } from '@/stores/authStore';
import { useNewsStore } from '@/stores/newsStore';
import { useMapStore } from '@/stores/mapStore';
import { useAllNews } from '@/hooks/useNewsData';
import { useFollows, useFollowMutations } from '@/hooks/useFollows';
import { eventApi } from '@/api/events';
import { TAG_LABELS } from '@/data/tagLabels';
import { openNewsDetailFromList } from '@/components/follows/followUtils';
import type { FollowItem, Tag } from '@/types';
import styles from './FollowsView.module.css';
import addStyles from './LibraryPanel.module.css';

const TYPE_META: Record<string, { label: string; cls: string }> = {
  COUNTRY: { label: '国家', cls: styles.typeCountry },
  TAG: { label: '主题', cls: styles.typeTag },
  EVENT: { label: '事件', cls: styles.typeEvent },
};

/** 新增关注的三种目标类型（与后端 FollowService.VALID_TYPES 一致） */
type AddType = 'TAG' | 'COUNTRY' | 'EVENT';

const ADD_TYPES: { key: AddType; label: string }[] = [
  { key: 'TAG', label: '主题' },
  { key: 'COUNTRY', label: '国家' },
  { key: 'EVENT', label: '事件' },
];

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

export function FollowsView() {
  const openLogin = useUiStore((s) => s.openLogin);
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);

  const { data: follows, isLoading } = useFollows();
  const { add, remove, markSeen, markAllSeen } = useFollowMutations();

  // 打开面板即把全部订阅标记已读（进展已经看过列表了）
  useEffect(() => {
    if (isAuthenticated && follows?.some((f) => f.newCount > 0) && !markAllSeen.isPending) {
      markAllSeen.mutate();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [isAuthenticated, follows]);

  // ---- 新增关注表单 ----
  const [addOpen, setAddOpen] = useState(false);
  const [addType, setAddType] = useState<AddType>('TAG');
  const [addTarget, setAddTarget] = useState('');

  // 未登录点「新增关注」直接引导登录，避免展开一块空白表单
  const handleAddToggle = () => {
    if (!isAuthenticated) { openLogin(); return; }
    setAddOpen((v) => !v);
  };

  // 主题选项：全站统一标签源（不含 ALL）
  const tagOptions = useMemo(
    () => Object.entries(TAG_LABELS).filter(([key]) => key !== 'ALL'),
    []
  );

  // 国家选项：从当前新闻窗口派生（名称 + 国家代码，后端按代码校验）
  const { data: newsMap } = useAllNews();
  const countryOptions = useMemo(() => {
    const m = new Map<string, string>();
    Object.entries(newsMap ?? {}).forEach(([name, items]) => {
      if (!m.has(name) && items[0]?.countryCode) m.set(name, items[0].countryCode);
    });
    return [...m.entries()].sort((a, b) => b[1].length - a[1].length || a[0].localeCompare(b[0]));
  }, [newsMap]);

  // 事件选项：仅在展开「事件」类型时拉取活跃事件（14 天内最近 50 条）
  const { data: events } = useQuery({
    queryKey: ['events', 'add-follow'],
    queryFn: () => eventApi.list(14, 50),
    enabled: addOpen && addType === 'EVENT' && isAuthenticated,
    staleTime: 60_000,
  });
  const eventOptions = useMemo(
    () => (events?.data ?? []).map((e) => ({ id: String(e.id), title: e.title || e.latestTitle || `事件#${e.id}` })),
    [events]
  );

  // 目标列表随类型切换；默认选中第一项，避免 confirm 时空目标
  const targets: { value: string; label: string }[] = useMemo(() => {
    if (addType === 'TAG') return tagOptions.map(([value, label]) => ({ value, label }));
    if (addType === 'COUNTRY') return countryOptions.map(([name, code]) => ({ value: code, label: `${name} (${code})` }));
    return eventOptions.map((e) => ({ value: e.id, label: `${e.id} · ${e.title.slice(0, 42)}` }));
  }, [addType, tagOptions, countryOptions, eventOptions]);
  const validValues = useMemo(() => new Set(targets.map((t) => t.value)), [targets]);
  if (targets.length > 0 && (!addTarget || !validValues.has(addTarget))) {
    setAddTarget(targets[0].value);
  }

  const submitAdd = () => {
    if (!addTarget || !validValues.has(addTarget)) return;
    add.mutate({ type: addType, targetValue: addTarget }, { onSuccess: () => setAddOpen(false) });
  };

  const items = follows ?? [];
  const totalNew = items.reduce((acc, f) => acc + f.newCount, 0);

  return (
    <>
      <div className={addStyles.addBar}>
        <button type="button" className={addStyles.addToggle} onClick={handleAddToggle}>
          {addOpen ? '× 收起' : '＋ 新增关注'}
        </button>
        {addOpen && isAuthenticated && (
          <div className={addStyles.addForm}>
            {ADD_TYPES.map(({ key, label }) => (
              <button
                key={key}
                type="button"
                className={`${addStyles.typeBtn} ${addType === key ? addStyles.typeBtnActive : ''}`}
                onClick={() => setAddType(key)}
              >
                {label}
              </button>
            ))}
            <select
              className={addStyles.addSelect}
              value={addTarget}
              onChange={(e) => setAddTarget(e.target.value)}
            >
              {targets.length === 0 && <option value="">{addType === 'EVENT' ? '近14天暂无活跃事件' : '暂无可选目标'}</option>}
              {targets.map((t) => (
                <option key={t.value} value={t.value}>{t.label}</option>
              ))}
            </select>
            <button
              type="button"
              className={addStyles.addConfirm}
              disabled={!addTarget || add.isPending}
              onClick={submitAdd}
            >
              {add.isPending ? '订阅中...' : '关注'}
            </button>
            <button type="button" className={addStyles.addCancel} onClick={() => setAddOpen(false)}>
              取消
            </button>
          </div>
        )}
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
              点上方「＋ 新增关注」订阅主题 / 国家 / 事件；也可在新闻面板顶部或事件脉络里直接关注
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
        {isAuthenticated && !isLoading && items.length > 0 && (
          <p className={styles.emptyHint} style={{ marginTop: 12 }}>
            共 {items.length} 项关注{totalNew > 0 ? ` · ${totalNew} 条新进展` : ''}
          </p>
        )}
      </div>
    </>
  );
}
