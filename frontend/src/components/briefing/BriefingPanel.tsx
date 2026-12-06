import { useEffect, useMemo, useState } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useT } from '@/i18n';
import { useReadStore } from '@/stores/readStore';
import { useBriefing, useBriefingDates } from '@/hooks/useBriefing';
import { TAG_LABELS_SHORT as TAG_LABELS } from '@/data/tagLabels';
import type { BriefingHighlight } from '@/types';
import styles from './BriefingPanel.module.css';

const TAG_CLASS: Record<string, string> = {
  TECH: styles.tagTech,
  ECONOMY: styles.tagEconomy,
  ENERGY: styles.tagEnergy,
  POLITICS: styles.tagPolitics,
  HEALTH: styles.tagHealth,
  DEFENSE: styles.tagDefense,
  DISASTER: styles.tagDisaster,
  JUSTICE: styles.tagJustice,
  SPORTS: styles.tagSports,
  ENTERTAINMENT: styles.tagEntertainment,
  GENERAL: styles.tagGeneral,
};

const BADGE_LABELS: Record<string, string> = {
  NEW: '新起',
  UPDATE: '进展',
  ONGOING: '延续',
};

function shortDate(date: string): string {
  return date.slice(5).replace('-', '/');
}

function sevClass(severity: string): string {
  if (severity === 'CRIT') return styles.sevCrit;
  if (severity === 'WARN') return styles.sevWarn;
  return styles.sevStbl;
}

function localToday(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
}

/** 统计数字滚动动画：目标值变化时从 0 滚动到目标（终末地开屏数字风格） */
function useCountUp(target: number, duration = 900): number {
  const [value, setValue] = useState(0);
  useEffect(() => {
    const start = performance.now();
    let raf = 0;
    const tick = (t: number) => {
      const p = Math.min(1, (t - start) / duration);
      setValue(Math.round(target * (1 - Math.pow(1 - p, 3))));
      if (p < 1) raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [target, duration]);
  return value;
}

export function BriefingPanel() {
  const t = useT();
  const isOpen = useUiStore((s) => s.isBriefingOpen);
  const closeBriefing = useUiStore((s) => s.closeBriefing);
  const openNewsDetail = useUiStore((s) => s.openNewsDetail);

  const [pickerDate, setPickerDate] = useState<string | undefined>(undefined);
  const { data, isLoading } = useBriefing(isOpen ? pickerDate : undefined);
  const { data: dates } = useBriefingDates();
  const readNews = useReadStore((s) => s.readNews);
  const markManyRead = useReadStore((s) => s.markManyRead);
  const markBriefingSeen = useReadStore((s) => s.markBriefingSeen);

  // 只在浏览「今天」的简报时记录已看：翻看历史日期不能污染自动弹出的判断依据
  useEffect(() => {
    if (isOpen && data?.date && data.date === localToday()) markBriefingSeen(data.date);
  }, [isOpen, data?.date, markBriefingSeen]);

  // 简报改为默认关闭（不自动弹出），作为可唤出的全天候视图；入口在侧边栏「今日简报」

  const unreadOf = (item: BriefingHighlight) =>
    useReadStore.getState().unreadCount(item.newsIds);

  const allIds = useMemo(() => {
    if (!data) return [];
    const ids = new Set<number>();
    data.highlights.forEach((h) => h.newsIds.forEach((id) => ids.add(id)));
    data.sections.forEach((s) => s.events.forEach((e) => e.newsIds.forEach((id) => ids.add(id))));
    return [...ids];
  }, [data]);

  const unreadTotal = useReadStore.getState().unreadCount(allIds);

  const openHighlight = (item: BriefingHighlight) => {
    if (!item.newsIds.length) return;
    const unread = item.newsIds.filter((id) => readNews[String(id)] === undefined);
    const target = unread.length ? unread[unread.length - 1] : item.newsIds[item.newsIds.length - 1];
    openNewsDetail(target);
  };

  const maxCountry = data?.countries?.[0]?.count ?? 1;

  // 统计数字滚动动画
  const statNews = useCountUp(data?.stats.newsCount ?? 0);
  const statEvents = useCountUp(data?.stats.eventCount ?? 0);
  const statNew = useCountUp(data?.stats.newEventCount ?? 0);
  const statCrit = useCountUp(data?.stats.critCount ?? 0);
  const statCountries = useCountUp(data?.stats.countryCount ?? 0);

  return (
    <div className={`ovl ${isOpen ? 'ovl-open' : 'ovl-hidden'}`}>
      <div className="ovl-header">
        <span className="ovl-title">每日简报</span>
        <span className="ovl-sub">DAILY BRIEF</span>
        {data && (
          <span className="ovl-stamp">
            {data.date}
            {data.frozen ? ' · 已归档' : ` · 数据截至 ${data.generatedAt.slice(11)}`}
          </span>
        )}
        {data && allIds.length > 0 && (
          <span className={styles.progress}>
            {t('briefRead', { done: allIds.length - unreadTotal, total: allIds.length })}
          </span>
        )}
        {data && unreadTotal > 0 && (
          <button className={styles.markAll} onClick={() => markManyRead(allIds)}>
            全部已读
          </button>
        )}
        <button className="ovl-close" onClick={closeBriefing} title="关闭">
          ✕
        </button>
      </div>

      {dates && dates.length > 0 && (
        <div className={styles.dateRail}>
          {dates.map((d) => (
            <button
              key={d.date}
              className={`${styles.dateChip} ${data?.date === d.date ? styles.dateChipActive : ''}`}
              onClick={() => setPickerDate(d.date)}
              title={`${d.date} · ${d.count} 条`}
            >
              <span className={styles.dateChipDay}>{shortDate(d.date)}</span>
              <span className={styles.dateChipCount}>{d.count}</span>
            </button>
          ))}
        </div>
      )}

      <div className={styles.body}>
        {isLoading && <div className={styles.hint}>正在汇总当日情报...</div>}

        {!isLoading && data?.empty && (
          <div className={styles.hint}>
            这一天没有采集到新闻
            <br />
            <span className={styles.hintSub}>采集任务每 30 分钟运行一次，换一天看看</span>
          </div>
        )}

        {!isLoading && data && !data.empty && (
          <>
            <div className={styles.statBar}>
              <div className={styles.stat}>
                <span className={styles.statValue}>{statNews}</span>
                <span className={styles.statLabel}>条报道</span>
              </div>
              <div className={styles.stat}>
                <span className={styles.statValue}>{statEvents}</span>
                <span className={styles.statLabel}>起事件</span>
              </div>
              <div className={styles.stat}>
                <span className={`${styles.statValue} ${styles.statAccent}`}>{statNew}</span>
                <span className={styles.statLabel}>今日新起</span>
              </div>
              <div className={styles.stat}>
                <span className={`${styles.statValue} ${data && data.stats.critCount > 0 ? styles.statDanger : ''}`}>
                  {statCrit}
                </span>
                <span className={styles.statLabel}>危急报道</span>
              </div>
              <div className={styles.stat}>
                <span className={styles.statValue}>{statCountries}</span>
                <span className={styles.statLabel}>个国家/地区</span>
              </div>
            </div>

            {data.signals.length > 0 && (
              <div className={styles.signals}>
                {data.signals.map((s, i) => (
                  <span key={i} className={styles.signal}>
                    {s}
                  </span>
                ))}
              </div>
            )}

            <div className={styles.columns}>
              <section className={styles.mainCol}>
                <div className={styles.sectionTitle}>
                  今日看点
                  <span className={styles.sectionSub}>TOP {data.highlights.length}</span>
                </div>

                {data.highlights.map((item, index) => {
                  const unread = unreadOf(item);
                  return (
                    <div
                      key={item.eventId}
                      className={`${styles.card} ${unread === 0 ? styles.cardRead : ''}`}
                      onClick={() => openHighlight(item)}
                    >
                      <div className={styles.rank}>{String(index + 1).padStart(2, '0')}</div>
                      <div className={styles.cardMain}>
                        <div className={styles.cardTop}>
                          <span className={`${styles.badge} ${styles[`badge${item.badge}`] || ''}`}>
                            {BADGE_LABELS[item.badge] || item.badge}
                          </span>
                          <span className={`${styles.tag} ${TAG_CLASS[item.tag] || styles.tagGeneral}`}>
                            {TAG_LABELS[item.tag] || item.tag}
                          </span>
                          <span className={`${styles.sevDot} ${sevClass(item.severity)}`} />
                          <span className={styles.country}>{item.countryName || item.countryCode}</span>
                        </div>
                        <div className={styles.cardTitle}>{item.title}</div>
                        {item.summary && <div className={styles.cardSummary}>{item.summary}</div>}
                        {item.latestTitle && item.latestTitle !== item.title && !item.summary && (
                          <div className={styles.cardLatest}>最新：{item.latestTitle}</div>
                        )}
                        {item.reasons && item.reasons.length > 0 && (
                          <div className={styles.reasonRow}>
                            {item.reasons.map((r, i) => (
                              <span key={i} className={styles.reasonTag}>{r}</span>
                            ))}
                          </div>
                        )}
                        <div className={styles.cardMeta}>
                          <span>当日 {item.todayReports} 条</span>
                          <span className={styles.sep}>·</span>
                          <span>累计 {item.totalReports} 条</span>
                          {item.trackedDays > 1 && (
                            <>
                              <span className={styles.sep}>·</span>
                              <span>追踪 {item.trackedDays} 天</span>
                            </>
                          )}
                          {item.lastSeen && (
                            <>
                              <span className={styles.sep}>·</span>
                              <span>{item.lastSeen.slice(11)}</span>
                            </>
                          )}
                        </div>
                      </div>
                      {unread > 0 ? (
                        <span className={styles.unread}>{unread} 未读</span>
                      ) : (
                        <span className={styles.readMark}>已读</span>
                      )}
                    </div>
                  );
                })}
              </section>

              <aside className={styles.sideCol}>
                <div className={styles.sectionTitle}>
                  主题速览
                  <span className={styles.sectionSub}>按领域</span>
                </div>

                {data.sections.map((section) => (
                  <div key={section.tag} className={styles.tagGroup}>
                    <div className={styles.tagGroupHead}>
                      <span className={`${styles.tag} ${TAG_CLASS[section.tag] || styles.tagGeneral}`}>
                        {TAG_LABELS[section.tag] || section.tag}
                      </span>
                      <span className={styles.tagGroupCount}>
                        {section.eventCount} 起 · {section.newsCount} 条
                      </span>
                    </div>
                    {section.events.map((e) => (
                      <div
                        key={e.eventId}
                        className={`${styles.miniRow} ${unreadOf(e) === 0 ? styles.miniRowRead : ''}`}
                        onClick={() => openHighlight(e)}
                      >
                        <span className={`${styles.miniBar} ${sevClass(e.severity)}`} />
                        <span className={styles.miniTitle}>{e.title}</span>
                        <span className={styles.miniCount}>{e.todayReports}</span>
                      </div>
                    ))}
                  </div>
                ))}

                {data.countries.length > 0 && (
                  <>
                    <div className={styles.sectionTitle} style={{ marginTop: 20 }}>
                      区域热度
                      <span className={styles.sectionSub}>当日报道量</span>
                    </div>
                    {data.countries.map((c) => (
                      <div key={c.code} className={styles.countryRow}>
                        <span className={styles.countryName}>{c.nameCn}</span>
                        <span className={styles.countryBarWrap}>
                          <span
                            className={styles.countryBar}
                            style={{ width: `${Math.max(6, (c.count / maxCountry) * 100)}%` }}
                          />
                        </span>
                        <span className={styles.countryCount}>{c.count}</span>
                      </div>
                    ))}
                  </>
                )}
              </aside>
            </div>
          </>
        )}
      </div>
    </div>
  );
}
