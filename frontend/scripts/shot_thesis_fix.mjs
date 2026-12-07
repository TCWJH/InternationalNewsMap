/* 补截：6-3 新闻详情、6-12 全局搜索有结果 */
import { chromium } from 'playwright-core';
const BASE = 'http://localhost:5173/InternationalNewsMap/';
const OUT = 'D:/PROGRAM/InternationalNewsMap/docs/figures';
const b = await chromium.launch({ channel: 'msedge', headless: true });
const p = await b.newPage({ viewport: { width: 1920, height: 1080 } });
await p.goto(BASE, { waitUntil: 'domcontentloaded', timeout: 30000 });
await p.waitForSelector('canvas', { timeout: 20000 });
await p.waitForTimeout(6500);

// ---- 6-3 新闻详情 ----
// 点击侧栏"经济金融"打开新闻列表
const clickCat = async () => {
  const box = await p.evaluate(() => {
    const el = [...document.querySelectorAll('button,div')].find(e => e.textContent.includes('经济金融') && e.offsetParent && e.getBoundingClientRect().top < window.innerHeight);
    if (!el) return null; const r = el.getBoundingClientRect(); return { x: r.x + r.width/2, y: r.y + r.height/2 };
  });
  if (box) await p.mouse.click(box.x, box.y);
};
await clickCat(); await p.waitForTimeout(600); await clickCat(); await p.waitForTimeout(2200);
// 点击右侧第一张新闻卡片
const c = await p.evaluate(() => {
  const cards = [...document.querySelectorAll('div[class*="card"],div[class*="item"]')].filter(e => e.offsetParent && e.getBoundingClientRect().left > 1000);
  if (cards[0]) { cards[0].click(); return (cards[0].textContent||'').trim().slice(0,50); }
  return null;
});
console.log('detail card clicked:', c);
await p.waitForTimeout(1600);
await p.screenshot({ path: `${OUT}/run_6_3.png` });
console.log('SHOT 6_3');

// ---- 6-12 全局搜索 ----
await p.keyboard.press('Escape'); await p.waitForTimeout(400);
await p.keyboard.press('Control+k'); await p.waitForTimeout(700);
// 打印当前焦点元素
const focus = await p.evaluate(() => { const a=document.activeElement; return {tag:a?.tagName, ph:a?.placeholder||'', cls:(typeof a?.className==='string'?a.className:'').slice(0,50)} });
console.log('focus after Ctrl+K:', JSON.stringify(focus));
// 明确点击搜索输入框
const input = await p.$('input[placeholder*="搜索"], input[placeholder*="Search"], input[type="text"]');
if (input) { await input.click(); await input.fill('Trump'); }
else { await p.keyboard.type('Trump'); }
await p.waitForTimeout(2000);
const body = await p.locator('body').innerText();
console.log('search shows results:', /RESULTS FOUND|结果|found/i.test(body), 'has Trump:', body.includes('Trump'));
await p.screenshot({ path: `${OUT}/run_6_12.png` });
console.log('SHOT 6_12');

await b.close();
console.log('DONE');
