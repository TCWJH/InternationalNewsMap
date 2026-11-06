-- ⚠️ 已废弃（DEPRECATED）：本脚本基于旧的标签体系，执行会破坏现行 11 类标签分类。仅作历史记录保留，请勿执行。

-- ============================================================
-- 2026-11-05 标签体系扩展第二批：8+1 → 10+1（新增 DISASTER / JUSTICE）
-- 同时：TECH 补 "space"（救回 space probe）、HEALTH 补 clinical/cancer
--
-- 执行前自动建备份表 news_item_tag3_backup_20261105（id, tag）
-- 回滚：UPDATE news_item n JOIN news_item_tag3_backup_20261105 b ON n.id=b.id SET n.tag=b.tag;
-- 注意：需 --default-character-set=utf8mb4 执行（含中文关键词）
-- ============================================================

-- 1) 备份当前标签
DROP TABLE IF EXISTS news_item_tag3_backup_20261105;
CREATE TABLE news_item_tag3_backup_20261105 AS
SELECT id, tag FROM news_item;

-- 2) 全量重分类（CASE 顺序 = NewsFetchService.TAG_KEYWORDS 数组顺序，先命中先得）
--    MySQL REGEXP 默认不区分大小写（ci 排序规则），与 Java toUpperCase+contains 等价
UPDATE news_item
SET tag = CASE
    WHEN title REGEXP 'tech| ai |a\\.i\\.|chip|semiconductor|cyber|digital|quantum|robot|algorithm|blockchain|software|internet|5g|satellite|space|spacecraft|rocket|nasa|spacex|lunar|asteroid|space station|科技|技术|人工智能|芯片|量子|卫星|火箭|航天' THEN 'TECH'
    WHEN title REGEXP 'defense|defence|military|missile|drone|troop|navy|warship|fighter jet|nato|weapon|radar|军事|导弹|无人机|军队|武器|国防|军演|防务' THEN 'DEFENSE'
    WHEN title REGEXP 'earthquake|typhoon|hurricane|flood|wildfire|storm|tsunami|volcan|landslide|drought|blizzard|tornado|cyclone|magnitude|tremor|evacuat|heat wave|heatwave|地震|台风|洪水|洪灾|山火|野火|飓风|海啸|火山|泥石流|干旱|龙卷风|风暴|撤离|热浪' THEN 'DISASTER'
    WHEN title REGEXP 'politic|election|president|parliament|diplom|summit|treaty|government|minister|embassy|senate|sanction|g7|g20|white house|kremlin|ceasefire|coup|midterm|referendum|trilateral|政治|选举|总统|政府|外交|峰会|条约|议会|使馆|制裁|停火' THEN 'POLITICS'
    WHEN title REGEXP 'health|disease|virus|vaccine|epidemic|pandemic|hospital|outbreak|covid|flu|measles|cholera|world health|clinical|cancer|卫生|疫情|病毒|疫苗|疾病|医院|流感|世卫|临床|癌症' THEN 'HEALTH'
    WHEN title REGEXP 'court|indict|verdict|trial|lawsuit|sues|sued|suing|prosecutor|sentenc|prison|jail|appeal|tribunal|probe|investigat|arrest|charges|charged|bail|法院|法庭|起诉|判决|审判|诉讼|检察官|逮捕|入狱|上诉|调查|审讯' THEN 'JUSTICE'
    WHEN title REGEXP 'energy|climate|oil|gas |renewable|carbon|nuclear|solar|wind |fossil|petrol|能源|气候|石油|天然气|电力|电网' THEN 'ENERGY'
    WHEN title REGEXP 'economy|trade|market|gdp|inflation|stock|bank|finance|currency|tariff|investment| ipo |central bank|interest rate|recession|fiscal|budget|merger|acquisition|export|import|经济|贸易|市场|金融|通胀|央行|利率|衰退|财政|预算|收购' THEN 'ECONOMY'
    WHEN title REGEXP 'soccer|football|basketball|tennis|cricket|olympic|fifa|uefa| nba | nfl | nhl |formula 1| f1 |grand prix|premier league|la liga|serie a|bundesliga|champions league|world cup|super bowl|wimbledon|tour de france| match |league| cup |tournament|championship|coach|striker|goalkeeper|playoff|medal|体育|足球|篮球|网球|奥运|联赛|锦标赛|冠军|教练' THEN 'SPORTS'
    WHEN title REGEXP 'film|movie|cinema|album| music |singer|actor|actress|hollywood|bollywood|netflix|spotify|grammy|oscar|box office|celebrity|concert|drama| k-pop |rapper|entertain|影视|电影|音乐|专辑|歌手|演员|明星|综艺|演出' THEN 'ENTERTAINMENT'
    ELSE 'GENERAL'
END
WHERE is_active = 1;

-- 3) 事件标签跟随：事件 tag 更新为其活跃报道中的多数标签
UPDATE news_event e
JOIN (
    SELECT event_id, SUBSTRING_INDEX(GROUP_CONCAT(tag ORDER BY c DESC SEPARATOR '|'), '|', 1) AS mt
    FROM (
        SELECT event_id, tag, COUNT(*) AS c
        FROM news_item
        WHERE is_active = 1 AND event_id IS NOT NULL
        GROUP BY event_id, tag
    ) x
    GROUP BY event_id
) m ON e.id = m.event_id
SET e.tag = m.mt;

-- 4) 结果核对（执行后人工查看）
SELECT tag, COUNT(*) AS c FROM news_item WHERE is_active = 1 GROUP BY tag ORDER BY c DESC;
SELECT tag, COUNT(*) AS c FROM news_event GROUP BY tag ORDER BY c DESC;
