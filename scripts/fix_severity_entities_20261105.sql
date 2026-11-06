-- =============================================================
-- 存量数据修正：严重度误报 + 标题 HTML 实体清洗
-- 背景：旧代码用 contains 匹配严重度，award/aware/software 中的 "war"、
--       skill 中的 "kill"、体育 striker 中的 "strike" 全部误判为危急；
--       RSS 标题中的 HTML 实体（&amp; 等）未反转义直接入库。
-- 代码侧已改为词边界正则（NewsFetchService.detectSeverity）+ unescapeHtml。
-- 本脚本对存量数据做同样处理（仅基于 title，库中无 description 列）。
-- 执行注意：Windows mysql 客户端必须加 --default-character-set=utf8mb4
-- 回滚方式：news_item_sev_backup_20261105 备份表（id + title + severity）
-- =============================================================

-- 1. 备份
CREATE TABLE IF NOT EXISTS news_item_sev_backup_20261105 AS
SELECT id, title, severity FROM news_item;

-- 2. 标题实体清洗（常见命名实体 + 高频数字实体）
UPDATE news_item SET title = REPLACE(title, '&amp;', '&')   WHERE title LIKE '%&amp;%';
UPDATE news_item SET title = REPLACE(title, '&quot;', '"')  WHERE title LIKE '%&quot;%';
UPDATE news_item SET title = REPLACE(title, '&apos;', '''') WHERE title LIKE '%&apos;%';
UPDATE news_item SET title = REPLACE(title, '&#39;', '''')  WHERE title LIKE '%&#39;%';
UPDATE news_item SET title = REPLACE(title, '&#x27;', '''') WHERE title LIKE '%&#x27;%';
UPDATE news_item SET title = REPLACE(title, '&lt;', '<')    WHERE title LIKE '%&lt;%';
UPDATE news_item SET title = REPLACE(title, '&gt;', '>')    WHERE title LIKE '%&gt;%';
UPDATE news_item SET title = REPLACE(title, '&nbsp;', ' ')  WHERE title LIKE '%&nbsp;%';
UPDATE news_item SET title = REPLACE(title, '&ldquo;', '“') WHERE title LIKE '%&ldquo;%';
UPDATE news_item SET title = REPLACE(title, '&rdquo;', '”') WHERE title LIKE '%&rdquo;%';
UPDATE news_item SET title = REPLACE(title, '&lsquo;', '‘') WHERE title LIKE '%&lsquo;%';
UPDATE news_item SET title = REPLACE(title, '&rsquo;', '’') WHERE title LIKE '%&rsquo;%';
UPDATE news_item SET title = REPLACE(title, '&mdash;', '—') WHERE title LIKE '%&mdash;%';
UPDATE news_item SET title = REPLACE(title, '&ndash;', '–') WHERE title LIKE '%&ndash;%';
UPDATE news_item SET title = REPLACE(title, '&hellip;', '…') WHERE title LIKE '%&hellip;%';

-- 3. 全量重算严重度（与 detectSeverity 的词边界正则保持一致）
-- 3.1 先归零
UPDATE news_item SET severity = 'STBL' WHERE is_active = 1;

-- 3.2 危急
UPDATE news_item SET severity = 'CRIT'
WHERE is_active = 1 AND (
    title REGEXP '\\b(wars?|attacks?|attacked|crises|crisis|emergencies|emergency|invasions?|explosions?|strikes?|terror(ism|ists?|s)?|killed|kills|kill|deaths?|death|nuclear)\\b'
    OR title REGEXP '战争|袭击|恐怖|爆炸|导弹'
);

-- 3.3 警告（未被危急命中的）
UPDATE news_item SET severity = 'WARN'
WHERE is_active = 1 AND severity = 'STBL' AND (
    title REGEXP '\\b(warnings?|warned|warns|tensions?|sanctioned?|sanctions?|disputes?|conflicts?|threats?|threatened|threatens?|protests?|protesters|riots?|fraud)\\b'
    OR title REGEXP '紧张|制裁|冲突|抗议|威胁'
);

-- 4. 执行后核对（手动执行或查看输出）
-- SELECT severity, COUNT(*) FROM news_item WHERE is_active = 1 GROUP BY severity;
-- 清除今日简报快照，让下一次访问用新严重度重建：
DELETE FROM daily_briefing WHERE brief_date = CURDATE();
