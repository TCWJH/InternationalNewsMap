import { chromium } from 'playwright-core';
const BASE = 'http://localhost:5173/InternationalNewsMap/';
const browser = await chromium.launch({ channel: 'msedge', headless: true });
const page = await browser.newPage({ viewport: { width: 1600, height: 900 } });
const errors = [];
page.on('pageerror', (e) => errors.push(e.message));
await page.goto(BASE, { waitUntil: 'domcontentloaded', timeout: 30000 });
await page.waitForSelector('canvas', { timeout: 15000 });
await page.waitForTimeout(3000);

// rAF 帧率（空闲状态 4 秒）
await page.evaluate(() => {
  window.__frames = 0;
  const tick = () => { window.__frames++; requestAnimationFrame(tick); };
  requestAnimationFrame(tick);
  window.__longTasks = 0;
  new PerformanceObserver((l) => { window.__longTasks += l.getEntries().length; })
    .observe({ entryTypes: ['longtask'] });
});
await page.waitForTimeout(4000);
const { fps, longTasks } = await page.evaluate(() => ({ fps: window.__frames / 4, longTasks: window.__longTasks }));
const anims = await page.evaluate(() => document.getAnimations().map((a) => ({ name: a.animationName || a.id, state: a.playState })));
console.log(`idle fps=${fps.toFixed(1)}, longtasks(4s)=${longTasks}`);
console.log('active animations:', JSON.stringify(anims.slice(0, 12)));

// CDP CPU profile 采样 5 秒
const cdp = await page.context().newCDPSession(page);
await cdp.send('Profiler.enable');
await cdp.send('Profiler.start');
await page.waitForTimeout(5000);
const { profile } = await cdp.send('Profiler.stop');

// 汇总自耗时（self time）最热的节点
const nodes = new Map(profile.nodes.map((n) => [n.id, n]));
const selfHits = new Map();
for (const id of profile.samples) {
  const n = nodes.get(id);
  if (!n) continue;
  const f = n.callFrame;
  const url = (f.url || '').replace(/^.*\/(src|node_modules)\//, '$1/');
  const key = `${f.functionName || '(anonymous)'} @ ${url}:${f.lineNumber}`;
  selfHits.set(key, (selfHits.get(key) || 0) + 1);
}
const top = [...selfHits.entries()].sort((a, b) => b[1] - a[1]).slice(0, 15);
console.log('\n--- CPU self-time top 15 (5s sample) ---');
top.forEach(([k, v]) => console.log(String(v).padStart(6), k));
console.log('JS errors:', errors.length ? errors.join(' | ') : 'none');
await browser.close();
