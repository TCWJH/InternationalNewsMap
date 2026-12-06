/* 设置覆盖层行为诊断：打开设置不关闭其它面板，关闭后原样恢复 */
import { chromium } from 'playwright-core';

const BASE = 'http://localhost:5173/InternationalNewsMap/';
const log = (name, ok, extra = '') => console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}${extra ? '  (' + extra + ')' : ''}`);

async function main() {
  const browser = await chromium.launch({ channel: 'msedge', headless: true });
  const page = await browser.newPage({ viewport: { width: 1600, height: 900 } });
  const errors = [];
  page.on('pageerror', (e) => errors.push('pageerror: ' + e.message));
  page.on('console', (m) => { if (m.type() === 'error') errors.push('console: ' + m.text()); });

  await page.goto(BASE, { waitUntil: 'domcontentloaded', timeout: 30000 });
  await page.waitForSelector('canvas', { timeout: 15000 });
  await page.waitForTimeout(1500);

  const gear = () => page.evaluate(() => {
    const els = Array.from(document.querySelectorAll('button'));
    return els.findIndex((b) => (b.title || '').includes('设置') || (b.getAttribute('title') || '').toLowerCase() === 'settings');
  });

  // 打开随笔面板（作为"被关闭对象"的样本）
  await page.evaluate(() => {
    const els = Array.from(document.querySelectorAll('button'));
    const btn = els.find((b) => b.textContent.includes('随笔'));
    if (btn) btn.click();
  });
  await page.waitForTimeout(600);
  const notesVisible1 = await page.evaluate(() => {
    const els = Array.from(document.querySelectorAll('button'));
    return els.some((b) => b.textContent.includes('新建文档') && b.offsetParent);
  });
  log('随笔面板已打开', notesVisible1);

  // 点击设置齿轮 → 设置打开，随笔面板状态保留
  const gi = await gear();
  await page.evaluate((i) => document.querySelectorAll('button')[i].click(), gi);
  await page.waitForTimeout(600);
  const settingsOpen = await page.evaluate(() => {
    const els = Array.from(document.querySelectorAll('div,span'));
    return els.some((e) => /随笔存储|快捷键|设置/.test(e.textContent) && e.offsetParent && e.textContent.length < 60);
  });
  log('设置覆盖层打开', settingsOpen);

  // Esc 关闭设置 → 随笔面板原样恢复
  await page.keyboard.press('Escape');
  await page.waitForTimeout(600);
  const notesVisible2 = await page.evaluate(() => {
    const els = Array.from(document.querySelectorAll('button'));
    return els.some((b) => b.textContent.includes('新建文档') && b.offsetParent);
  });
  log('关闭设置后随笔面板恢复', notesVisible2);

  const jsErrors = errors.filter((e) => !e.includes('favicon'));
  console.log('\nJS errors:', jsErrors.length === 0 ? 'none' : jsErrors.join('\n'));
  await browser.close();
  process.exit(jsErrors.length === 0 ? 0 : 1);
}

main().catch((e) => { console.error('FATAL', e); process.exit(1); });
