
-- ==============================================
-- 种子数据：国家（21 个）
-- 说明：sql.init.mode=always 会导致本文件每次启动都执行，
--       因此所有 INSERT 必须幂等（NOT EXISTS 守卫或唯一键冲突保护）。
-- ==============================================
INSERT INTO country (code, name_cn, name_en, sort_order, capital_city, population, gdp_billions, flag_emoji, risk_score, created_at, updated_at) VALUES
-- 亚洲
('CHINA',      '中国',       'China', 0, '北京',          1412000000, 17963.0, '🇨🇳', 25, NOW(), NOW()),
('JAPAN',      '日本',       'Japan', 0, '东京',          125700000,  4231.0, '🇯🇵', 15, NOW(), NOW()),
('INDIA',      '印度',       'India', 0, '新德里',        1408000000, 3385.0, '🇮🇳', 30, NOW(), NOW()),
('SOUTHKOREA', '韩国',       'South Korea', 0, '首尔',          51700000,   1665.0, '🇰🇷', 20, NOW(), NOW()),
('INDONESIA',  '印度尼西亚', 'Indonesia', 0, '雅加达',        275500000,  1319.0, '🇮🇩', 25, NOW(), NOW()),
('SAUDI',      '沙特阿拉伯', 'Saudi Arabia', 0, '利雅得',        36400000,   1108.0, '🇸🇦', 30, NOW(), NOW()),
-- 欧洲
('RUSSIA',     '俄罗斯',     'Russia', 0, '莫斯科',        144100000,  2240.0, '🇷🇺', 40, NOW(), NOW()),
('GERMANY',    '德国',       'Germany', 0, '柏林',          83800000,   4072.0, '🇩🇪', 10, NOW(), NOW()),
('FRANCE',     '法国',       'France', 0, '巴黎',          67800000,   2778.0, '🇫🇷', 15, NOW(), NOW()),
('UK',         '英国',       'United Kingdom', 0, '伦敦',          67300000,   3070.0, '🇬🇧', 15, NOW(), NOW()),
('ITALY',      '意大利',     'Italy', 0, '罗马',          59100000,   2010.0, '🇮🇹', 15, NOW(), NOW()),
('SPAIN',      '西班牙',     'Spain', 0, '马德里',        47400000,   1398.0, '🇪🇸', 15, NOW(), NOW()),
('TURKEY',     '土耳其',     'Turkey', 0, '安卡拉',        85300000,   906.0,  '🇹🇷', 35, NOW(), NOW()),
-- 北美洲
('USA',        '美国',       'United States', 0, '华盛顿',        331900000,  25460.0,'🇺🇸', 20, NOW(), NOW()),
('CANADA',     '加拿大',     'Canada', 0, '渥太华',        38200000,   2140.0, '🇨🇦', 10, NOW(), NOW()),
('MEXICO',     '墨西哥',     'Mexico', 0, '墨西哥城',      129000000,  1322.0, '🇲🇽', 30, NOW(), NOW()),
-- 南美洲
('BRAZIL',     '巴西',       'Brazil', 0, '巴西利亚',      214000000,  1920.0, '🇧🇷', 25, NOW(), NOW()),
('ARGENTINA',  '阿根廷',     'Argentina', 0, '布宜诺斯艾利斯',45800000,  632.0,  '🇦🇷', 30, NOW(), NOW()),
-- 非洲
('EGYPT',      '埃及',       'Egypt', 0, '开罗',          104000000,  404.0,  '🇪🇬', 35, NOW(), NOW()),
('SOUTHAFRICA','南非',       'South Africa', 0, '比勒陀利亚',    60000000,   405.0,  '🇿🇦', 30, NOW(), NOW()),
-- 大洋洲
('AUSTRALIA',  '澳大利亚',   'Australia', 0, '堪培拉',        26000000,   1675.0, '🇦🇺', 10, NOW(), NOW())
ON DUPLICATE KEY UPDATE name_cn=VALUES(name_cn), name_en=VALUES(name_en), updated_at=NOW();

-- ==============================================
-- 全球聚合流（虚拟归属，不是国家）
-- 无经纬度、sort_order=9999 排在真实国家之后：不进国家列表/地图/图层/国家分布统计，
-- 只用来承载「推断不出主体国」的新闻（美联储降息、OpenAI 发模型、国际油价等）。
-- 不新增列——用 code 判定即可，避免 data.sql 早于 Hibernate 建表执行时的列不存在问题。
-- ==============================================
INSERT INTO country (code, name_cn, name_en, sort_order, risk_score, created_at, updated_at)
SELECT 'GLOBAL', '全球', 'Global', 9999, 0, NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM country WHERE code = 'GLOBAL');


-- ==============================================
-- 种子数据：新闻条目（每个国家 1-2 条，确保首次启动地图有数据）
-- 幂等保护：title 无唯一索引，改用 NOT EXISTS 守卫防止每次启动重复插入
-- ==============================================
INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='CHINA'), '前沿技术产业带全线升级，数智化转型取得突破性进展', '10分钟前', 'ECONOMY', 'WARN', DATE_SUB(NOW(), INTERVAL 10 MINUTE), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = '前沿技术产业带全线升级，数智化转型取得突破性进展');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='CHINA'), '国际科技创新博览会在京隆重开幕，全球巨头联合参展', '1小时前', 'TECH', 'STBL', DATE_SUB(NOW(), INTERVAL 1 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = '国际科技创新博览会在京隆重开幕，全球巨头联合参展');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='RUSSIA'), '跨境极地物流大通道货运量创历史新高，北极航道全面提速', '25分钟前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 25 MINUTE), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = '跨境极地物流大通道货运量创历史新高，北极航道全面提速');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='RUSSIA'), '远东跨国经济合作区正式挂牌，多国联合投资全面落地', '2小时前', 'ECONOMY', 'WARN', DATE_SUB(NOW(), INTERVAL 2 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = '远东跨国经济合作区正式挂牌，多国联合投资全面落地');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='USA'), '会议纪要流出，市场对下季度核心流动性预期持平', '5分钟前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 5 MINUTE), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = '会议纪要流出，市场对下季度核心流动性预期持平');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='USA'), '东海岸核心枢纽遭遇强对流气候，部分跨国航班与供应链调配受阻', '45分钟前', 'ENERGY', 'WARN', DATE_SUB(NOW(), INTERVAL 45 MINUTE), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = '东海岸核心枢纽遭遇强对流气候，部分跨国航班与供应链调配受阻');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='JAPAN'), 'Japan unveils next-gen semiconductor research hub to boost chip self-sufficiency', '30分钟前', 'TECH', 'STBL', DATE_SUB(NOW(), INTERVAL 30 MINUTE), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'Japan unveils next-gen semiconductor research hub to boost chip self-sufficiency');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='INDIA'), 'India records record-high renewable energy installations in Q1 fiscal year', '1小时前', 'ENERGY', 'STBL', DATE_SUB(NOW(), INTERVAL 1 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'India records record-high renewable energy installations in Q1 fiscal year');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='SOUTHKOREA'), 'South Korea announces major investment in AI infrastructure and digital transformation', '20分钟前', 'TECH', 'STBL', DATE_SUB(NOW(), INTERVAL 20 MINUTE), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'South Korea announces major investment in AI infrastructure and digital transformation');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='GERMANY'), 'German industrial output rises as manufacturing sector shows signs of recovery', '2小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 2 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'German industrial output rises as manufacturing sector shows signs of recovery');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='FRANCE'), 'France launches new nuclear energy roadmap to strengthen energy independence', '3小时前', 'ENERGY', 'STBL', DATE_SUB(NOW(), INTERVAL 3 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'France launches new nuclear energy roadmap to strengthen energy independence');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='UK'), 'UK trade delegation secures landmark deals with Indo-Pacific partners', '1小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 1 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'UK trade delegation secures landmark deals with Indo-Pacific partners');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='ITALY'), 'Italy ramps up investment in Mediterranean energy corridor project', '4小时前', 'ENERGY', 'STBL', DATE_SUB(NOW(), INTERVAL 4 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'Italy ramps up investment in Mediterranean energy corridor project');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='SPAIN'), 'Spain leads EU renewable energy push with record solar capacity additions', '2小时前', 'ENERGY', 'STBL', DATE_SUB(NOW(), INTERVAL 2 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'Spain leads EU renewable energy push with record solar capacity additions');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='BRAZIL'), 'Brazil trade surplus widens as agricultural exports reach new highs', '3小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 3 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'Brazil trade surplus widens as agricultural exports reach new highs');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='CANADA'), 'Canada unveils critical minerals strategy to strengthen supply chain resilience', '1小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 1 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'Canada unveils critical minerals strategy to strengthen supply chain resilience');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='MEXICO'), 'Mexico nearshoring boom drives record foreign direct investment inflows', '5小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 5 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'Mexico nearshoring boom drives record foreign direct investment inflows');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='AUSTRALIA'), 'Australia secures major critical minerals supply agreements with global partners', '2小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 2 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'Australia secures major critical minerals supply agreements with global partners');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='SAUDI'), 'Saudi Arabia accelerates renewable energy projects under Vision 2030 framework', '3小时前', 'ENERGY', 'STBL', DATE_SUB(NOW(), INTERVAL 3 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'Saudi Arabia accelerates renewable energy projects under Vision 2030 framework');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='TURKEY'), 'Turkey boosts defense industry exports with new international partnerships', '1小时前', 'TECH', 'STBL', DATE_SUB(NOW(), INTERVAL 1 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'Turkey boosts defense industry exports with new international partnerships');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='EGYPT'), 'Egypt expands Suez Canal economic zone to attract global manufacturing investment', '4小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 4 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'Egypt expands Suez Canal economic zone to attract global manufacturing investment');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='SOUTHAFRICA'), 'South Africa announces comprehensive energy reform plan to address power challenges', '2小时前', 'ENERGY', 'WARN', DATE_SUB(NOW(), INTERVAL 2 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'South Africa announces comprehensive energy reform plan to address power challenges');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='ARGENTINA'), 'Argentina economic reform measures show early signs of stabilizing inflation trend', '6小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 6 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'Argentina economic reform measures show early signs of stabilizing inflation trend');

INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at)
SELECT (SELECT id FROM country WHERE code='INDONESIA'), 'Indonesia accelerates nickel processing capacity to dominate EV battery supply chain', '3小时前', 'TECH', 'STBL', DATE_SUB(NOW(), INTERVAL 3 HOUR), NOW(), NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM news_item WHERE title = 'Indonesia accelerates nickel processing capacity to dominate EV battery supply chain');

-- ==============================================
-- 种子数据：管理员账户
-- 用户名: admin  密码: admin123
-- ==============================================
INSERT INTO admin_user (username, password, role, enabled, created_at, updated_at) VALUES
('admin', '$2a$10$ilVccDk7npAJ7qWeAe37w.U5v.dJ.FIFFlAR34ZAIcVnDmLv1VGRy', 'ADMIN', 1, NOW(), NOW())
ON DUPLICATE KEY UPDATE updated_at=NOW();
