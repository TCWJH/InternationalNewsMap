// 诊断：i18n 补全回归——英文模式下收藏中心/新闻详情/简报徽章无中文残留
import { chromium } from 'playwright-core';

const BASE = 'http://localhost:8080/InternationalNewsMap/';
const results = [];
const log = (name, ok, extra = '') => {
  results.push(`${ok ? 'PASS' : 'FAIL'}  ${name}${extra ? '  (' + extra + ')' : ''}`);
  console.log(results[results.length - 1]);
};

const browser = await chromium.launch({ channel: 'msedge', headless: true });
const page = await browser.newPage({ viewport: { width: 1600, height: 900 } });
const errors = [];
page.on('pageerror', (e) => errors.push(String(e)));

await page.goto(BASE, { waitUntil: 'networkidle', timeout: 60000 });
await page.waitForTimeout(2500);

// 切英文：打开设置覆盖层
await page.evaluate(() => {
  const btn = document.querySelector('[class*="gearBtn"], [title*="偏好"], button[class*="settings"]');
});
// 直接改 localStorage + 重载最稳
await page.evaluate(() => localStorage.setItem('newsmap_lang', 'en'));
await page.reload({ waitUntil: 'networkidle' });
await page.waitForTimeout(2500);

// 1. 英文模式打开收藏中心（顶栏 ☆ 按钮）
const opened = await page.evaluate(() => {
  const btns = [...document.querySelectorAll('button')];
  const star = btns.find((b) => ['☆', '★'].includes(b.textContent.trim()));
  if (star) { star.click(); return true; }
  return false;
});
await page.waitForTimeout(1200);
const bmText = await page.evaluate(() => document.querySelector('[class*="ovl-open"]')?.textContent ?? '');
const zhInBookmark = (bmText.match(/[\u4e00-\u9fa5]+/g) || []).slice(0, 8);
log('收藏中心打开', opened);
log('英文模式收藏中心无中文残留', bmText.length > 0 && zhInBookmark.length === 0, zhInBookmark.join('/'));

// 2. CSV 导出按钮存在（i18n 后仍可见）
const hasExport = bmText.includes('Export CSV') && bmText.includes('Export JSON');
log('英文导出按钮文案', hasExport);

await page.screenshot({ path: 'diag-i18n-en-bookmark.png' });
await page.keyboard.press('Escape');

// 3. 中文模式切回：刷新后详情面板徽章应为中文
await page.evaluate(() => localStorage.setItem('newsmap_lang', 'zh'));
await page.reload({ waitUntil: 'networkidle' });
await page.waitForTimeout(2500);
// 先点侧栏分类打开新闻面板，再点卡片标题打开详情
const panelOpened = await page.evaluate(() => {
  const btn = [...document.querySelectorAll('button')].find((b) => /科技动态|经济金融/.test(b.textContent));
  if (btn) { btn.click(); return true; }
  return false;
});
log('新闻面板入口点击', panelOpened);
// 复刻 diag-notes-editor 的双击坐标方式（第一次落遮罩/侧栏，第二次真正进分类）
const clickCategory = async () => {
  const box = await page.evaluate(() => {
    const els = Array.from(document.querySelectorAll('button,div'));
    const el = els.find((e) => e.textContent.includes('经济金融') && e.offsetParent && e.getBoundingClientRect().top < window.innerHeight);
    if (!el) return null;
    const r = el.getBoundingClientRect();
    return { x: r.x + r.width / 2, y: r.y + r.height / 2 };
  });
  if (box) await page.mouse.click(box.x, box.y);
};
await clickCategory();
await page.waitForTimeout(700);
await clickCategory();
await page.waitForTimeout(2000);
// 等待新闻卡片渲染（数据查询异步，10 秒内）
let cardsReady = true;
try {
  await page.waitForFunction(() => {
    return [...document.querySelectorAll('div[class*="card"],div[class*="item"]')].some(
      (el) => el.offsetParent && el.getBoundingClientRect().left > 1000
    );
  }, { timeout: 10000 });
} catch { cardsReady = false; }
log('新闻卡片渲染', cardsReady);
const clicked = cardsReady && await page.evaluate(() => {
  const cards = [...document.querySelectorAll('div[class*="card"],div[class*="item"]')]
    .filter((el) => el.offsetParent && el.getBoundingClientRect().left > 1000);
  if (cards[0]) { cards[0].click(); return true; }
  return false;
});
await page.waitForTimeout(1500);
const detailText = await page.evaluate(() => {
  const el = [...document.querySelectorAll('[class*="detail"]')].find(
    (d) => d.getBoundingClientRect().width > 0 && d.getBoundingClientRect().width < 1200
  );
  return el?.textContent ?? '';
});
log('新闻面板打开', panelOpened);
const hasZhTag = /科技|经济|政治|防务|卫生|灾害|司法|体育|文娱|能源|综合/.test(detailText);
log('详情面板打开', clicked && detailText.length > 0);
log('中文模式详情徽章为中文分类', hasZhTag, hasZhTag ? '' : detailText.slice(0, 80));

await page.screenshot({ path: 'diag-i18n-zh-detail.png' });
console.log('JS errors:', errors.length ? errors.join(' | ') : 'none');
const allPass = results.every((r) => r.startsWith('PASS')) && errors.length === 0;
console.log(allPass ? 'I18N_PASS' : 'I18N_FAIL');
await browser.close();
process.exit(allPass ? 0 : 1);
