-- ⚠️ 已废弃（DEPRECATED）：本脚本基于旧的标签体系，执行会破坏现行 11 类标签分类。仅作历史记录保留，请勿执行。

-- =============================================================
-- 一次性重分类脚本（2026-11-04）
-- 背景：标签体系从"3 类 + ECONOMY 兜底"升级为"6 类主题 + GENERAL 兜底"，
--       存量新闻是旧规则采集的，ECONOMY 占比约 90%，需用新规则重跑。
-- 依据：NewsFetchService.TAG_KEYWORDS，优先级顺序
--       TECH → DEFENSE → POLITICS → HEALTH → ENERGY → ECONOMY，未命中归 GENERAL。
-- 语义对齐：Java detectTag 对"标题 + 描述"做大写包含匹配；数据库不存储 RSS
--       描述字段，故本脚本仅按 title 匹配；' ai '/'gas '/'wind ' 等带空格
--       边界的关键词原样保留，与代码 contains 行为一致。
-- 回滚：DROP 后用 news_item_tag_backup_20261104 按 id 还原 tag 列。
-- =============================================================

-- 1. 备份受影响的 tag 列（轻量备份：id + title + tag）
CREATE TABLE IF NOT EXISTS news_item_tag_backup_20261104 AS
SELECT id, title, tag FROM news_item;

-- 2. 重分类（仅活跃新闻；软删除的 is_active=0 不动）
UPDATE news_item
SET tag = CASE
    WHEN UPPER(title) REGEXP 'TECH| AI |A\\.I\\.|CHIP|SEMICONDUCTOR|CYBER|DIGITAL|QUANTUM|ROBOT|ALGORITHM|BLOCKCHAIN|SOFTWARE|INTERNET|5G|SATELLITE|SPACECRAFT|科技|技术|人工智能|芯片|量子|卫星'
        THEN 'TECH'
    WHEN UPPER(title) REGEXP 'DEFENSE|DEFENCE|MILITARY|MISSILE|DRONE|TROOP|NAVY|WARSHIP|FIGHTER JET|NATO|WEAPON|RADAR|军事|导弹|无人机|军队|武器|国防|军演|防务'
        THEN 'DEFENSE'
    WHEN UPPER(title) REGEXP 'POLITIC|ELECTION|PRESIDENT|PARLIAMENT|DIPLOM|SUMMIT|TREATY|GOVERNMENT|MINISTER|EMBASSY|SENATE|SANCTION|政治|选举|总统|政府|外交|峰会|条约|议会|使馆|制裁'
        THEN 'POLITICS'
    WHEN UPPER(title) REGEXP 'HEALTH|DISEASE|VIRUS|VACCINE|EPIDEMIC|PANDEMIC|HOSPITAL|OUTBREAK|COVID|FLU|MEASLES|CHOLERA|WORLD HEALTH|卫生|疫情|病毒|疫苗|疾病|医院|流感|世卫'
        THEN 'HEALTH'
    WHEN UPPER(title) REGEXP 'ENERGY|CLIMATE|OIL|GAS |RENEWABLE|CARBON|NUCLEAR|SOLAR|WIND |FOSSIL|PETROL|能源|气候|石油|天然气|电力|电网'
        THEN 'ENERGY'
    WHEN UPPER(title) REGEXP 'ECONOMY|TRADE|MARKET|GDP|INFLATION|STOCK|BANK|FINANCE|CURRENCY|TARIFF|INVESTMENT|经济|贸易|市场|金融|通胀'
        THEN 'ECONOMY'
    ELSE 'GENERAL'
END
WHERE is_active = 1;

-- 3. 验证：重分类后的分布
SELECT tag, COUNT(*) AS cnt
FROM news_item
WHERE is_active = 1
GROUP BY tag
ORDER BY cnt DESC;
