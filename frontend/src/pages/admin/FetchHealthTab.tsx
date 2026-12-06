import { useEffect, useRef, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { adminApi } from '@/api/admin';
import { echarts } from '@/hooks/useECharts';
import styles from './AdminPage.module.css';

function epochTime(ms: number): string {
  return new Date(ms).toLocaleTimeString('zh-CN', { hour12: false });
}

/** 采集健康：通道状态 / 各源统计 / 最近采集轮 */
export function FetchHealthTab() {
  const { data, isLoading } = useQuery({
    queryKey: ['admin', 'fetchHealth'],
    queryFn: async () => (await adminApi.getFetchHealth()).data,
    refetchInterval: 30_000,
  });

  // 采集趋势（落库数据，跨重启）：与面板其余 30 秒自动刷新解耦，5 分钟刷一次足够
  const [trendDays, setTrendDays] = useState(7);
  const { data: trend } = useQuery({
    queryKey: ['admin', 'fetchTrend', trendDays],
    queryFn: async () => (await adminApi.getFetchTrend(trendDays)).data,
    refetchInterval: 300_000,
  });

  const trendRef = useRef<HTMLDivElement>(null);
  useEffect(() => {
    if (!trend || trend.length === 0 || !trendRef.current) return;
    const chart = echarts.getInstanceByDom(trendRef.current) ?? echarts.init(trendRef.current);
    const sorted = [...trend].sort((a, b) => a.date.localeCompare(b.date));
    chart.setOption({
      backgroundColor: 'transparent',
      tooltip: {
        trigger: 'axis',
        backgroundColor: 'rgba(13,17,23,0.9)',
        borderColor: 'rgba(88,166,255,0.2)',
        textStyle: { color: '#8b949e' },
        valueFormatter: (v: unknown) => `${Number(v ?? 0)} 条`,
      },
      legend: {
        top: 0,
        textStyle: { color: '#8b949e', fontSize: 11 },
        itemWidth: 12,
        itemHeight: 8,
      },
      grid: { left: 36, right: 12, top: 28, bottom: 22 },
      xAxis: {
        type: 'category',
        data: sorted.map((d) => d.date.substring(5)),
        axisLine: { lineStyle: { color: 'rgba(139,148,158,0.25)' } },
        axisLabel: { color: '#8b949e', fontSize: 10 },
        axisTick: { show: false },
      },
      yAxis: {
        type: 'value',
        splitLine: { lineStyle: { color: 'rgba(139,148,158,0.12)' } },
        axisLabel: { color: '#8b949e', fontSize: 10 },
      },
      series: [
        { name: '媒体源', type: 'bar', stack: 'new', data: sorted.map((d) => d.media), barMaxWidth: 26, itemStyle: { color: '#58a6ff' } },
        { name: 'GDELT', type: 'bar', stack: 'new', data: sorted.map((d) => d.gdelt), barMaxWidth: 26, itemStyle: { color: '#d29922' } },
        { name: '国家源', type: 'bar', stack: 'new', data: sorted.map((d) => d.country), barMaxWidth: 26, itemStyle: { color: '#3fb950' } },
      ],
    });
  }, [trend]);

  if (isLoading) return <div className={styles.loading}>加载中...</div>;
  if (!data) return <div className={styles.loading}>暂无健康度数据（等待第一轮采集结束）</div>;

  const s = data.status;
  const recentRounds = [...data.rounds].slice(-10).reverse();
  const sourceEntries = Object.entries(data.sources).sort(
    (a, b) => a[0].localeCompare(b[0])
  );

  return (
    <div>
      {/* 通道状态卡片 */}
      <div className={styles.healthStatusRow}>
        <span className={`${styles.healthChip} ${s.roundInProgress ? styles.chipWarn : styles.chipOk}`}>
          {s.roundInProgress ? '● 采集中' : '○ 空闲'}
        </span>
        <span className={`${styles.healthChip} ${s.gdeltBlocked ? styles.chipBad : styles.chipOk}`}>
          GDELT {s.gdeltBlocked ? `熔断至 ${s.gdeltBlockedUntil}` : '正常'}
        </span>
        <span className={`${styles.healthChip} ${s.proxyCooldown ? styles.chipWarn : styles.chipOk}`}>
          rss2json {s.proxyCooldown ? `冷却至 ${s.proxyCooldownUntil}` : '正常'}
        </span>
        <span className={`${styles.healthChip} ${s.llmAvailable ? styles.chipOk : styles.chipWarn}`}>
          LLM {s.llmAvailable ? `可用（今日 ${s.llmCallsToday} 次）` : '降级中'}
        </span>
      </div>
      {s.llmNote && <p className={styles.healthNote}>LLM 状态：{s.llmNote}</p>}

      {/* 采集趋势（落库，跨重启）：看「采集量从哪天开始掉、掉在哪个通道」 */}
      <div className={styles.auditCard}>
        <div className={styles.auditHeader}>
          <span className={styles.auditTitle}>采集趋势（按天，跨重启）</span>
          <span className={styles.trendRange}>
            {[7, 14].map((d) => (
              <button
                key={d}
                className={`${styles.trendRangeBtn} ${trendDays === d ? styles.trendRangeActive : ''}`}
                onClick={() => setTrendDays(d)}
              >
                {d} 天
              </button>
            ))}
          </span>
        </div>
        <div ref={trendRef} className={styles.trendChart} />
        {(!trend || trend.length === 0) && (
          <p className={styles.healthNote}>暂无趋势数据（fetch_round 落库从 2026-11-07 开始，需要积累）</p>
        )}
      </div>

      {/* 最近采集轮 */}
      <div className={styles.auditCard}>
        <div className={styles.auditHeader}>
          <span className={styles.auditTitle}>最近采集轮（每 30 分钟一轮，自动刷新）</span>
        </div>
        <table className={styles.healthTable}>
          <thead>
            <tr>
              <th>开始时间</th><th>耗时</th><th>媒体源</th><th>GDELT</th>
              <th>国家源</th><th>合计新增</th><th>国家通道</th>
            </tr>
          </thead>
          <tbody>
            {recentRounds.map((r, i) => (
              <tr key={i}>
                <td>{epochTime(r.startAt)}</td>
                <td>{(r.durationMs / 1000).toFixed(0)}s</td>
                <td>{r.mediaNew}</td>
                <td>{r.gdeltNew}</td>
                <td>{r.countryNew}</td>
                <td className={r.totalNew > 0 ? styles.healthNew : ''}>{r.totalNew}</td>
                <td>{r.countryOk} 成功 / {r.countryFailed} 失败</td>
              </tr>
            ))}
            {recentRounds.length === 0 && (
              <tr><td colSpan={7} style={{ textAlign: 'center' }}>暂无轮次记录</td></tr>
            )}
          </tbody>
        </table>
      </div>

      {/* 各源统计 */}
      <div className={styles.auditCard}>
        <div className={styles.auditHeader}>
          <span className={styles.auditTitle}>各源统计（自启动累计）</span>
        </div>
        <table className={styles.healthTable}>
          <thead>
            <tr>
              <th>源</th><th>成功</th><th>失败</th><th>最近成功</th><th>最近失败</th>
            </tr>
          </thead>
          <tbody>
            {sourceEntries.map(([name, st]) => (
              <tr key={name}>
                <td>{name}</td>
                <td>{st.successCount}</td>
                <td className={st.failCount > st.successCount ? styles.healthBad : ''}>{st.failCount}</td>
                <td>{st.lastSuccessAt ?? '—'}</td>
                <td>
                  {st.lastFailAt ? `${st.lastFailAt}${st.lastFailStatus ? ` (HTTP ${st.lastFailStatus})` : ''}` : '—'}
                </td>
              </tr>
            ))}
            {sourceEntries.length === 0 && (
              <tr><td colSpan={5} style={{ textAlign: 'center' }}>暂无源记录</td></tr>
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
}
