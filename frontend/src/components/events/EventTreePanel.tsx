import { useEffect, useMemo, useRef, useState } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useAuthStore } from '@/stores/authStore';
import { useFollows, useFollowMutations } from '@/hooks/useFollows';
import { eventApi } from '@/api/events';
import { TAG_LABELS_SHORT as TAG_LABELS } from '@/data/tagLabels';
import type { EventSummary, NewsItemDTO } from '@/types';
import styles from './EventTreePanel.module.css';

const DAY_OPTIONS = [7, 14, 30];

function formatTime(iso?: string): string {
  if (!iso) return '--';
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return iso;
  const mm = String(d.getMonth() + 1).padStart(2, '0');
  const dd = String(d.getDate()).padStart(2, '0');
  const hh = String(d.getHours()).padStart(2, '0');
  const mi = String(d.getMinutes()).padStart(2, '0');
  return `${mm}-${dd} ${hh}:${mi}`;
}

function severityClass(severity: string): string {
  if (severity === 'CRIT') return styles.crit;
  if (severity === 'WARN') return styles.warn;
  return styles.stbl;
}

export function EventTreePanel() {
  const isOpen = useUiStore((s) => s.isEventPanelOpen);
  const closeEventPanel = useUiStore((s) => s.closeEventPanel);
  const openNewsDetail = useUiStore((s) => s.openNewsDetail);

  const isAuthenticated = useAuthStore((s) => s.isAuthenticated);
  const openLogin = useUiStore((s) => s.openLogin);
  const { data: follows } = useFollows();
  const { add: addFollow } = useFollowMutations();
  const followedEventIds = new Set((follows ?? []).filter((f) => f.type === 'EVENT').map((f) => f.targetValue));

  const toggleEventFollow = (eventId: number) => {
    if (!isAuthenticated) { openLogin(); return; }
    const value = String(eventId);
    if (!followedEventIds.has(value)) addFollow.mutate({ type: 'EVENT', targetValue: value });
  };

  const [days, setDays] = useState(14);
  const [events, setEvents] = useState<EventSummary[]>([]);
  const [expandedId, setExpandedId] = useState<number | null>(null);
  const [detail, setDetail] = useState<EventSummary | null>(null);

  // 打开面板时重置选中态并重新拉取（渲染期调整模式，避免 effect 内同步 setState）
  const [wasOpen, setWasOpen] = useState(isOpen);
  const [openSeq, setOpenSeq] = useState(0);
  if (wasOpen !== isOpen) {
    setWasOpen(isOpen);
    if (isOpen) {
      setOpenSeq((c) => c + 1);
      setExpandedId(null);
      setDetail(null);
    }
  }

  // loading 派生自 loadedKey：key 不匹配当前 openSeq+days 即视为加载中
  const [loadedKey, setLoadedKey] = useState('');
  const requestKey = `${openSeq}:${days}`;
  const loading = isOpen && loadedKey !== requestKey;

  useEffect(() => {
    if (!isOpen) return;
    let alive = true;
    eventApi
      .list(days, 60)
      .then((res) => {
        if (alive) setEvents(Array.isArray(res.data) ? res.data : []);
      })
      .catch(() => {
        if (alive) setEvents([]);
      })
      .finally(() => {
        if (alive) setLoadedKey(requestKey);
      });
    return () => {
      alive = false;
    };
  }, [isOpen, days, requestKey]);

  // 请求序号守卫：快速连点两个事件时，只有最后一次点击的响应才会渲染
  const detailReqRef = useRef(0);

  // 子主题分节：后端分不出节（sections 为空/单节）时保持平铺时间线
  const grouped = useMemo<{ label: string | null; items: NewsItemDTO[] }[] | null>(() => {
    const chain = detail?.news ?? [];
    const sections = detail?.sections;
    if (!chain.length || !sections || sections.length === 0) return null;
    const byId = new Map(chain.map((n) => [n.id, n]));
    const used = new Set<number>();
    const groups = sections
      .map((s) => ({
        label: s.label,
        items: s.newsIds
          .map((id) => byId.get(id))
          .filter((n): n is NewsItemDTO => {
            if (!n || used.has(n.id)) return false;
            used.add(n.id);
            return true;
          }),
      }))
      .filter((g) => g.items.length > 0);
    const rest = chain.filter((n) => !used.has(n.id));
    if (rest.length > 0) groups.push({ label: null, items: rest });
    return groups.length > 1 ? groups : null;
  }, [detail]);

  const handleExpand = async (id: number) => {
    if (expandedId === id) {
      setExpandedId(null);
      setDetail(null);
      return;
    }
    const req = ++detailReqRef.current;
    setExpandedId(id);
    setDetail(null);
    try {
      const res = await eventApi.detail(id);
      if (req === detailReqRef.current) setDetail(res.data);
    } catch {
      if (req === detailReqRef.current) setDetail(null);
    }
  };

  return (
    <div className={`ovl ${isOpen ? 'ovl-open' : 'ovl-hidden'}`}>
      <div className="ovl-header">
        <span className="ovl-title">事件脉络</span>
        <span className="ovl-sub">EVENT CHAIN</span>
        <button className="ovl-close" onClick={closeEventPanel} title="关闭">✕</button>
      </div>

      <div className={styles.filters}>
        {DAY_OPTIONS.map((d) => (
          <button
            key={d}
            className={`${styles.filterBtn} ${days === d ? styles.active : ''}`}
            onClick={() => setDays(d)}
          >
            近 {d} 天
          </button>
        ))}
        <span className={styles.count}>{events.length} 个事件</span>
      </div>

      <div className={styles.body}>
        {loading && <div className={styles.hint}>正在加载事件链...</div>}
        {!loading && events.length === 0 && (
          <div className={styles.hint}>
            暂无活跃事件
            <br />
            <span className={styles.hintSub}>新闻采集后会自动按事件归并</span>
          </div>
        )}

        {events.map((event) => {
          const expanded = expandedId === event.id;
          const chain = detail?.news ?? [];
          return (
            <div key={event.id} className={`${styles.event} ${expanded ? styles.eventOpen : ''}`}>
              <div className={styles.eventHead} onClick={() => handleExpand(event.id)}>
                <span className={`${styles.severityBar} ${severityClass(event.severity)}`} />
                <div className={styles.eventMain}>
                  <div className={styles.eventTitle}>{event.title}</div>
                  <div className={styles.eventMeta}>
                    <span>{event.countryName || event.countryCode}</span>
                    <span className={styles.sep}>·</span>
                    <span>{TAG_LABELS[event.tag] || event.tag}</span>
                    <span className={styles.sep}>·</span>
                    <span>{event.newsCount} 条报道</span>
                    <span className={styles.sep}>·</span>
                    <span>追踪 {event.trackedDays || 1} 天</span>
                  </div>
                </div>
                <button
                  className={`${styles.followBtn} ${followedEventIds.has(String(event.id)) ? styles.following : ''}`}
                  onClick={(e) => {
                    e.stopPropagation();
                    toggleEventFollow(event.id);
                  }}
                  title={followedEventIds.has(String(event.id)) ? '已关注该事件' : '关注该事件，有新进展时提示'}
                >
                  {followedEventIds.has(String(event.id)) ? '✦' : '☆'}
                </button>
                <span className={`${styles.chevron} ${expanded ? styles.chevronOpen : ''}`}>›</span>
              </div>

              {expanded && (
                <div className={styles.tree}>
                  {detail === null && <div className={styles.hintSub}>加载时间线...</div>}

                  {detail !== null && grouped === null && (
                    <ul className={styles.chain}>
                      {chain.map((n, idx) => (
                        <li key={n.id} className={styles.node}>
                          <span className={`${styles.nodeDot} ${severityClass(n.severity)}`} />
                          <div
                            className={styles.nodeBody}
                            onClick={(e) => {
                              e.stopPropagation();
                              openNewsDetail(n.id);
                            }}
                          >
                            <div className={styles.nodeTitle}>
                              {idx === 0 && <span className={styles.originTag}>起点</span>}
                              {n.title}
                            </div>
                            {n.summary && <div className={styles.nodeSummary}>{n.summary}</div>}
                            <div className={styles.nodeMeta}>
                              <span className={styles.nodeFlag}>{n.countryCode}</span>
                              {formatTime(n.publishedAt)} · {TAG_LABELS[n.tag] || n.tag}
                            </div>
                          </div>
                        </li>
                      ))}
                    </ul>
                  )}

                  {detail !== null && grouped !== null && grouped.map((g, gi) => (
                    <div key={g.label ?? '__misc'} className={styles.section}>
                      <div className={styles.sectionHead}>
                        <span className={styles.sectionTitle}>{g.label ?? '其他进展'}</span>
                        <span className={styles.sectionCount}>{g.items.length} 条</span>
                      </div>
                      <ul className={styles.chain}>
                        {g.items.map((n, idx) => (
                          <li key={n.id} className={styles.node}>
                            <span className={`${styles.nodeDot} ${severityClass(n.severity)}`} />
                            <div
                              className={styles.nodeBody}
                              onClick={(e) => {
                                e.stopPropagation();
                                openNewsDetail(n.id);
                              }}
                            >
                              <div className={styles.nodeTitle}>
                                {gi === 0 && idx === 0 && <span className={styles.originTag}>起点</span>}
                                {n.title}
                              </div>
                              {n.summary && <div className={styles.nodeSummary}>{n.summary}</div>}
                              <div className={styles.nodeMeta}>
                                <span className={styles.nodeFlag}>{n.countryCode}</span>
                                {formatTime(n.publishedAt)} · {TAG_LABELS[n.tag] || n.tag}
                              </div>
                            </div>
                          </li>
                        ))}
                      </ul>
                    </div>
                  ))}

                  {detail !== null && chain.length === 0 && (
                    <div className={styles.onlyOne}>该事件暂无有效报道</div>
                  )}
                </div>
              )}
            </div>
          );
        })}
      </div>
    </div>
  );
}
