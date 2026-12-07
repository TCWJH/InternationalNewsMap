/* 论文运行截图批量生成：图6-1 ~ 图6-16
   前提：前端 5173 + 后端 8080 均已启动，数据库有真实数据。
   输出：docs/figures/run_6_XX.png */
import { chromium } from 'playwright-core';
import path from 'node:path';
import fs from 'node:fs';

const BASE = 'http://localhost:5173/InternationalNewsMap/';
// 输出目录（path 用绝对路径，避免 cwd 歧义）
const OUT = 'D:/PROGRAM/InternationalNewsMap/docs/figures';
const browser = await chromium.launch({ channel: 'msedge', headless: true });
const page = await browser.newPage({ viewport: { width: 1920, height: 1080 }, deviceScaleFactor: 1 });
const errors = [];
page.on('pageerror', e => errors.push('pageerror: ' + e.message));
page.on('console', m => { if (m.type() === 'error' && !m.text().includes('favicon')) errors.push('console: ' + m.text().slice(0, 100)); });

async function shot(name) {
  await page.waitForTimeout(700);
  await page.screenshot({ path: path.join(OUT, `run_${name}.png`) });
  console.log('SHOT', name);
}
async function clickByText(txt, exact = false) {
  return await page.evaluate(({ txt, exact }) => {
    const els = Array.from(document.querySelectorAll('button,[role=button]'));
    const b = els.find(e => {
      const t = (e.textContent || '').trim();
      return e.offsetParent && (exact ? t === txt : t.includes(txt));
    });
    if (b) { b.click(); return true; }
    return false;
  }, { txt, exact });
}
async function goto() {
  await page.goto(BASE, { waitUntil: 'domcontentloaded', timeout: 30000 });
  await page.waitForSelector('canvas', { timeout: 20000 });
  await page.waitForTimeout(6500); // 等待数据加载与动画
}

await goto();

// 图6-1 系统首页全景（暗色主题，全球视图）—— 关闭所有面板，纯地图
await shot('6_1');

// 图6-2 地图三级LOD展示 —— 放大到国家级（点击区域视角里的某大洲/用滚轮放大）
// 用滚轮在地图中心放大两级
const canvas = await page.$('canvas');
if (canvas) {
  const box = await canvas.boundingBox();
  if (box) {
    await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
    for (let i = 0; i < 5; i++) { await page.mouse.wheel(0, -300); await page.waitForTimeout(200); }
    await page.waitForTimeout(1200);
  }
}
await shot('6_2');

// 图6-3 新闻详情档案卡 —— 点击某条新闻（先回到全球并打开今日简报取条目，或点击底部新闻条）
await page.keyboard.press('Escape');
await clickByText('今日简报');
await page.waitForTimeout(1500);
// 点击第一条新闻标题（今日看点里的条目）
const opened = await page.evaluate(() => {
  const els = Array.from(document.querySelectorAll('[class*="item"],[class*="news"],[class*="card"],a,div'));
  const el = els.find(e => e.offsetParent && /Russia calls on French/.test(e.textContent || '') && (e.textContent || '').length < 300);
  if (el) { el.click(); return true; }
  return false;
});
await page.waitForTimeout(1200);
await shot('6_3');

// 图6-4 事件树与时间线 —— 打开事件脉络
await page.keyboard.press('Escape');
await page.waitForTimeout(400);
await clickByText('事件脉络');
await page.waitForTimeout(1800);
// 点击第一个事件展开成员
await page.evaluate(() => {
  const els = Array.from(document.querySelectorAll('[class*="event"],[class*="item"],div'));
  const el = els.find(e => e.offsetParent && /Russia|Putin|Trump|election/i.test(e.textContent||'') && (e.textContent||'').length < 200);
  if (el) el.click();
});
await page.waitForTimeout(1200);
await shot('6_4');

// 图6-5 每日简报
await page.keyboard.press('Escape'); await page.waitForTimeout(300);
await clickByText('今日简报'); await page.waitForTimeout(1800);
await shot('6_5');

// 图6-6 每周简报
await page.keyboard.press('Escape'); await page.waitForTimeout(300);
await clickByText('每周简报'); await page.waitForTimeout(2000);
await shot('6_6');

// 图6-7 收藏中心 —— 未登录是空状态，仍截（说明云同步入口）
await page.keyboard.press('Escape'); await page.waitForTimeout(300);
// 收藏入口可能在终端功能分组；尝试侧栏文字
const bok = await clickByText('收藏');
await page.waitForTimeout(1200);
await shot('6_7');

// 图6-8 数据分析——概览
await page.keyboard.press('Escape'); await page.waitForTimeout(300);
await clickByText('数据分析'); await page.waitForTimeout(1600);
await clickByText('概览', true); await page.waitForTimeout(1400);
await shot('6_8');

// 图6-9 数据分析——趋势
await clickByText('趋势', true); await page.waitForTimeout(1800);
await shot('6_9');

// 图6-10 数据分析——关联
await clickByText('关联', true); await page.waitForTimeout(2200);
await shot('6_10');

// 图6-11 关注面板
await page.keyboard.press('Escape'); await page.waitForTimeout(300);
await clickByText('关注订阅'); await page.waitForTimeout(1400);
await shot('6_11');

// 图6-12 全局搜索 —— Ctrl+K
await page.keyboard.press('Escape'); await page.waitForTimeout(300);
await page.keyboard.press('Control+k'); await page.waitForTimeout(600);
await page.keyboard.type('Russia'); await page.waitForTimeout(1600);
await shot('6_12');

// 图6-13 历史回放 —— 在今日简报面板点历史日期
await page.keyboard.press('Escape'); await page.waitForTimeout(300);
await clickByText('今日简报'); await page.waitForTimeout(1200);
await page.evaluate(() => {
  const els = Array.from(document.querySelectorAll('button'));
  const b = els.find(e => e.offsetParent && /12\/05/.test(e.textContent || ''));
  if (b) b.click();
});
await page.waitForTimeout(1600);
await shot('6_13');

// 图6-14 管理端——新闻与用户管理 —— 需要管理员登录，未登录则截登录引导
await page.keyboard.press('Escape'); await page.waitForTimeout(300);
await clickByText('登录'); await page.waitForTimeout(1000);
await shot('6_14');

// 图6-15 管理端——采集健康度监控 —— 同上（未登录状态，展示登录入口）
await shot('6_15');

// 图6-16 随笔编辑器 —— 打开随笔并新建文档展示编辑器
await page.keyboard.press('Escape'); await page.waitForTimeout(300);
await clickByText('随笔'); await page.waitForTimeout(1300);
const nb = await clickByText('新建文档'); await page.waitForTimeout(1200);
await shot('6_16');

console.log('ERRORS:', errors.length ? [...new Set(errors)].slice(0, 10).join('\n') : 'none');
console.log('ALL DONE');
await browser.close();
