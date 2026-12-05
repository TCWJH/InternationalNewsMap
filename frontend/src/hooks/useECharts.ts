import { useEffect, useRef, useState, useCallback, type RefObject, type DependencyList } from 'react';
import * as echarts from 'echarts/core';
import { MapChart, ScatterChart, PieChart, BarChart, LineChart, GraphChart } from 'echarts/charts';
import {
  GeoComponent,
  TooltipComponent,
  LegendComponent,
  TitleComponent,
  GridComponent,
} from 'echarts/components';
import { CanvasRenderer } from 'echarts/renderers';
import type { EChartsOption } from 'echarts';

// 注册必要的组件
echarts.use([
  MapChart,
  ScatterChart,
  PieChart,
  BarChart,
  LineChart,
  GraphChart,
  GeoComponent,
  TooltipComponent,
  LegendComponent,
  TitleComponent,
  GridComponent,
  CanvasRenderer,
]);

export { echarts };

interface UseEChartsReturn {
  chartInstance: echarts.ECharts | null;
  setOption: (option: EChartsOption, notMerge?: boolean) => void;
  resize: () => void;
}

export function useECharts(
  containerRef: RefObject<HTMLDivElement | null>,
  options: EChartsOption | null,
  deps: DependencyList = []
): UseEChartsReturn {
  const chartRef = useRef<echarts.ECharts | null>(null);
  // 实例用 state 持有：创建/销毁触发依赖它的下游 effect 重新运行，
  // 且避免渲染期读取 ref（react-hooks/refs 规则）
  const [chartInstance, setChartInstance] = useState<echarts.ECharts | null>(null);

  // 初始化（容器在首次渲染时即挂载，mount-only 即可）
  useEffect(() => {
    const container = containerRef.current;
    if (!container) return;

    const chart = echarts.init(container, undefined, { renderer: 'canvas' });
    chartRef.current = chart;
    setChartInstance(chart);
    // 调试钩子：暴露实例供控制台排查（同名实例互相覆盖，取最后创建的）
    const debugWindow = window as unknown as Record<string, unknown>;
    debugWindow.__inmChart = chart;

    return () => {
      chart.dispose();
      chartRef.current = null;
      if (debugWindow.__inmChart === chart) delete debugWindow.__inmChart;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps -- containerRef.current 在挂载时即稳定，无需作为依赖
  }, []);

  // 更新 options
  useEffect(() => {
    const chart = chartRef.current;
    if (!chart || !options) return;
    chart.setOption(options, false);
    // eslint-disable-next-line react-hooks/exhaustive-deps -- deps 由调用方显式声明
  }, [options, ...deps]);

  // 响应式 resize
  useEffect(() => {
    const handleResize = () => {
      chartRef.current?.resize();
    };

    let timeout: ReturnType<typeof setTimeout>;
    const debouncedResize = () => {
      clearTimeout(timeout);
      timeout = setTimeout(handleResize, 100);
    };

    window.addEventListener('resize', debouncedResize);
    return () => {
      window.removeEventListener('resize', debouncedResize);
      clearTimeout(timeout);
    };
  }, []);

  const setOption = useCallback((opt: EChartsOption, notMerge = false) => {
    chartRef.current?.setOption(opt, notMerge);
  }, []);

  const resize = useCallback(() => {
    chartRef.current?.resize();
  }, []);

  return { chartInstance, setOption, resize };
}
