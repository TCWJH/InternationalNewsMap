import { chromium } from 'playwright-core';
const BASE = 'http://localhost:5173/InternationalNewsMap/';
const browser = await chromium.launch({ channel: 'msedge', headless: true });
const page = await browser.newPage({ viewport: { width: 1600, height: 900 } });
await page.goto(BASE, { waitUntil: 'domcontentloaded', timeout: 30000 });
await page.waitForSelector('canvas', { timeout: 15000 });
await page.waitForTimeout(2500);

const measure = async (label, fn) => {
  await page.evaluate(() => {
    window.__lt = 0; window.__ltMax = 0;
    new PerformanceObserver((l) => {
      for (const e of l.getEntries()) { window.__lt++; window.__ltMax = Math.max(window.__ltMax, e.duration); }
    }).observe({ entryTypes: ['longtask'] });
  });
  const t0 = Date.now();
  await fn();
  const r = await page.evaluate(() => ({ lt: window.__lt, max: Math.round(window.__ltMax) }));
  console.log(`${label}: wall=${Date.now() - t0}ms longtasks=${r.lt} max=${r.max}ms`);
};

// 1. 打开数据分析（重图表）
await measure('打开数据分析面板', async () => {
  await page.evaluate(() => Array.from(document.querySelectorAll('button')).find((b) => b.textContent.includes('数据分析'))?.click());
  await page.waitForTimeout(1500);
});
await page.keyboard.press('Escape');
await page.waitForTimeout(400);

// 2. 地图拖拽 1.5s（优化后）
await measure('地图拖拽1.5s', async () => {
  const box = await page.locator('canvas').first().boundingBox();
  const cx = box.x + box.width / 2, cy = box.y + box.height / 2;
  await page.mouse.move(cx, cy);
  await page.mouse.down();
  const t0 = Date.now();
  let i = 0;
  while (Date.now() - t0 < 1500) {
    await page.mouse.move(cx + (i % 20) * 15 - 140, cy + Math.sin(i / 3) * 100);
    await page.waitForTimeout(10);
    i++;
  }
  await page.mouse.up();
  await page.waitForTimeout(300);
});

// 3. 鼠标在地图上快速移动（悬浮情报框）
await measure('地图悬浮移动1.5s', async () => {
  const box = await page.locator('canvas').first().boundingBox();
  const cx = box.x + box.width / 2, cy = box.y + box.height / 2;
  const t0 = Date.now();
  let i = 0;
  while (Date.now() - t0 < 1500) {
    await page.mouse.move(cx + Math.cos(i / 4) * 200, cy + Math.sin(i / 4) * 150);
    await page.waitForTimeout(10);
    i++;
  }
});

// 4. 打开新闻面板+滚动列表
await measure('打开新闻面板并滚动', async () => {
  await page.evaluate(() => {
    const els = Array.from(document.querySelectorAll('button,div'));
    els.find((e) => e.textContent.includes('全部新闻') && e.offsetParent)?.click();
  });
  await page.waitForTimeout(900);
  for (let i = 0; i < 12; i++) {
    await page.mouse.wheel(0, 400);
    await page.waitForTimeout(100);
  }
});
await page.keyboard.press('Escape');
console.log('done');
await browser.close();
