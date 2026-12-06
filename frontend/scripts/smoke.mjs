/* 全站冒烟测试：页面加载 / 面板开闭 / Esc 分层 / 新闻详情 / 收藏中心 / 地图 LOD / 主题切换 / 错误与 404 收集 */
import { chromium } from 'playwright-core';

const BASE = 'http://localhost:8080/InternationalNewsMap/';
const results = [];
const log = (name, ok, extra = '') => {
  results.push(`${ok ? 'PASS' : 'FAIL'}  ${name}${extra ? '  (' + extra + ')' : ''}`);
};

async function main() {
  const browser = await chromium.launch({ channel: 'msedge', headless: true });
  const page = await browser.newPage({ viewport: { width: 1600, height: 900 } });
  // 注入一条真实收藏：用 /api/news 的分组全量取第一个有效新闻 id（收藏中心测试需要真实行）
  const grouped = await (await fetch(`${BASE}api/news`)).json();
  const seedId = Object.values(grouped)[0]?.[0]?.id ?? null;
  if (seedId != null) {
    await page.addInitScript((id) => localStorage.setItem('news_bookmarks', JSON.stringify([id])), seedId);
  }
  const errors = [];
  const badResponses = [];
  page.on('pageerror', (e) => errors.push('pageerror: ' + e.message));
  page.on('console', (m) => {
    if (m.type() === 'error') errors.push('console: ' + m.text());
  });
  page.on('response', (r) => {
    if (r.status() >= 400) badResponses.push(`${r.status()} ${r.url()}`);
  });

  await page.goto(BASE, { waitUntil: 'domcontentloaded', timeout: 30000 });
  //  DashboardPage 改为开屏结束后懒加载：等待地图 canvas 出现（SSE 长连接会阻塞 networkidle，不能用）
  await page.waitForSelector('canvas', { timeout: 15000 });
  await page.waitForTimeout(800); // 地图数据/新闻就绪
  log('页面加载', true);

  // 1. 地图渲染
  log('地图 canvas', !!(await page.$('canvas')));

  // 2. 打开分类覆盖层（点击侧边栏"科技动态"）
  await page.click('text=科技动态');
  await page.waitForTimeout(800);
  const overlayOpen = await page.evaluate(() =>
    Array.from(document.querySelectorAll('div')).some(
      (d) => d.className && String(d.className).includes('ovl-open')
    )
  );
  log('分类覆盖层打开', overlayOpen);

  // 3. 新闻详情弹窗（点击覆盖层第一行）
  await page.keyboard.press('Escape');
  await page.waitForTimeout(400);
  // 重新打开并点进详情
  await page.click('text=科技动态');
  await page.waitForTimeout(600);
  const rowClicked = await page.evaluate(() => {
    const rows = document.querySelectorAll('[class*="row"]');
    const target = Array.from(rows).find(
      (r) => r.className.includes('row') && r.querySelector('[class*="rowTitle"]')
    );
    if (target) {
      (target).click();
      return true;
    }
    return false;
  });
  await page.waitForTimeout(800);
  const detailOpen = await page.evaluate(() =>
    !!document.querySelector('[class*="detailModal"], [class*="detail"], dialog')
  );
  log('新闻详情打开', rowClicked && detailOpen);

  // 4. Esc 只关详情（覆盖层应仍在）
  await page.keyboard.press('Escape');
  await page.waitForTimeout(500);
  const overlayStillOpen = await page.evaluate(() =>
    Array.from(document.querySelectorAll('div')).some(
      (d) => d.className && String(d.className).includes('ovl-open')
    )
  );
  log('Esc 分层关闭（详情关、覆盖层留）', overlayStillOpen);

  // 5. 再 Esc 关覆盖层
  await page.keyboard.press('Escape');
  await page.waitForTimeout(400);

  // 6. 每日简报面板
  await page.click('[title="每日简报"]');
  await page.waitForTimeout(1000);
  const briefingOpen = await page.evaluate(() =>
    Array.from(document.querySelectorAll('.ovl-title')).some((t) => t.textContent === '每日简报') &&
    Array.from(document.querySelectorAll('.ovl')).some((d) => d.className.includes('ovl-open'))
  );
  log('每日简报打开', briefingOpen);
  // 简报内容渲染：ovl-body 必须有正文（统计条/事件条目）
  const briefingHasContent = await page.evaluate(() => {
    const body = Array.from(document.querySelectorAll('.ovl-body')).find((b) => b.checkVisibility());
    return !!body && (body.textContent ?? '').trim().length > 20;
  });
  log('每日简报内容渲染', briefingHasContent);
  await page.keyboard.press('Escape');
  await page.waitForTimeout(400);

  // 7. 搜索框 + 搜索覆盖层
  await page.click('input[type="text"]');
  await page.fill('input[type="text"]', 'Korea');
  await page.keyboard.press('Enter');
  await page.waitForTimeout(1000);
  const searchOpen = await page.evaluate(() =>
    !!document.querySelector('[class*="searchOverlay"], [class*="overlay"], [class*="search"]')
  );
  log('搜索覆盖层打开', searchOpen);
  await page.keyboard.press('Escape');
  await page.waitForTimeout(300);

  // 8. 收藏中心：种子收藏行 + 分类轨道 + 勾选批量取消 + 导出按钮
  await page.click('[title="收藏中心"]');
  await page.waitForTimeout(1200);
  const bmState = await page.evaluate(() => {
    const open = Array.from(document.querySelectorAll('.ovl')).some((d) => d.className.includes('ovl-open'));
    const title = Array.from(document.querySelectorAll('.ovl-title')).some((t) => t.textContent === '收藏中心');
    const body = Array.from(document.querySelectorAll('.ovl-body')).find((b) => b.checkVisibility());
    const checks = body ? body.querySelectorAll('input[type="checkbox"]') : [];
    const btns = Array.from(document.querySelectorAll('button')).map((b) => b.textContent.trim());
    return {
      open, title,
      rows: checks.length,
      hasExport: btns.includes('导出 CSV') && btns.includes('导出 JSON'),
      hasCategoryTabs: btns.some((b) => b.startsWith('全部 ')),
    };
  });
  log('收藏中心打开+种子行', bmState.open && bmState.title && bmState.rows >= 1 && bmState.hasExport && bmState.hasCategoryTabs,
    `rows=${bmState.rows}`);
  if (bmState.rows > 0) {
    // 勾选第一行 → 批量取消按钮可用 → 点击后收藏行消失
    await page.evaluate(() => {
      const body = Array.from(document.querySelectorAll('.ovl-body')).find((b) => b.checkVisibility());
      body.querySelector('input[type="checkbox"]').click();
    });
    await page.waitForTimeout(300);
    const cancelEnabled = await page.evaluate(() => {
      const btn = Array.from(document.querySelectorAll('button')).find((b) => b.textContent.trim() === '批量取消收藏');
      return !!btn && !btn.disabled;
    });
    await page.evaluate(() => {
      const btn = Array.from(document.querySelectorAll('button')).find((b) => b.textContent.trim() === '批量取消收藏');
      btn.click();
    });
    await page.waitForTimeout(500);
    const afterRemove = await page.evaluate(() => {
      const body = Array.from(document.querySelectorAll('.ovl-body')).find((b) => b.checkVisibility());
      return body ? body.querySelectorAll('input[type="checkbox"]').length : -1;
    });
    log('收藏中心批量取消', cancelEnabled && afterRemove === 0, `before=${bmState.rows} after=${afterRemove}`);
  }
  await page.keyboard.press('Escape');
  await page.waitForTimeout(300);

  // 9. 地图 LOD：大幅缩放 → COUNTRY 层级 + 筹码条 → RESET 回 WORLD
  const darkGeo = await page.evaluate(() => JSON.stringify(window.__inmChart?.getOption()?.geo?.[0] ?? {}));
  const canvasBox = await (await page.$('canvas')).boundingBox();
  const cx = canvasBox.x + canvasBox.width / 2, cy = canvasBox.y + canvasBox.height / 2;
  for (let i = 0; i < 30; i++) {
    await page.mouse.move(cx, cy);
    await page.mouse.wheel(0, -400);
    await page.waitForTimeout(50);
  }
  await page.waitForTimeout(1000);
  const lod = await page.evaluate(() => ({
    zoom: window.__inmChart?.getOption()?.geo?.[0]?.zoom ?? 0,
    hud: (document.querySelector('[class*="zoomCellActive"]') || {}).textContent || 'NONE',
    chips: document.querySelectorAll('button[class*="_chip_"]').length,
  }));
  log('地图 LOD 缩放+筹码条', lod.zoom >= 3.5 && lod.hud === 'COUNTRY' && lod.chips > 0,
    `zoom=${lod.zoom.toFixed(2)} hud=${lod.hud} chips=${lod.chips}`);
  await page.click('[class*="zoomReset"]');
  await page.waitForTimeout(900);
  const resetHud = await page.evaluate(() => (document.querySelector('[class*="zoomCellActive"]') || {}).textContent || 'NONE');
  log('地图 RESET 复位', resetHud === 'WORLD', `hud=${resetHud}`);

  // 10. 主题切换（含地图配色随主题变化校验）
  await page.click('[title="切换亮色主题"]');
  await page.waitForTimeout(800);
  const themeLight = await page.evaluate(() => document.documentElement.dataset.theme === 'light');
  // 亮色下侧栏文字颜色可读性（非纯白）
  const sidebarTextOk = await page.evaluate(() => {
    const el = document.querySelector('[class*="labelMain"]');
    if (!el) return false;
    const c = getComputedStyle(el).color;
    const m = c.match(/(\d+), (\d+), (\d+)/);
    if (!m) return false;
    const [r, g, b] = [+m[1], +m[2], +m[3]];
    return r + g + b < 600; // 亮色主题文字应为深色
  });
  log('亮色主题切换', themeLight && sidebarTextOk, `textReadable=${sidebarTextOk}`);
  const lightGeo = await page.evaluate(() => JSON.stringify(window.__inmChart?.getOption()?.geo?.[0] ?? {}));
  log('地图配色随主题重建', darkGeo !== lightGeo && lightGeo.length > 50);
  await page.click('[title="切换暗色主题"]');
  await page.waitForTimeout(500);
  const themeBack = await page.evaluate(() => document.documentElement.dataset.theme === 'dark');
  log('暗色主题切回', themeBack);

  // 汇总
  console.log(results.join('\n'));
  console.log('\nJS errors:', errors.length ? errors.slice(0, 10) : 'none');
  console.log('HTTP >=400:', badResponses.length ? [...new Set(badResponses)].slice(0, 10) : 'none');
  await browser.close();
  if (results.some((r) => r.startsWith('FAIL'))) process.exit(2);
}

main().catch((e) => {
  console.error('SMOKE FAILED:', e.message);
  process.exit(1);
});
