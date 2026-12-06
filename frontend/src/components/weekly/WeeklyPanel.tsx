import { useState } from 'react';
import { useUiStore } from '@/stores/uiStore';
import { useT, tagI18nKey, type I18nKey } from '@/i18n';
import { useWeekly, useWeeklyWeeks } from '@/hooks/useWeekly';
import styles from './WeeklyPanel.module.css';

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

function shortDate(date: string): string {
  return date ? date.slice(5).replace('-', '/') : '--';
}

function sevClass(severity: string): string {
  if (severity === 'CRIT') return styles.sevCrit;
  if (severity === 'WARN') return styles.sevWarn;
  return styles.sevStbl;
}

export function WeeklyPanel() {
  const t = useT();
  const isOpen = useUiStore((s) => s.isWeeklyOpen);
  const closeWeekly = useUiStore((s) => s.closeWeekly);
  const openNewsDetail = useUiStore((s) => s.openNewsDetail);

  const [pickerWeek, setPickerWeek] = useState<string | undefined>(undefined);
  const { data, isLoading } = useWeekly(isOpen ? pickerWeek : undefined);
  const { data: weeks } = useWeeklyWeeks();

  const stats = data && !data.empty
    ? data.stats
    : { newsCount: 0, eventCount: 0, newEventCount: 0, critCount: 0, warnCount: 0, countryCount: 0, prevNewsCount: 0, prevCritCount: 0 };
  const maxTrend = Math.max(1, ...(data?.dailyTrend ?? []).map((d) => d.count));
  const maxTag = Math.max(1, ...(data?.tagDistribution ?? []).map((t) => t.count));
  const maxCountry = Math.max(1, ...(data?.topCountries ?? []).map((c) => c.count));

  return (
    <div className={`ovl ${isOpen ? 'ovl-open' : 'ovl-hidden'}`}>
      <div className="ovl-header">
        <span className="ovl-title">每周简报</span>
        <span className="ovl-sub">WEEKLY REPORT</span>
        {data && !data.empty && (
          <span className="ovl-stamp">
            {shortDate(data.weekStart)} – {shortDate(data.weekEnd)}
            {data.frozen ? ' · 已定稿' : ` · 数据截至 ${data.generatedAt?.slice(11, 16)}`}
          </span>
        )}
        <button className="ovl-close" onClick={closeWeekly} title="关闭">✕</button>
      </div>

      {/* 周期切换轨 */}
      {weeks && weeks.length > 1 && (
        <div className={styles.weekTrack}>
          {weeks.map((w) => (
            <button
              key={w.weekStart}
              className={`${styles.weekChip} ${(pickerWeek ?? data?.weekStart) === w.weekStart ? styles.weekChipActive : ''}`}
              onClick={() => setPickerWeek(w.weekStart)}
            >
              {shortDate(w.weekStart)}
            </button>
          ))}
        </div>
      )}

      <div className={styles.body}>
        {isLoading ? (
          <p className={styles.empty}>加载中...</p>
        ) : !data || data.empty ? (
          <p className={styles.empty}>该周期暂无数据</p>
        ) : (
          <>
            {/* 数字概览 */}
            <div className={styles.statsGrid}>
              <div className={styles.statCard}>
                <span className={styles.statNum}>{stats.newsCount}</span>
                <span className={styles.statLabel}>本周报道</span>
                <span className={`${styles.delta} ${stats.newsCount >= stats.prevNewsCount ? styles.up : styles.down}`}>
                  上周 {stats.prevNewsCount}
                </span>
              </div>
              <div className={styles.statCard}>
                <span className={styles.statNum}>{stats.eventCount}</span>
                <span className={styles.statLabel}>推进事件</span>
                <span className={styles.delta}>新起 {stats.newEventCount}</span>
              </div>
              <div className={styles.statCard}>
                <span className={`${styles.statNum} ${styles.crit}`}>{stats.critCount}</span>
                <span className={styles.statLabel}>危急报道</span>
                <span className={styles.delta}>上周 {stats.prevCritCount}</span>
              </div>
              <div className={styles.statCard}>
                <span className={styles.statNum}>{stats.countryCount}</span>
                <span className={styles.statLabel}>涉及国家</span>
              </div>
            </div>

            {/* LLM 综述（未配置 LLM 时后端返回 null，退回信号列表） */}
            {data.narrative && (
              <div className={styles.narrative}>{data.narrative}</div>
            )}

            {/* 一句话信号 */}
            <ul className={styles.signals}>
              {data.signals.map((sig, i) => (
                <li key={i}>{sig}</li>
              ))}
            </ul>

            <div className={styles.twoCol}>
              {/* 7 天趋势 */}
              <section className={styles.section}>
                <h3 className={styles.sectionTitle}>每日报道量</h3>
                <div className={styles.trendBars}>
                  {data.dailyTrend.map((d) => (
                    <div key={d.date} className={styles.trendCol}>
                      <div className={styles.trendBarWrap}>
                        <div
                          className={styles.trendBar}
                          style={{ height: `${Math.max(4, (d.count / maxTrend) * 100)}%` }}
                          title={`${d.date}: ${d.count} 条`}
                        />
                      </div>
                      <span className={styles.trendNum}>{d.count}</span>
                      <span className={styles.trendDate}>{shortDate(d.date)}</span>
                    </div>
                  ))}
                </div>
              </section>

              {/* 主题分布 */}
              <section className={styles.section}>
                <h3 className={styles.sectionTitle}>主题分布</h3>
                <div className={styles.tagRows}>
                  {data.tagDistribution.map((tg) => (
                    <div key={tg.tag} className={styles.tagRow}>
                      <span className={`${styles.tagBadge} ${TAG_CLASS[tg.tag] ?? ''}`}>{t(tagI18nKey(tg.tag))}</span>
                      <div className={styles.tagBarWrap}>
                        <div className={styles.tagBar} style={{ width: `${(tg.count / maxTag) * 100}%` }} />
                      </div>
                      <span className={styles.tagNum}>{tg.count}</span>
                    </div>
                  ))}
                </div>
              </section>
            </div>

            {/* Top 事件 + 区域热度 并排（宽屏填充，避免右侧留白） */}
            <div className={styles.twoCol}>
              <section className={styles.section}>
                <h3 className={styles.sectionTitle}>本周 Top 事件</h3>
              <ol className={styles.eventList}>
                {data.topEvents.map((e, i) => (
                  <li
                    key={e.eventId}
                    className={`${styles.eventRow} ${e.latestNewsId ? '' : styles.eventNoLink}`}
                    onClick={() => e.latestNewsId && openNewsDetail(e.latestNewsId)}
                    title={e.latestNewsId ? '点击查看该事件最新报道' : '该事件暂无可打开的报道'}
                  >
                    <span className={styles.rank}>{i + 1}</span>
                    <div className={styles.eventMain}>
                      <span className={styles.eventTitle}>{e.title}</span>
                      <span className={styles.eventMeta}>
                        {e.countryName} · {t('weeklyReportsCount', { n: e.newsCount })} · {t('weeklySpan', { v: e.days })}
                      </span>
                    </div>
                    <span className={`${styles.tagBadge} ${TAG_CLASS[e.tag] ?? ''}`}>{t(tagI18nKey(e.tag))}</span>
                    <span className={`${styles.sevBadge} ${sevClass(e.severity)}`}>{t(('sev' + e.severity) as I18nKey)}</span>
                  </li>
                ))}
              </ol>
            </section>

              {/* 区域热度 */}
              <section className={styles.section}>
                <h3 className={styles.sectionTitle}>区域热度 Top 10（含上周对照）</h3>
                <div className={styles.countryRows}>
                  {data.topCountries.map((c) => {
                    const diff = c.count - c.prevCount;
                    return (
                      <div key={c.code} className={styles.countryRow}>
                        <span className={styles.countryName}>{c.nameCn}</span>
                        <div className={styles.countryBarWrap}>
                          <div className={styles.countryBar} style={{ width: `${(c.count / maxCountry) * 100}%` }} />
                        </div>
                        <span className={styles.countryNum}>{c.count}</span>
                        <span className={`${styles.countryDiff} ${diff > 0 ? styles.up : diff < 0 ? styles.down : ''}`}>
                          {c.prevCount > 0 ? (diff > 0 ? `+${diff}` : String(diff)) : 'new'}
                        </span>
                      </div>
                    );
                  })}
                </div>
              </section>
            </div>
          </>
        )}
      </div>
    </div>
  );
}
