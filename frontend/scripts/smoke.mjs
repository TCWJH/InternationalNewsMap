/* 全站冒烟测试：页面加载 / 面板开闭 / Esc 分层 / 新闻详情 / 主题切换 / 错误与 404 收集 */
import { chromium } from 'playwright-core';

const BASE = 'http://localhost:8080/InternationalNewsMap/';
const results = [];
const log = (name, ok, extra = '') => {
  results.push(`${ok ? 'PASS' : 'FAIL'}  ${name}${extra ? '  (' + extra + ')' : ''}`);
};

async function main() {
  const browser = await chromium.launch({ channel: 'msedge', headless: true });
  const page = await browser.newPage({ viewport: { width: 1600, height: 900 } });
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
  await page.waitForTimeout(4000); // 等开屏动画结束 + 地图/新闻数据就绪（SSE 长连接会阻塞 networkidle，不能用）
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

  // 8. 主题切换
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
