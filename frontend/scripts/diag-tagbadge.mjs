// 诊断：重构后标签徽章配色是否正确渲染（fb-* 全局类生效）
// 验证：页面出现 fb-* 全局类且 --tag-c 解析为非空颜色，无 JS 错误
import { chromium } from 'playwright-core';

const BASE = 'http://localhost:8080/InternationalNewsMap/';
const browser = await chromium.launch({ channel: 'msedge', headless: true });
const page = await browser.newPage({ viewport: { width: 1600, height: 900 } });
const errors = [];
page.on('pageerror', (e) => errors.push(String(e)));

await page.goto(BASE, { waitUntil: 'networkidle', timeout: 60000 });
await page.waitForTimeout(2500);

const cardCheck = await page.evaluate(() => {
  const fb = [...document.querySelectorAll('[class*="fb-"]')];
  const sample = fb[0];
  const color = sample ? getComputedStyle(sample).getPropertyValue('--tag-c') : '';
  return { fbCount: fb.length, sampleClass: sample?.className ?? '', tagC: color.trim() };
});
console.log('fb-* 徽章元素:', JSON.stringify(cardCheck));

await page.screenshot({ path: 'diag-tagbadge-a.png' });

console.log('JS errors:', errors.length ? errors.join(' | ') : 'none');
const pass = cardCheck.fbCount > 0 && cardCheck.tagC && errors.length === 0;
console.log(pass ? 'TAGBADGE_PASS' : 'TAGBADGE_FAIL');
await browser.close();
process.exit(pass ? 0 : 1);
