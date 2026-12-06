import { chromium } from 'playwright-core';
const BASE = 'http://localhost:5173/InternationalNewsMap/';
const browser = await chromium.launch({ channel: 'msedge', headless: true });
const page = await browser.newPage({ viewport: { width: 1600, height: 900 } });
const errors = [];
page.on('pageerror', (e) => errors.push(e.message));
await page.goto(BASE, { waitUntil: 'domcontentloaded', timeout: 30000 });
await page.waitForSelector('canvas', { timeout: 15000 });
await page.waitForTimeout(1500);
// 打开数据分析（侧栏入口）
await page.evaluate(() => {
  const els = Array.from(document.querySelectorAll('button'));
  const btn = els.find((b) => b.textContent.includes('数据分析'));
  if (btn) btn.click();
});
await page.waitForTimeout(1200);
// 趋势 tab
await page.evaluate(() => {
  const els = Array.from(document.querySelectorAll('button'));
  const btn = els.find((b) => b.textContent.trim() === '趋势');
  if (btn) btn.click();
});
await page.waitForTimeout(2000);
await page.screenshot({ path: 'shot-trend-new.png' });
// 关联 tab
await page.evaluate(() => {
  const els = Array.from(document.querySelectorAll('button'));
  const btn = els.find((b) => b.textContent.trim() === '关联');
  if (btn) btn.click();
});
await page.waitForTimeout(2500);
await page.screenshot({ path: 'shot-corr-new.png' });
console.log('errors:', errors.length ? errors.join('\n') : 'none');
await browser.close();
