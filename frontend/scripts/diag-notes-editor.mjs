/* 随笔编辑器专项诊断：全局独立层（跨面板存活）+ 创建日期分组 */
import { chromium } from 'playwright-core';

const BASE = 'http://localhost:5173/InternationalNewsMap/';
const results = [];
const log = (name, ok, extra = '') => {
  results.push(`${ok ? 'PASS' : 'FAIL'}  ${name}${extra ? '  (' + extra + ')' : ''}`);
  console.log(results[results.length - 1]);
};

async function main() {
  const browser = await chromium.launch({ channel: 'msedge', headless: true });
  const page = await browser.newPage({ viewport: { width: 1600, height: 900 } });
  const errors = [];
  page.on('pageerror', (e) => errors.push('pageerror: ' + e.message));
  page.on('console', (m) => { if (m.type() === 'error') errors.push('console: ' + m.text()); });

  await page.goto(BASE, { waitUntil: 'domcontentloaded', timeout: 30000 });
  await page.waitForSelector('canvas', { timeout: 15000 });
  await page.waitForTimeout(1500);

  // ---- 1. 打开随笔面板 + 新建文档弹窗 ----
  try {
    await page.click('text=随笔', { timeout: 8000 });
  } catch (e) {
    console.log('STEP1 click text=随笔 failed:', String(e).slice(0, 300));
    // 兜底：直接点侧栏按钮
    await page.evaluate(() => {
      const els = Array.from(document.querySelectorAll('button'));
      const btn = els.find((b) => b.textContent.includes('随笔'));
      if (btn) btn.click();
    });
    await page.waitForTimeout(700);
  }
  await page.waitForTimeout(700);
  try {
    await page.click('text=新建文档', { timeout: 8000 });
  } catch (e) {
    console.log('STEP1 click text=新建文档 failed:', String(e).slice(0, 300));
    await page.evaluate(() => {
      const els = Array.from(document.querySelectorAll('button'));
      const btn = els.find((b) => b.textContent.includes('新建文档'));
      if (btn) btn.click();
    });
    await page.waitForTimeout(400);
  }
  const editorOpen1 = await page.evaluate(() => {
    const ta = document.querySelector('textarea[class*="contentInput"]');
    return !!ta && ta.getBoundingClientRect().width > 100;
  });
  log('随笔面板+新建弹窗打开', editorOpen1);

  // ---- 2. 输入内容（未保存）→ 关掉随笔面板（点遮罩）→ 点经济金融分类 → 弹窗仍开启 ----
  await page.fill('textarea[class*="contentInput"]', '来自经济金融新闻的记录测试');
  // 遮罩在侧栏之上：第一次坐标点击落在遮罩上关闭面板，第二次才落到分类入口
  const catBox = await page.evaluate(() => {
    const els = Array.from(document.querySelectorAll('button,div'));
    const el = els.find((e) => e.textContent.includes('经济金融') && e.offsetParent && e.getBoundingClientRect().top < window.innerHeight);
    if (!el) return null;
    const r = el.getBoundingClientRect();
    return { x: r.x + r.width / 2, y: r.y + r.height / 2 };
  });
  await page.mouse.click(catBox.x, catBox.y); // 关闭随笔面板
  await page.waitForTimeout(600);
  await page.mouse.click(catBox.x, catBox.y); // 打开经济金融新闻面板
  await page.waitForTimeout(800);
  const editorSurvives = await page.evaluate(() => {
    const ta = document.querySelector('textarea[class*="contentInput"]');
    if (!ta) return { visible: false, kept: false };
    const r = ta.getBoundingClientRect();
    const inViewport = r.left >= 0 && r.left < window.innerWidth;
    return { visible: inViewport, kept: ta.value.includes('经济金融新闻') };
  });
  log('点击经济金融分类后弹窗仍开启', editorSurvives.visible);
  log('未保存内容未丢失', editorSurvives.kept);

  // ---- 3. 点击一条新闻打开详情 → 弹窗仍开启且可继续输入 ----
  const newsCard = await page.evaluateHandle(() => {
    const els = Array.from(document.querySelectorAll('button,div[class*="card"],div[class*="item"]'));
    return els.find((e) => e.getBoundingClientRect().left > 1000 && e.getBoundingClientRect().top > 200 && e.offsetParent);
  });
  if (newsCard.asElement()) {
    try { await newsCard.asElement().click({ timeout: 2000 }); } catch { /* 面板结构差异时跳过 */ }
    await page.waitForTimeout(800);
  }
  await page.keyboard.type('追加记录', { delay: 30 });
  const editorSurvives2 = await page.evaluate(() => {
    const ta = document.querySelector('textarea[class*="contentInput"]');
    if (!ta) return { visible: false, text: '' };
    const r = ta.getBoundingClientRect();
    return { visible: r.left >= 0 && r.left < window.innerWidth, text: ta.value };
  });
  log('打开新闻详情后弹窗仍开启可输入', editorSurvives2.visible && editorSurvives2.text.includes('追加记录'));

  // ---- 4. Ctrl+S 保存 → localStorage 写入 ----
  await page.keyboard.down('Control');
  await page.keyboard.press('KeyS');
  await page.keyboard.up('Control');
  await page.waitForTimeout(400);
  const saved = await page.evaluate(() => {
    const raw = localStorage.getItem('newsmap_notes.v1');
    const arr = raw ? JSON.parse(raw) : [];
    return { n: arr.length, hit: arr.some((d) => d.content.includes('经济金融新闻')) };
  });
  log('Ctrl+S 跨流程保存成功', saved.n >= 1 && saved.hit, JSON.stringify(saved));

  // ---- 5. Esc 关弹窗与详情层 → 程序化点击随笔入口 → 分组头（今天）存在 ----
  await page.keyboard.press('Escape');
  await page.waitForTimeout(300);
  await page.keyboard.press('Escape');
  await page.waitForTimeout(300);
  await page.evaluate(() => {
    const els = Array.from(document.querySelectorAll('button'));
    const btn = els.find((b) => b.textContent.includes('随笔'));
    if (btn) btn.click();
  });
  await page.waitForTimeout(600);
  const grouped = await page.evaluate(() => {
    const els = Array.from(document.querySelectorAll('span,div'));
    const today = els.some((e) => e.textContent === '// 今天' && e.offsetParent);
    const docs = els.some((e) => /^DOCS: \d+$/.test(e.textContent.trim()) && e.offsetParent);
    return { today, docs };
  });
  log('列表按创建日期分组（// 今天 分组头）', grouped.today && grouped.docs, JSON.stringify(grouped));

  // ---- 清理测试数据 ----
  await page.evaluate(() => localStorage.removeItem('newsmap_notes.v1'));

  const jsErrors = errors.filter((e) => !e.includes('favicon'));
  console.log('\nJS errors:', jsErrors.length === 0 ? 'none' : jsErrors.join('\n'));
  const fails = results.filter((r) => r.startsWith('FAIL')).length;
  console.log(`\n${results.length - fails}/${results.length} 项通过`);
  await browser.close();
  process.exit(fails === 0 && jsErrors.length === 0 ? 0 : 1);
}

main().catch((e) => { console.error('FATAL', e); process.exit(1); });
