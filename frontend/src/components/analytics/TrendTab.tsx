import { useRef, useEffect, useState } from 'react';
import { useNewsTrends } from '@/hooks/useNewsData';
import { useCountries } from '@/hooks/useCountryData';
import { echarts } from '@/hooks/useECharts';
import styles from './TrendTab.module.css';

export function TrendTab() {
  const chartRef = useRef<HTMLDivElement>(null);
  const [countryCode, setCountryCode] = useState<string>('');

  const { data: trend, isLoading } = useNewsTrends(7, countryCode || undefined);
  const { data: countries } = useCountries();

  useEffect(() => {
    if (!trend || !chartRef.current) return;

    const chart = echarts.init(chartRef.current);
    const points = trend.trendPoints;
    // 按日期排序（从早到晚）
    const sortedPoints = [...points].sort((a, b) => new Date(a.date).getTime() - new Date(b.date).getTime());
    const dates = sortedPoints.map(p => p.date.substring(5));
    const techData = sortedPoints.map(p => p.techCount);
    const economyData = sortedPoints.map(p => p.economyCount);
    const energyData = sortedPoints.map(p => p.energyCount);

    chart.setOption({
      backgroundColor: 'transparent',
      tooltip: {
        trigger: 'axis',
        backgroundColor: 'rgba(13,17,23,0.9)',
        borderColor: 'rgba(88,166,255,0.2)',
        textStyle: { color: '#8b949e' },
      },
      legend: {
        data: ['科技', '经济', '能源'],
        top: 0,
        textStyle: { color: '#8b949e', fontSize: 9 },
      },
      grid: { left: 30, right: 15, top: 35, bottom: 30 },
      xAxis: {
        type: 'category',
        data: dates,
        boundaryGap: false,
        axisLabel: { color: '#484f58', fontSize: 8 },
      },
      yAxis: {
        type: 'value',
        minInterval: 1,
        splitLine: { lineStyle: { color: 'rgba(255,255,255,0.05)' } },
        axisLabel: { color: '#484f58', fontSize: 8 },
      },
      series: [
        { name: '科技', type: 'line', data: techData, lineStyle: { color: '#79c0ff' }, itemStyle: { color: '#79c0ff' }, areaStyle: { color: 'rgba(121,192,255,0.1)' } },
        { name: '经济', type: 'line', data: economyData, lineStyle: { color: '#ffa657' }, itemStyle: { color: '#ffa657' }, areaStyle: { color: 'rgba(255,165,87,0.1)' } },
        { name: '能源', type: 'line', data: energyData, lineStyle: { color: '#56d364' }, itemStyle: { color: '#56d364' }, areaStyle: { color: 'rgba(86,211,100,0.1)' } },
      ],
    });

    const handleResize = () => chart.resize();
    window.addEventListener('resize', handleResize);
    return () => window.removeEventListener('resize', handleResize);
  }, [trend]);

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