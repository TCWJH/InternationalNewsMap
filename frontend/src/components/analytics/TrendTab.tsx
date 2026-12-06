import { useRef, useEffect, useMemo, useState } from 'react';
import { useNewsTrends } from '@/hooks/useNewsData';
import { useCountries } from '@/hooks/useCountryData';
import { echarts } from '@/hooks/useECharts';
import { useThemeStore, chartTheme } from '@/stores/themeStore';
import styles from './TrendTab.module.css';

/** 分类定义：键与趋势数据字段一一对应 */
const CATEGORIES: { key: string; name: string; color: string }[] = [
  { key: 'tech', name: '科技', color: '#79c0ff' },
  { key: 'economy', name: '经济', color: '#ffa657' },
  { key: 'energy', name: '能源', color: '#56d364' },
  { key: 'politics', name: '政治', color: '#d2a8ff' },
  { key: 'health', name: '卫生', color: '#f778ba' },
  { key: 'defense', name: '防务', color: '#e3b341' },
  { key: 'disaster', name: '灾害', color: '#fdba74' },
  { key: 'justice', name: '司法', color: '#7dd3fc' },
  { key: 'sports', name: '体育', color: '#86efac' },
  { key: 'entertainment', name: '娱乐', color: '#f9a8d4' },
  { key: 'general', name: '综合', color: '#8b949e' },
];

export function TrendTab() {
  const chartRef = useRef<HTMLDivElement>(null);
  const [countryCode, setCountryCode] = useState<string>('');
  const theme = useThemeStore((s) => s.theme);
  // chartTheme 每次调用返回新对象，必须 memo 稳定引用，否则 effect 无限重跑
  const ct = useMemo(() => chartTheme(theme), [theme]);

  const { data: trend, isLoading } = useNewsTrends(7, countryCode || undefined);
  const { data: countries } = useCountries();

  // 前 5 大类（按 7 日总量）：标题提示 + 图表强调共用，useMemo 派生避免 effect 内 setState
  const topNames = useMemo(() => {
    if (!trend) return [];
    const totals = CATEGORIES.map((c) => ({
      name: c.name,
      total: trend.trendPoints.reduce((sum, p) => sum + ((p as unknown as Record<string, number>)[`${c.key}Count`] || 0), 0),
    }));
    return [...totals]
      .sort((a, b) => b.total - a.total)
      .slice(0, 5)
      .map((t) => t.name);
  }, [trend]);

  useEffect(() => {
    if (!trend || !chartRef.current) return;

    const chart = echarts.getInstanceByDom(chartRef.current) ?? echarts.init(chartRef.current);
    const points = [...trend.trendPoints].sort(
      (a, b) => new Date(a.date).getTime() - new Date(b.date).getTime()
    );
    const dates = points.map((p) => p.date.substring(5));

    chart.setOption(
      {
        backgroundColor: 'transparent',
        tooltip: {
          trigger: 'axis',
          backgroundColor: ct.tooltipBg,
          borderColor: ct.tooltipBorder,
          textStyle: { color: ct.textSecondary, fontFamily: 'monospace', fontSize: 11 },
          order: 'valueDesc',
        },
        legend: {
          type: 'scroll',
          data: CATEGORIES.map((c) => c.name),
          top: 6,
          icon: 'roundRect',
          itemWidth: 12,
          itemHeight: 4,
          itemGap: 10,
          textStyle: { color: ct.textSecondary, fontSize: 10, fontFamily: 'monospace' },
          inactiveColor: '#4a5058',
          pageIconColor: ct.textSecondary,
          pageIconInactiveColor: '#4a5058',
          pageTextStyle: { color: ct.textSecondary, fontSize: 9 },
        },
        grid: { left: 40, right: 20, top: 40, bottom: 28 },
        xAxis: {
          type: 'category',
          data: dates,
          boundaryGap: false,
          axisLine: { lineStyle: { color: ct.splitLine } },
          axisTick: { show: false },
          axisLabel: { color: ct.axisLabel, fontSize: 9, fontFamily: 'monospace' },
        },
        yAxis: {
          type: 'value',
          minInterval: 1,
          splitLine: { lineStyle: { color: ct.splitLine, type: 'dashed' } },
          axisLabel: { color: ct.axisLabel, fontSize: 9, fontFamily: 'monospace' },
        },
        series: CATEGORIES.map((c) => {
          const data = points.map((p) => (p as unknown as Record<string, number>)[`${c.key}Count`] || 0);
          const emphasized = topNames.includes(c.name);
          return {
            name: c.name,
            type: 'line',
            data,
            smooth: 0.4,
            showSymbol: false,
            symbol: 'circle',
            symbolSize: 5,
            // 前 5 大类：加粗 + 渐变面积强调；其余弱化为背景参考线
            lineStyle: {
              color: c.color,
              width: emphasized ? 2.2 : 1,
              opacity: emphasized ? 1 : 0.35,
            },
            itemStyle: { color: c.color },
            areaStyle: emphasized
              ? {
                  color: {
                    type: 'linear', x: 0, y: 0, x2: 0, y2: 1,
                    colorStops: [
                      { offset: 0, color: c.color + '38' },
                      { offset: 1, color: c.color + '00' },
                    ],
                  },
                }
              : undefined,
            emphasis: {
              focus: 'series',
              lineStyle: { width: 2.6, opacity: 1 },
              areaStyle: { opacity: 0.9 },
            },
            z: emphasized ? 5 : 2,
          };
        }),
      },
      { notMerge: true }
    );

    const handleResize = () => chart.resize();
    window.addEventListener('resize', handleResize);
    return () => {
      window.removeEventListener('resize', handleResize);
      // 用 effect 内捕获的实例（避免 cleanup 时读到已变化的 ref）
      chart.dispose();
    };
  }, [trend, ct, topNames]);

  if (isLoading) {
    return <div className={styles.loading}>Loading trends...</div>;
  }

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <span className={styles.title}>新闻趋势 · 7 日</span>
        {topNames.length > 0 && (
          <span className={styles.focusHint}>
            重点：<b>{topNames.join(' / ')}</b>
          </span>
        )}
        <select
          className={styles.select}
          value={countryCode}
          onChange={(e) => setCountryCode(e.target.value)}
        >
          <option value="">全球</option>
          {countries?.map((c) => (
            <option key={c.code} value={c.code}>{c.nameCn}</option>
          ))}
        </select>
      </div>
      <div className={styles.chartBox} ref={chartRef} />
    </div>
  );
}
