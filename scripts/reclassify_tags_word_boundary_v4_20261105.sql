-- ============================================================
-- 2026-11-05 标签逻辑 v4：detectTag 重写为词边界正则后的存量重分类
--   ① 修复旧 ' kw ' 带空格写法在标题开头/句尾标点的漏匹配
--   ② 修复 import/market/court 等子串误伤（important/marketing/coupon）
--   ③ SPORTS/ENTERTAINMENT 提到 JUSTICE 前（'on court during match' 归体育）
-- 匹配文本 = title（news_item 表无 description 列，RSS 摘要不入库；与 v3 口径一致）
-- 执行前自动建备份表 news_item_tag4_backup_20261105（id, tag）
-- 回滚：UPDATE news_item n JOIN news_item_tag4_backup_20261105 b ON n.id=b.id SET n.tag=b.tag;
-- 注意：需 --default-character-set=utf8mb4 执行（含中文关键词）
-- ============================================================

-- 1) 备份当前标签
DROP TABLE IF EXISTS news_item_tag4_backup_20261105;
CREATE TABLE news_item_tag4_backup_20261105 AS
SELECT id, tag FROM news_item;

-- 2) 全量重分类（CASE 顺序 = NewsFetchService.TAG_KEYWORDS 数组顺序，先命中先得）
UPDATE news_item
SET tag = CASE
    WHEN REGEXP_LIKE(title, '\\btech\\w*|\\bai(?:s|es)?\\b|a\\.i\\.|\\bchip\\w*|\\bsemiconductor(?:s|es)?\\b|\\bcyber\\w*|\\bdigital(?:s|es)?\\b|\\bquantum(?:s|es)?\\b|\\brobot\\w*|\\balgorithm(?:s|es)?\\b|\\bblockchain(?:s|es)?\\b|\\bsoftware(?:s|es)?\\b|\\binternet(?:s|es)?\\b|\\b5g(?:s|es)?\\b|\\bsatellite(?:s|es)?\\b|\\bspace(?:s|es)?\\b|\\bspacecraft(?:s|es)?\\b|\\brocket(?:s|es)?\\b|\\bnasa(?:s|es)?\\b|\\bspacex(?:s|es)?\\b|\\blunar(?:s|es)?\\b|\\basteroid(?:s|es)?\\b|\\bspace\\ station(?:s|es)?\\b|科技|技术|人工智能|芯片|量子|卫星|火箭|航天', 'i') THEN 'TECH'
    WHEN REGEXP_LIKE(title, '\\bdefense(?:s|es)?\\b|\\bdefence(?:s|es)?\\b|\\bmilitary(?:s|es)?\\b|\\bmissile(?:s|es)?\\b|\\bdrone(?:s|es)?\\b|\\btroop(?:s|es)?\\b|\\bnavy(?:s|es)?\\b|\\bwarship(?:s|es)?\\b|\\bfighter\\ jet(?:s|es)?\\b|\\bnato(?:s|es)?\\b|\\bweapon(?:s|es)?\\b|\\bradar(?:s|es)?\\b|军事|导弹|无人机|军队|武器|国防|军演|防务', 'i') THEN 'DEFENSE'
    WHEN REGEXP_LIKE(title, '\\bearthquake(?:s|es)?\\b|\\btyphoon(?:s|es)?\\b|\\bhurricane(?:s|es)?\\b|\\bflood\\w*|\\bwildfire(?:s|es)?\\b|\\bstorm(?:s|es)?\\b|\\btsunami(?:s|es)?\\b|\\bvolcan\\w*|\\blandslide(?:s|es)?\\b|\\bdrought(?:s|es)?\\b|\\bblizzard(?:s|es)?\\b|\\btornado(?:s|es)?\\b|\\bcyclone(?:s|es)?\\b|\\bmagnitude(?:s|es)?\\b|\\btremor(?:s|es)?\\b|\\bevacuat\\w*|\\bheat\\ wave(?:s|es)?\\b|\\bheatwave(?:s|es)?\\b|地震|台风|洪水|洪灾|山火|野火|飓风|海啸|火山|泥石流|干旱|龙卷风|风暴|撤离|热浪', 'i') THEN 'DISASTER'
    WHEN REGEXP_LIKE(title, '\\bpolitic\\w*|\\belection(?:s|es)?\\b|\\bpresident(?:s|es)?\\b|\\bparliament(?:s|es)?\\b|\\bdiplom\\w*|\\bsummit(?:s|es)?\\b|\\btreaty(?:s|es)?\\b|\\bgovernment(?:s|es)?\\b|\\bminister(?:s|es)?\\b|\\bembass\\w*|\\bsenate(?:s|es)?\\b|\\bsanction\\w*|\\bg7(?:s|es)?\\b|\\bg20(?:s|es)?\\b|\\bwhite\\ house(?:s|es)?\\b|\\bkremlin(?:s|es)?\\b|\\bceasefire(?:s|es)?\\b|\\bcoup(?:s|es)?\\b|\\bmidterm(?:s|es)?\\b|\\breferendum(?:s|es)?\\b|\\btrilateral(?:s|es)?\\b|政治|选举|总统|政府|外交|峰会|条约|议会|使馆|制裁|停火', 'i') THEN 'POLITICS'
    WHEN REGEXP_LIKE(title, '\\bhealth\\w*|\\bdisease(?:s|es)?\\b|\\bvirus(?:s|es)?\\b|\\bvaccine(?:s|es)?\\b|\\bepidemic(?:s|es)?\\b|\\bpandemic(?:s|es)?\\b|\\bhospital(?:s|es)?\\b|\\boutbreak(?:s|es)?\\b|\\bcovid(?:s|es)?\\b|\\bflu(?:s|es)?\\b|\\bmeasles(?:s|es)?\\b|\\bcholera(?:s|es)?\\b|\\bworld\\ health(?:s|es)?\\b|\\bclinical(?:s|es)?\\b|\\bcancer(?:s|es)?\\b|卫生|疫情|病毒|疫苗|疾病|医院|流感|世卫|临床|癌症', 'i') THEN 'HEALTH'
    WHEN REGEXP_LIKE(title, '\\benergy(?:s|es)?\\b|\\bclimate(?:s|es)?\\b|\\boil(?:s|es)?\\b|\\bgas(?:s|es)?\\b|\\brenewable(?:s|es)?\\b|\\bcarbon(?:s|es)?\\b|\\bnuclear(?:s|es)?\\b|\\bsolar(?:s|es)?\\b|\\bwind(?:s|es)?\\b|\\bfossil(?:s|es)?\\b|\\bpetrol\\w*|能源|气候|石油|天然气|电力|电网', 'i') THEN 'ENERGY'
    WHEN REGEXP_LIKE(title, '\\beconom\\w*|\\btrade(?:s|es)?\\b|\\bmarket(?:s|es)?\\b|\\bgdp(?:s|es)?\\b|\\binflation(?:s|es)?\\b|\\bstock(?:s|es)?\\b|\\bbank(?:s|es)?\\b|\\bfinanc\\w*|\\bcurrenc\\w*|\\btariff(?:s|es)?\\b|\\binvestment(?:s|es)?\\b|\\bipo(?:s|es)?\\b|\\bcentral\\ bank(?:s|es)?\\b|\\binterest\\ rate(?:s|es)?\\b|\\brecession(?:s|es)?\\b|\\bfiscal(?:s|es)?\\b|\\bbudget(?:s|es)?\\b|\\bmerger(?:s|es)?\\b|\\bacquisition(?:s|es)?\\b|\\bexport(?:s|es)?\\b|\\bimport(?:s|es)?\\b|经济|贸易|市场|金融|通胀|央行|利率|衰退|财政|预算|收购', 'i') THEN 'ECONOMY'
    WHEN REGEXP_LIKE(title, '\\bsoccer(?:s|es)?\\b|\\bfootball(?:s|es)?\\b|\\bbasketball(?:s|es)?\\b|\\btennis(?:s|es)?\\b|\\bcricket(?:s|es)?\\b|\\bolympic(?:s|es)?\\b|\\bfifa(?:s|es)?\\b|\\buefa(?:s|es)?\\b|\\bnba(?:s|es)?\\b|\\bnfl(?:s|es)?\\b|\\bnhl(?:s|es)?\\b|\\bformula\\ 1(?:s|es)?\\b|\\bf1(?:s|es)?\\b|\\bgrand\\ prix(?:s|es)?\\b|\\bpremier\\ league(?:s|es)?\\b|\\bla\\ liga(?:s|es)?\\b|\\bserie\\ a(?:s|es)?\\b|\\bbundesliga(?:s|es)?\\b|\\bchampions\\ league(?:s|es)?\\b|\\bworld\\ cup(?:s|es)?\\b|\\bsuper\\ bowl(?:s|es)?\\b|\\bwimbledon(?:s|es)?\\b|\\btour\\ de\\ france(?:s|es)?\\b|\\bmatch(?:s|es)?\\b|\\bleague(?:s|es)?\\b|\\bcup(?:s|es)?\\b|\\btournament(?:s|es)?\\b|\\bchampionship(?:s|es)?\\b|\\bcoach(?:s|es)?\\b|\\bstriker(?:s|es)?\\b|\\bgoalkeeper(?:s|es)?\\b|\\bplayoff(?:s|es)?\\b|\\bmedal(?:s|es)?\\b|体育|足球|篮球|网球|奥运|联赛|锦标赛|冠军|教练', 'i') THEN 'SPORTS'
    WHEN REGEXP_LIKE(title, '\\bfilm(?:s|es)?\\b|\\bmovie(?:s|es)?\\b|\\bcinema(?:s|es)?\\b|\\balbum(?:s|es)?\\b|\\bmusic(?:s|es)?\\b|\\bsinger(?:s|es)?\\b|\\bactor(?:s|es)?\\b|\\bactress(?:s|es)?\\b|\\bhollywood(?:s|es)?\\b|\\bbollywood(?:s|es)?\\b|\\bnetflix(?:s|es)?\\b|\\bspotify(?:s|es)?\\b|\\bgrammy(?:s|es)?\\b|\\boscar(?:s|es)?\\b|\\bbox\\ office(?:s|es)?\\b|\\bcelebrit\\w*|\\bconcert(?:s|es)?\\b|\\bdrama(?:s|es)?\\b|\\bk\\-pop(?:s|es)?\\b|\\brapper(?:s|es)?\\b|\\bentertain\\w*|影视|电影|音乐|专辑|歌手|演员|明星|综艺|演出', 'i') THEN 'ENTERTAINMENT'
    WHEN REGEXP_LIKE(title, '\\bcourt(?:s|es)?\\b|\\bindict\\w*|\\bverdict(?:s|es)?\\b|\\btrial(?:s|es)?\\b|\\blawsuit(?:s|es)?\\b|\\bsues(?:s|es)?\\b|\\bsued(?:s|es)?\\b|\\bsuing(?:s|es)?\\b|\\bprosecutor(?:s|es)?\\b|\\bsentenc\\w*|\\bprison(?:s|es)?\\b|\\bjail(?:s|es)?\\b|\\bappeal(?:s|es)?\\b|\\btribunal(?:s|es)?\\b|\\bprobe(?:s|es)?\\b|\\binvestigat\\w*|\\barrest\\w*|\\bcharges(?:s|es)?\\b|\\bcharged(?:s|es)?\\b|\\bbail(?:s|es)?\\b|法院|法庭|起诉|判决|审判|诉讼|检察官|逮捕|入狱|上诉|调查|审讯', 'i') THEN 'JUSTICE'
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
