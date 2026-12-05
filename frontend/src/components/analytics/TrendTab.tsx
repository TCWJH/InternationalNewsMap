import { useRef, useEffect, useState } from 'react';
import { useNewsTrends } from '@/hooks/useNewsData';
import { useCountries } from '@/hooks/useCountryData';
import { echarts } from '@/hooks/useECharts';
import { useThemeStore, chartTheme } from '@/stores/themeStore';
import styles from './TrendTab.module.css';

export function TrendTab() {
  const chartRef = useRef<HTMLDivElement>(null);
  const [countryCode, setCountryCode] = useState<string>('');
  const theme = useThemeStore((s) => s.theme);
  const ct = chartTheme(theme);

  const { data: trend, isLoading } = useNewsTrends(7, countryCode || undefined);
  const { data: countries } = useCountries();

  useEffect(() => {
    if (!trend || !chartRef.current) return;

    const chart = echarts.getInstanceByDom(chartRef.current) ?? echarts.init(chartRef.current);
    const points = trend.trendPoints;
    // 按日期排序（从早到晚）
    const sortedPoints = [...points].sort((a, b) => new Date(a.date).getTime() - new Date(b.date).getTime());
    const dates = sortedPoints.map(p => p.date.substring(5));
    const techData = sortedPoints.map(p => p.techCount);
    const economyData = sortedPoints.map(p => p.economyCount);
    const energyData = sortedPoints.map(p => p.energyCount);
    const politicsData = sortedPoints.map(p => p.politicsCount);
    const healthData = sortedPoints.map(p => p.healthCount);
    const defenseData = sortedPoints.map(p => p.defenseCount);
    const disasterData = sortedPoints.map(p => p.disasterCount);
    const justiceData = sortedPoints.map(p => p.justiceCount);
    const sportsData = sortedPoints.map(p => p.sportsCount);
    const entertainmentData = sortedPoints.map(p => p.entertainmentCount);
    const generalData = sortedPoints.map(p => p.generalCount);

    chart.setOption({
      backgroundColor: 'transparent',
      tooltip: {
        trigger: 'axis',
        backgroundColor: ct.tooltipBg,
        borderColor: ct.tooltipBorder,
        textStyle: { color: ct.textSecondary },
      },
      legend: {
        data: ['科技', '经济', '能源', '政治', '卫生', '防务', '灾害', '司法', '体育', '娱乐', '综合'],
        top: 0,
        textStyle: { color: ct.textSecondary, fontSize: 9 },
      },
      grid: { left: 30, right: 15, top: 35, bottom: 30 },
      xAxis: {
        type: 'category',
        data: dates,
        boundaryGap: false,
        axisLabel: { color: ct.axisLabel, fontSize: 8 },
      },
      yAxis: {
        type: 'value',
        minInterval: 1,
        splitLine: { lineStyle: { color: ct.splitLine } },
        axisLabel: { color: ct.axisLabel, fontSize: 8 },
      },
      series: [
        { name: '科技', type: 'line', data: techData, lineStyle: { color: '#79c0ff' }, itemStyle: { color: '#79c0ff' } },
        { name: '经济', type: 'line', data: economyData, lineStyle: { color: '#ffa657' }, itemStyle: { color: '#ffa657' } },
        { name: '能源', type: 'line', data: energyData, lineStyle: { color: '#56d364' }, itemStyle: { color: '#56d364' } },
        { name: '政治', type: 'line', data: politicsData, lineStyle: { color: '#d2a8ff' }, itemStyle: { color: '#d2a8ff' } },
        { name: '卫生', type: 'line', data: healthData, lineStyle: { color: '#f778ba' }, itemStyle: { color: '#f778ba' } },
        { name: '防务', type: 'line', data: defenseData, lineStyle: { color: '#e3b341' }, itemStyle: { color: '#e3b341' } },
        { name: '灾害', type: 'line', data: disasterData, lineStyle: { color: '#fdba74' }, itemStyle: { color: '#fdba74' } },
        { name: '司法', type: 'line', data: justiceData, lineStyle: { color: '#7dd3fc' }, itemStyle: { color: '#7dd3fc' } },
        { name: '体育', type: 'line', data: sportsData, lineStyle: { color: '#86efac' }, itemStyle: { color: '#86efac' } },
        { name: '娱乐', type: 'line', data: entertainmentData, lineStyle: { color: '#f9a8d4' }, itemStyle: { color: '#f9a8d4' } },
        { name: '综合', type: 'line', data: generalData, lineStyle: { color: '#8b949e' }, itemStyle: { color: '#8b949e' } },
      ],
    });

    const handleResize = () => chart.resize();
    window.addEventListener('resize', handleResize);
    return () => {
      window.removeEventListener('resize', handleResize);
      if (chartRef.current) echarts.getInstanceByDom(chartRef.current)?.dispose();
    };
  }, [trend, ct]);

  if (isLoading) {
    return <div className={styles.loading}>Loading trends...</div>;
  }

  return (
    <div className={styles.container}>
      <div className={styles.header}>
        <span className={styles.title}>新闻趋势 // 7日</span>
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