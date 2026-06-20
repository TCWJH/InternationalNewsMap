-- ==============================================
-- 种子数据：大洲配置
-- ==============================================
INSERT INTO continent (code, name_cn, name_en, center_lng, center_lat, zoom_level, sort_order, created_at, updated_at) VALUES
('asia',         '亚洲',   'Asia',          100,  30, 2.5, 1, NOW(), NOW()),
('europe',       '欧洲',   'Europe',         15,  50, 3.5, 2, NOW(), NOW()),
('africa',       '非洲',   'Africa',         20,  10, 2.2, 3, NOW(), NOW()),
('northamerica', '北美洲', 'North America', -100,  40, 2.0, 4, NOW(), NOW()),
('southamerica', '南美洲', 'South America',  -60, -15, 2.2, 5, NOW(), NOW()),
('oceania',      '大洋洲', 'Oceania',        135, -25, 2.5, 6, NOW(), NOW()),
('antarctica',   '南极洲', 'Antarctica',       0, -70, 2.0, 7, NOW(), NOW())
ON DUPLICATE KEY UPDATE name_cn=VALUES(name_cn), name_en=VALUES(name_en), updated_at=NOW();

-- ==============================================
-- 种子数据：国家（20 个）
-- ==============================================
INSERT INTO country (code, name_cn, name_en, continent_id, sort_order, capital_city, population, gdp_billions, flag_emoji, risk_score, created_at, updated_at) VALUES
-- 亚洲
('CHINA',      '中国',       'China',          (SELECT id FROM continent WHERE code='asia'),         0, '北京',          1412000000, 17963.0, '🇨🇳', 25, NOW(), NOW()),
('JAPAN',      '日本',       'Japan',          (SELECT id FROM continent WHERE code='asia'),         0, '东京',          125700000,  4231.0, '🇯🇵', 15, NOW(), NOW()),
('INDIA',      '印度',       'India',          (SELECT id FROM continent WHERE code='asia'),         0, '新德里',        1408000000, 3385.0, '🇮🇳', 30, NOW(), NOW()),
('SOUTHKOREA', '韩国',       'South Korea',    (SELECT id FROM continent WHERE code='asia'),         0, '首尔',          51700000,   1665.0, '🇰🇷', 20, NOW(), NOW()),
('INDONESIA',  '印度尼西亚', 'Indonesia',      (SELECT id FROM continent WHERE code='asia'),         0, '雅加达',        275500000,  1319.0, '🇮🇩', 25, NOW(), NOW()),
('SAUDI',      '沙特阿拉伯', 'Saudi Arabia',   (SELECT id FROM continent WHERE code='asia'),         0, '利雅得',        36400000,   1108.0, '🇸🇦', 30, NOW(), NOW()),
-- 欧洲
('RUSSIA',     '俄罗斯',     'Russia',         (SELECT id FROM continent WHERE code='europe'),       0, '莫斯科',        144100000,  2240.0, '🇷🇺', 40, NOW(), NOW()),
('GERMANY',    '德国',       'Germany',        (SELECT id FROM continent WHERE code='europe'),       0, '柏林',          83800000,   4072.0, '🇩🇪', 10, NOW(), NOW()),
('FRANCE',     '法国',       'France',         (SELECT id FROM continent WHERE code='europe'),       0, '巴黎',          67800000,   2778.0, '🇫🇷', 15, NOW(), NOW()),
('UK',         '英国',       'United Kingdom', (SELECT id FROM continent WHERE code='europe'),       0, '伦敦',          67300000,   3070.0, '🇬🇧', 15, NOW(), NOW()),
('ITALY',      '意大利',     'Italy',          (SELECT id FROM continent WHERE code='europe'),       0, '罗马',          59100000,   2010.0, '🇮🇹', 15, NOW(), NOW()),
('SPAIN',      '西班牙',     'Spain',          (SELECT id FROM continent WHERE code='europe'),       0, '马德里',        47400000,   1398.0, '🇪🇸', 15, NOW(), NOW()),
('TURKEY',     '土耳其',     'Turkey',         (SELECT id FROM continent WHERE code='europe'),       0, '安卡拉',        85300000,   906.0,  '🇹🇷', 35, NOW(), NOW()),
-- 北美洲
('USA',        '美国',       'United States',  (SELECT id FROM continent WHERE code='northamerica'), 0, '华盛顿',        331900000,  25460.0,'🇺🇸', 20, NOW(), NOW()),
('CANADA',     '加拿大',     'Canada',         (SELECT id FROM continent WHERE code='northamerica'), 0, '渥太华',        38200000,   2140.0, '🇨🇦', 10, NOW(), NOW()),
('MEXICO',     '墨西哥',     'Mexico',         (SELECT id FROM continent WHERE code='northamerica'), 0, '墨西哥城',      129000000,  1322.0, '🇲🇽', 30, NOW(), NOW()),
-- 南美洲
('BRAZIL',     '巴西',       'Brazil',         (SELECT id FROM continent WHERE code='southamerica'), 0, '巴西利亚',      214000000,  1920.0, '🇧🇷', 25, NOW(), NOW()),
('ARGENTINA',  '阿根廷',     'Argentina',      (SELECT id FROM continent WHERE code='southamerica'), 0, '布宜诺斯艾利斯',45800000,  632.0,  '🇦🇷', 30, NOW(), NOW()),
-- 非洲
('EGYPT',      '埃及',       'Egypt',          (SELECT id FROM continent WHERE code='africa'),       0, '开罗',          104000000,  404.0,  '🇪🇬', 35, NOW(), NOW()),
('SOUTHAFRICA','南非',       'South Africa',   (SELECT id FROM continent WHERE code='africa'),       0, '比勒陀利亚',    60000000,   405.0,  '🇿🇦', 30, NOW(), NOW()),
-- 大洋洲
('AUSTRALIA',  '澳大利亚',   'Australia',      (SELECT id FROM continent WHERE code='oceania'),      0, '堪培拉',        26000000,   1675.0, '🇦🇺', 10, NOW(), NOW())
ON DUPLICATE KEY UPDATE name_cn=VALUES(name_cn), name_en=VALUES(name_en), updated_at=NOW();

-- ==============================================
-- 种子数据：国家别名
-- ==============================================
INSERT INTO country_alias (alias_name, country_id, created_at) VALUES
-- USA
('UNITED STATES',              (SELECT id FROM country WHERE code='USA'),         NOW()),
('UNITED STATES OF AMERICA',   (SELECT id FROM country WHERE code='USA'),         NOW()),
-- CHINA
('PEOPLE''S REPUBLIC OF CHINA',(SELECT id FROM country WHERE code='CHINA'),       NOW()),
-- UK
('UNITED KINGDOM',             (SELECT id FROM country WHERE code='UK'),          NOW()),
('GREAT BRITAIN',              (SELECT id FROM country WHERE code='UK'),          NOW()),
-- SOUTHKOREA
('REPUBLIC OF KOREA',          (SELECT id FROM country WHERE code='SOUTHKOREA'),  NOW()),
('SOUTH KOREA',                (SELECT id FROM country WHERE code='SOUTHKOREA'),  NOW()),
('KOREA',                      (SELECT id FROM country WHERE code='SOUTHKOREA'),  NOW()),
-- RUSSIA
('RUSSIAN FEDERATION',         (SELECT id FROM country WHERE code='RUSSIA'),      NOW()),
-- GERMANY
('FEDERAL REPUBLIC OF GERMANY',(SELECT id FROM country WHERE code='GERMANY'),     NOW()),
-- FRANCE
('FRENCH REPUBLIC',            (SELECT id FROM country WHERE code='FRANCE'),      NOW()),
-- ITALY
('ITALIAN REPUBLIC',           (SELECT id FROM country WHERE code='ITALY'),       NOW()),
-- SPAIN
('KINGDOM OF SPAIN',           (SELECT id FROM country WHERE code='SPAIN'),       NOW()),
-- SAUDI
('KINGDOM OF SAUDI ARABIA',    (SELECT id FROM country WHERE code='SAUDI'),       NOW()),
('SAUDI ARABIA',               (SELECT id FROM country WHERE code='SAUDI'),       NOW()),
-- INDONESIA
('REPUBLIC OF INDONESIA',      (SELECT id FROM country WHERE code='INDONESIA'),   NOW()),
-- TURKEY
('REPUBLIC OF TURKEY',         (SELECT id FROM country WHERE code='TURKEY'),      NOW()),
('TÜRKIYE',                    (SELECT id FROM country WHERE code='TURKEY'),      NOW()),
-- INDIA
('REPUBLIC OF INDIA',          (SELECT id FROM country WHERE code='INDIA'),       NOW()),
-- EGYPT
('ARAB REPUBLIC OF EGYPT',     (SELECT id FROM country WHERE code='EGYPT'),       NOW()),
-- SOUTHAFRICA
('REPUBLIC OF SOUTH AFRICA',   (SELECT id FROM country WHERE code='SOUTHAFRICA'), NOW()),
-- ARGENTINA
('ARGENTINE REPUBLIC',         (SELECT id FROM country WHERE code='ARGENTINA'),   NOW()),
-- MEXICO
('UNITED MEXICAN STATES',      (SELECT id FROM country WHERE code='MEXICO'),      NOW()),
-- BRAZIL
('FEDERATIVE REPUBLIC OF BRAZIL',(SELECT id FROM country WHERE code='BRAZIL'),    NOW()),
-- CANADA
('CANADA',                     (SELECT id FROM country WHERE code='CANADA'),       NOW())
ON DUPLICATE KEY UPDATE country_id=VALUES(country_id);

-- ==============================================
-- 种子数据：新闻条目（每个国家 1-2 条，确保首次启动地图有数据）
-- ==============================================
INSERT INTO news_item (country_id, title, time_desc, tag, severity, published_at, created_at, updated_at) VALUES
-- CHINA
((SELECT id FROM country WHERE code='CHINA'), '前沿技术产业带全线升级，数智化转型取得突破性进展', '10分钟前', 'ECONOMY', 'WARN', NOW(), NOW(), NOW()),
((SELECT id FROM country WHERE code='CHINA'), '国际科技创新博览会在京隆重开幕，全球巨头联合参展', '1小时前', 'TECH', 'STBL', DATE_SUB(NOW(), INTERVAL 1 HOUR), NOW(), NOW()),
-- RUSSIA
((SELECT id FROM country WHERE code='RUSSIA'), '跨境极地物流大通道货运量创历史新高，北极航道全面提速', '25分钟前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 25 MINUTE), NOW(), NOW()),
((SELECT id FROM country WHERE code='RUSSIA'), '远东跨国经济合作区正式挂牌，多国联合投资全面落地', '2小时前', 'ECONOMY', 'WARN', DATE_SUB(NOW(), INTERVAL 2 HOUR), NOW(), NOW()),
-- USA
((SELECT id FROM country WHERE code='USA'), '会议纪要流出，市场对下季度核心流动性预期持平', '5分钟前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 5 MINUTE), NOW(), NOW()),
((SELECT id FROM country WHERE code='USA'), '东海岸核心枢纽遭遇强对流气候，部分跨国航班与供应链调配受阻', '45分钟前', 'ENERGY', 'WARN', DATE_SUB(NOW(), INTERVAL 45 MINUTE), NOW(), NOW()),
-- JAPAN
((SELECT id FROM country WHERE code='JAPAN'), 'Japan unveils next-gen semiconductor research hub to boost chip self-sufficiency', '30分钟前', 'TECH', 'STBL', DATE_SUB(NOW(), INTERVAL 30 MINUTE), NOW(), NOW()),
-- INDIA
((SELECT id FROM country WHERE code='INDIA'), 'India records record-high renewable energy installations in Q1 fiscal year', '1小时前', 'ENERGY', 'STBL', DATE_SUB(NOW(), INTERVAL 1 HOUR), NOW(), NOW()),
-- SOUTHKOREA
((SELECT id FROM country WHERE code='SOUTHKOREA'), 'South Korea announces major investment in AI infrastructure and digital transformation', '20分钟前', 'TECH', 'STBL', DATE_SUB(NOW(), INTERVAL 20 MINUTE), NOW(), NOW()),
-- GERMANY
((SELECT id FROM country WHERE code='GERMANY'), 'German industrial output rises as manufacturing sector shows signs of recovery', '2小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 2 HOUR), NOW(), NOW()),
-- FRANCE
((SELECT id FROM country WHERE code='FRANCE'), 'France launches new nuclear energy roadmap to strengthen energy independence', '3小时前', 'ENERGY', 'STBL', DATE_SUB(NOW(), INTERVAL 3 HOUR), NOW(), NOW()),
-- UK
((SELECT id FROM country WHERE code='UK'), 'UK trade delegation secures landmark deals with Indo-Pacific partners', '1小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 1 HOUR), NOW(), NOW()),
-- ITALY
((SELECT id FROM country WHERE code='ITALY'), 'Italy ramps up investment in Mediterranean energy corridor project', '4小时前', 'ENERGY', 'STBL', DATE_SUB(NOW(), INTERVAL 4 HOUR), NOW(), NOW()),
-- SPAIN
((SELECT id FROM country WHERE code='SPAIN'), 'Spain leads EU renewable energy push with record solar capacity additions', '2小时前', 'ENERGY', 'STBL', DATE_SUB(NOW(), INTERVAL 2 HOUR), NOW(), NOW()),
-- BRAZIL
((SELECT id FROM country WHERE code='BRAZIL'), 'Brazil trade surplus widens as agricultural exports reach new highs', '3小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 3 HOUR), NOW(), NOW()),
-- CANADA
((SELECT id FROM country WHERE code='CANADA'), 'Canada unveils critical minerals strategy to strengthen supply chain resilience', '1小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 1 HOUR), NOW(), NOW()),
-- MEXICO
((SELECT id FROM country WHERE code='MEXICO'), 'Mexico nearshoring boom drives record foreign direct investment inflows', '5小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 5 HOUR), NOW(), NOW()),
-- AUSTRALIA
((SELECT id FROM country WHERE code='AUSTRALIA'), 'Australia secures major critical minerals supply agreements with global partners', '2小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 2 HOUR), NOW(), NOW()),
-- SAUDI
((SELECT id FROM country WHERE code='SAUDI'), 'Saudi Arabia accelerates renewable energy projects under Vision 2030 framework', '3小时前', 'ENERGY', 'STBL', DATE_SUB(NOW(), INTERVAL 3 HOUR), NOW(), NOW()),
-- TURKEY
((SELECT id FROM country WHERE code='TURKEY'), 'Turkey boosts defense industry exports with new international partnerships', '1小时前', 'TECH', 'STBL', DATE_SUB(NOW(), INTERVAL 1 HOUR), NOW(), NOW()),
-- EGYPT
((SELECT id FROM country WHERE code='EGYPT'), 'Egypt expands Suez Canal economic zone to attract global manufacturing investment', '4小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 4 HOUR), NOW(), NOW()),
-- SOUTHAFRICA
((SELECT id FROM country WHERE code='SOUTHAFRICA'), 'South Africa announces comprehensive energy reform plan to address power challenges', '2小时前', 'ENERGY', 'WARN', DATE_SUB(NOW(), INTERVAL 2 HOUR), NOW(), NOW()),
-- ARGENTINA
((SELECT id FROM country WHERE code='ARGENTINA'), 'Argentina economic reform measures show early signs of stabilizing inflation trend', '6小时前', 'ECONOMY', 'STBL', DATE_SUB(NOW(), INTERVAL 6 HOUR), NOW(), NOW()),
-- INDONESIA
((SELECT id FROM country WHERE code='INDONESIA'), 'Indonesia accelerates nickel processing capacity to dominate EV battery supply chain', '3小时前', 'TECH', 'STBL', DATE_SUB(NOW(), INTERVAL 3 HOUR), NOW(), NOW())
ON DUPLICATE KEY UPDATE title=VALUES(title);

-- ==============================================
-- 种子数据：管理员账户
-- 用户名: admin  密码: admin123
-- ==============================================
INSERT INTO admin_user (username, password, role, enabled, created_at, updated_at) VALUES
('admin', '$2a$10$ilVccDk7npAJ7qWeAe37w.U5v.dJ.FIFFlAR34ZAIcVnDmLv1VGRy', 'ADMIN', 1, NOW(), NOW())
ON DUPLICATE KEY UPDATE updated_at=NOW();
