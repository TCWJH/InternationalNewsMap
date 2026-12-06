import { chromium } from 'playwright-core';
import { readFileSync } from 'node:fs';
const BASE = 'http://localhost:5173/InternationalNewsMap/';
const browser = await chromium.launch({ channel: 'msedge', headless: true });
const page = await browser.newPage({ viewport: { width: 1600, height: 900 } });
const errors = [];
page.on('pageerror', (e) => errors.push(e.message));
await page.goto(BASE, { waitUntil: 'domcontentloaded', timeout: 30000 });
await page.waitForSelector('canvas', { timeout: 15000 });
await page.waitForTimeout(2000);

await page.evaluate(() => {
  window.__frames = 0;
  const tick = () => { window.__frames++; requestAnimationFrame(tick); };
  requestAnimationFrame(tick);
});
await page.screenshot({ path: 'pan-before.png' });

const box = await page.locator('canvas').first().boundingBox();
const cx = box.x + box.width / 2, cy = box.y + box.height / 2;
await page.mouse.move(cx, cy);
await page.mouse.down();
const t0 = Date.now();
let i = 0;
while (Date.now() - t0 < 2000) {
  const p = (Date.now() - t0) / 2000;
  await page.mouse.move(cx + Math.sin(p * Math.PI * 4) * 220, cy + Math.cos(p * Math.PI * 4) * 120);
  await page.waitForTimeout(8);
  i++;
}
await page.mouse.up();
await page.waitForTimeout(400);
const frames = await page.evaluate(() => window.__frames);
const fps = Math.round(frames / 2);
await page.screenshot({ path: 'pan-after.png' });

const moved = readFileSync('pan-before.png').equals(readFileSync('pan-after.png')) === false;
console.log(`drag mousemoves=${i}, raf fps=${fps}`);
console.log(`map visually moved after drag: ${moved}`);
console.log('JS errors:', errors.length ? errors.join(' | ') : 'none');
const pass = fps >= 45 && errors.length === 0 && moved;
console.log(pass ? 'PAN_PERF_PASS' : 'PAN_PERF_FAIL');
await browser.close();
process.exit(pass ? 0 : 1);
