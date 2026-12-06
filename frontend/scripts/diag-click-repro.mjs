import { chromium } from 'playwright-core';
const BASE = 'http://localhost:5173/InternationalNewsMap/';
const browser = await chromium.launch({ channel: 'msedge', headless: true });
const page = await browser.newPage({ viewport: { width: 1600, height: 900 } });
const errors = [];
page.on('pageerror', (e) => errors.push(e.message));
await page.goto(BASE, { waitUntil: 'domcontentloaded', timeout: 30000 });
await page.waitForSelector('canvas', { timeout: 15000 });
await page.waitForTimeout(2000);
const canvas = await page.locator('canvas').first();
const box = await canvas.boundingBox();
const cx = box.x + box.width / 2, cy = box.y + box.height / 2;
// 悬浮等待大洲情报框出现（确认悬停在国家上）
for (let i = 0; i < 5; i++) {
  await page.mouse.move(cx, cy);
  await page.waitForTimeout(500);
  const p = await page.evaluate(() => {
    const d = Array.from(document.querySelectorAll('div')).find(
      (x) => /popup/.test(String(x.className)) && /visible/.test(String(x.className)) && x.offsetParent
    );
    return d ? d.textContent.slice(0, 40) : null;
  });
  if (p) { console.log('popup:', p); break; }
}
await page.mouse.click(cx, cy);
await page.waitForTimeout(1000);
const opened = await page.evaluate(() => {
  const t = Array.from(document.querySelectorAll('div')).find((d) => /title/.test(String(d.className)) && d.offsetParent && d.textContent.trim() === '非洲');
  return t ? Math.round(t.getBoundingClientRect().left) : null;
});
console.log('panel title left:', opened, opened && opened < 1600 ? 'OPENED' : 'NOT-OPENED');
console.log('JS errors:', errors.length ? errors.join(' | ') : 'none');
await browser.close();
