import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import App from './App.tsx';
import { useMapStore } from './stores/mapStore';
import { continents } from './data/continents';
import './styles/overlay-panel.css';
import './styles/tagBadges.css';

// 调试钩子：控制台/自动化测试可直接操作地图视口状态
(window as unknown as Record<string, unknown>).__mapStore = useMapStore;
(window as unknown as Record<string, unknown>).__continents = continents;

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
);
