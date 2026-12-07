# 新闻系统设计文档

## 一、新闻显示逻辑

### 1.1 数据流向

```
媒体源/GDELT/Google News 三通道 → NewsFetchService(编排) → NewsItemProcessor(清洗/分类) → MySQL(news_item) → NewsService → API → 前端展示
```

### 1.2 数据获取接口

| API 接口 | 功能 | 服务方法 |
|---------|------|---------|
| `GET /api/news?days=7&perCountry=30` | 首页新闻（**时间窗下发**：最近 days 天、每国最多 perCountry 条） | `getAllNewsGroupedByCountry(days, perCountry)` |
| `GET /api/news/by-ids?ids=1,2,3` | 按 id 批量取新闻（收藏早于时间窗时回查） | `getNewsByIds()` |
| `GET /api/news/paged?page=0&size=20` | 分页新闻列表 | 分页查询 |
| `GET /api/news/{countryCode}` | 获取指定国家新闻（可带 tag/severity 参数） | `getNewsByCountry()` |
| `GET /api/news/item/{id}` | 新闻详情 | 按 id 查询 |
| `GET /api/news/search?keyword=` | 关键词搜索 | `searchNews()` |
| `GET /api/news/statistics` | 获取统计数据 | `getNewsStatistics()` |
| `GET /api/news/trends?days=7` | 获取趋势数据 | `getNewsTrends()` |
| `GET /api/news/correlations` | 国家关联力导向图数据 | `getCountryCorrelations()` |
| `GET /api/news/history?date=` | 获取历史快照 | `getNewsHistory()` |
| `GET /api/news/stream` | SSE 实时推送 | `SseBroadcaster` |

### 1.3 显示规则

**默认显示顺序**：新闻按 `published_at` 降序排列（最新优先）

**分组逻辑**：前端调用 `GET /api/news?days=7&perCountry=30` 获取按国家代码分组的新闻 Map。

旧实现返回整表（`findAllActive()`，无上限）。news 只增不减，跑一个月就是上万条，而前端 9 个组件共用
这份数据、每次推送抖动都要重传数 MB —— 因此改为时间窗 + 单国上限：

```java
// 窗口内（默认 7 天）的活跃新闻，JOIN FETCH 国家避免 N+1
Map<String, List<NewsItem>> grouped = newsItemRepository.findActiveSince(from).stream()
    .collect(Collectors.groupingBy(n -> n.getCountry().getCode(),
        LinkedHashMap::new, Collectors.toList()));

// 按国家表顺序输出；窗口内没有新闻的国家回补最近 3 条，
// 否则"最近没有报道"会变成"这个国家不存在"，用户无法区分两者
for (Country country : countryRepository.findByCodeNotOrderBySortOrderAscIdAsc(Country.GLOBAL)) {
    List<NewsItem> list = grouped.get(country.getCode());
    if (list == null) {
        list = newsItemRepository.findRecentByCountry(country.getCode(), PageRequest.of(0, 3));
    }
    if (list != null && !list.isEmpty()) {
        result.put(country.getCode(), toLimitedDTOs(list, perCountry));
    }
}
```

**窗口化的连带影响**：收藏视图不能再用首页数据兜底（收藏可能早于 7 天），超出窗口的 id 走
`GET /api/news/by-ids` 回查；SSE 也从"每条新闻各推一次"改为轮末汇总一次的 `batch:CHINA=3,USA=5`。

**过滤机制**：前端支持多种过滤条件组合：
- 按标签过滤（TECH/ECONOMY/ENERGY）
- 按严重度过滤（CRIT/WARN/STBL）
- 按国家过滤（点击地图国家）
- 按关键词搜索（命中词 mark 高亮 + 分类/国家二次过滤）
- 收藏过滤（`bookmarkedIds` 集合，登录态云端同步）

### 1.4 前端展示组件

| 组件 | 文件路径 | 功能 |
|------|---------|------|
| NewsPanel | `components/news/NewsPanel.tsx` | 新闻列表面板，按国家分组展示，支持只看未读/只看收藏 |
| NewsItemCard | `components/news/NewsItemCard.tsx` | 单条新闻卡片（分类/严重度标签，未登录点收藏引导登录） |
| CountryDetailCard | `components/news/CountryDetailCard.tsx` | 国家详情卡片 |
| NewsDetail | `components/news/NewsDetail.tsx` | 新闻详情档案卡（NEWS 编号/SUMMARY/SOURCE/READ 戳/相关新闻，←→ 队列导航） |
| OverviewPanel | `components/overview/OverviewPanel.tsx` | 分类/区域新闻总览覆盖层（已读灰显 + 「☆ 关注此类」） |
| LibraryPanel | `components/library/LibraryPanel.tsx` | 关注与收藏合并覆盖层，标签页由 `uiStore.libraryTab` 决定 |
| BookmarksView | `components/library/BookmarksView.tsx` | 收藏新闻视图（未登录门禁、分类分组、批量取消、CSV/JSON 导出、超窗 id 回查） |
| FollowsView | `components/library/FollowsView.tsx` | 关注频道视图（国家/主题/事件三类订阅、未读进展、查看动态） |

---

## 二、分类逻辑

### 2.1 标签分类（Tag）

**分类体系**（`NewsItemProcessor.TAG_PATTERNS`，词边界正则关键词表）：

| 标签 | 含义 | 示例关键词 |
|------|------|-----------|
| TECH | 科技 | `tech`, `ai`, `chip`, `semiconductor`, `quantum`, `satellite`, `spacex`, `blockchain` |
| DEFENSE | 国防/军事 | `military`, `missile`, `drone`, `navy`, `airstrike` |
| DISASTER | 灾害/气候事件 | `earthquake`, `typhoon`, `wildfire`, `tsunami`, `volcan` |
| POLITICS | 政治/外交 | `election`, `president`, `summit`, `treaty`, `sanction`, `ceasefire` |
| HEALTH | 卫生/健康 | `virus`, `vaccine`, `pandemic`, `cancer`, `clinical` |
| ENERGY | 能源/气候政策 | `energy`, `oil`, `gas`, `carbon`, `nuclear`, `opec` |
| ECONOMY | 经济 | `economy`, `trade`, `gdp`, `inflation`, `central bank`, `tariff` |
| SPORTS | 体育 | `world cup`, `olympic`, `fifa`, `nba`, `premier league` |
| ENTERTAINMENT | 文娱 | `film`, `music`, `album`, `grammy`, `box office` |
| JUSTICE | 司法/治安 | `court`, `trial`, `arrest`, `lawsuit`, `prosecutor` |
| GENERAL | 兜底 | 未命中任何关键词时使用 |

**推断逻辑**（`NewsItemProcessor.detectTag()`，词边界正则匹配）：

```java
static String detectTag(String text) {
    if (text == null || text.isEmpty()) {
        return "GENERAL";
    }
    for (Map.Entry<String, Pattern> entry : TAG_PATTERNS) {
        if (entry.getValue().matcher(text).find()) {
            return entry.getKey();
        }
    }
    return "GENERAL";
}
```

**匹配规则**：
1. 关键词按词边界编译为正则 Pattern（避免子串误命中，如 `court` 不误配 `reporter`）
2. 数组顺序即匹配优先级：题材越具体的类目越靠前（DISASTER 先于 ENERGY，SPORTS/ENTERTAINMENT 先于 JUSTICE，避免 "on court during match" 因 court 误归司法）
3. 中英文关键词各一套（如 `战争|袭击|恐怖` 与 `war|attack|terror`）
4. 未命中任何关键词时，默认归类为 GENERAL

> 更高置信场景（如 LLM 兜底分类）由采集链路按需启用；kNN 向量近邻投票分类（1800 样本）作为词面之外的补充信号，详见 README「分类逻辑」一节。

### 2.2 严重度分类（Severity）

**分类体系**：

| 严重度 | 含义 | 颜色标识 | 关键词列表 |
|--------|------|---------|-----------|
| CRIT | 严重/紧急 | 红色 | `war`, `attack`, `crisis`, `emergency`, `strike`, `invasion`, `explosion`, `terror`, `kill`, `death`, `nuclear`, `战争`, `袭击`, `恐怖`, `爆炸` |
| WARN | 警告/关注 | 橙色 | `warning`, `tension`, `sanction`, `dispute`, `conflict`, `threat`, `protest`, `riot`, `fraud`, `紧张`, `制裁`, `冲突`, `抗议` |
| STBL | 稳定/常规 | 绿色 | 默认值，无匹配关键词时使用 |

**推断逻辑**（`NewsItemProcessor.detectSeverity()`，英文词边界正则 + 中文子串匹配）：

```java
static String detectSeverity(String text) {
    if (text == null || text.isEmpty()) return "STBL";
    if (CRIT_PATTERN.matcher(text).find() || CRIT_PATTERN_CN.matcher(text).find()) return "CRIT";
    if (WARN_PATTERN.matcher(text).find() || WARN_PATTERN_CN.matcher(text).find()) return "WARN";
    return "STBL";
}
```

**匹配规则**：
1. 英文关键词编译为词边界正则（`\\b(wars?|attacks?|crisis|...)\\b`，忽略大小写），避免子串误命中
2. 中文无词边界，保持子串匹配（`战争|袭击|恐怖|爆炸|导弹`）
3. 按 CRIT → WARN 顺序依次匹配，命中任意即返回对应严重度
4. 未命中任何关键词时，默认归类为 STBL

### 2.3 国家归类

**国家配置**（`FetchFeedConfig.RSS_COUNTRY_MAP`）：

系统支持 21 个国家的新闻采集：

| 系统代码 | ISO 代码 | 搜索关键词 |
|---------|---------|-----------|
| CHINA | CN | China |
| USA | US | United States |
| RUSSIA | RU | Russia |
| JAPAN | JP | Japan |
| INDIA | IN | India |
| SOUTHKOREA | KR | South Korea |
| GERMANY | DE | Germany |
| FRANCE | FR | France |
| UK | GB | United Kingdom |
| ITALY | IT | Italy |
| SPAIN | ES | Spain |
| BRAZIL | BR | Brazil |
| CANADA | CA | Canada |
| MEXICO | MX | Mexico |
| AUSTRALIA | AU | Australia |
| SAUDI | SA | Saudi Arabia |
| TURKEY | TR | Turkey |
| EGYPT | EG | Egypt |
| SOUTHAFRICA | ZA | South Africa |
| ARGENTINA | AR | Argentina |
| INDONESIA | ID | Indonesia |

**大洲推断**（`ContinentInference.continentOf()`）：

通过国家代码推断所属大洲：

| 大洲 | 包含国家 |
|------|---------|
| 亚洲 | CHINA, JAPAN, INDIA, SOUTHKOREA, RUSSIA, SAUDI, INDONESIA, TURKEY |
| 欧洲 | GERMANY, FRANCE, UK, ITALY, SPAIN, RUSSIA |
| 北美洲 | USA, CANADA, MEXICO |
| 南美洲 | BRAZIL, ARGENTINA |
| 非洲 | EGYPT, SOUTHAFRICA |
| 大洋洲 | AUSTRALIA |

### 2.4 分类流程总结

```
新闻标题 + 描述文本
        │
        ▼
┌─────────────────────┐
│   关键词匹配引擎     │
└─────────┬───────────┘
          │
    ┌─────┴─────┐
    ▼           ▼
标签分类     严重度分类
(TECH/       (CRIT/
 ENERGY/      WARN/
 ECONOMY)     STBL)
    │           │
    └─────┬─────┘
          ▼
    新闻条目入库
```

---

## 三、推荐算法

### 3.1 当前状态

**当前系统未实现专门的推荐算法**，新闻展示遵循以下规则：

1. **时间优先**：所有新闻按发布时间降序排列
2. **国家分组**：按国家代码分组展示
3. **过滤筛选**：用户手动选择标签/严重度/国家进行过滤
4. **搜索匹配**：关键词搜索按匹配度返回结果

### 3.2 数据统计分析

虽然没有个性化推荐，但系统提供了丰富的统计分析功能：

| 分析功能 | API | 说明 |
|---------|-----|------|
| 标签分布 | `/api/news/statistics` | 各标签新闻数量占比 |
| 严重度分布 | `/api/news/statistics` | CRIT/WARN/STBL 分布 |
| 大洲分布 | `/api/news/statistics` | 各大洲新闻数量 |
| Top 国家 | `/api/news/statistics` | 新闻数量最多的国家 |
| 趋势分析 | `/api/news/trends` | 按日期+标签聚合的折线图 |
| 关联分析 | `/api/news/correlations` | 国家间新闻共现关系 |

### 3.3 潜在推荐算法方案

如果需要实现推荐功能，可以考虑以下方案：

#### 方案一：基于用户行为的协同过滤

**数据收集**：
- 用户浏览记录
- 用户点击记录
- 用户收藏记录
- 用户停留时间

**算法流程**：
```
用户浏览/点击/收藏记录
        │
        ▼
┌─────────────────────┐
│   构建用户-新闻矩阵   │
└─────────┬───────────┘
          │
          ▼
┌─────────────────────┐
│   计算用户相似度      │
│   (余弦相似度)       │
└─────────┬───────────┘
          │
          ▼
┌─────────────────────┐
│   生成推荐列表        │
└─────────────────────┘
```

#### 方案二：基于内容的推荐

**特征提取**：
- 新闻标签
- 新闻严重度
- 新闻国家
- 新闻标题关键词

**算法流程**：
```
用户历史浏览新闻
        │
        ▼
┌─────────────────────┐
│   提取内容特征向量    │
└─────────┬───────────┘
          │
          ▼
┌─────────────────────┐
│   计算新闻相似度      │
│   (基于标签/关键词)   │
└─────────┬───────────┘
          │
          ▼
┌─────────────────────┐
│   推荐相似新闻        │
└─────────────────────┘
```

#### 方案三：混合推荐策略

| 策略 | 权重 | 说明 |
|------|------|------|
| 时间衰减 | 40% | 最新新闻优先 |
| 严重度加权 | 30% | CRIT > WARN > STBL |
| 用户兴趣 | 20% | 基于历史浏览偏好 |
| 热门度 | 10% | 基于点击量/分享量 |

---

## 四、数据采集流程

### 4.1 采集通道配置

**三通道并行**（编排层 `NewsFetchService`，通道实现在 `HttpFetchChannel` / `GdeltChannel`，静态配置在 `FetchFeedConfig`）：

| 通道 | 数据源 | 说明 |
|------|--------|------|
| 媒体源直连 | 8 个国际媒体 RSS（NPR World、France24、CBS 等） | 唯一携带正文摘要的通道，国家经文本推断，失败落 GLOBAL |
| GDELT 主聚合 | GDELT 全球事件库（FIPS 10-4 国家码） | 8 秒节流，429 递增熔断（30min → 2h → 6h） |
| Google News 按国检索 | Google News RSS（经 rss2json.com 代理） | 21 国轮转，游标断点续传，rss2json 失败自动降级直连 |

**采集间隔**：每 30 分钟执行一次（可配置 `rss.fetch-interval`）

**Google News RSS 格式**：
```
https://news.google.com/rss/search?q={keyword}&hl=en&gl={ISO}&ceid={ISO}:en
```

### 4.2 采集流程

```
定时触发 (每30分钟)
        │
        ▼
┌─────────────────────┐
│ 遍历 21 个国家配置    │
└─────────┬───────────┘
          │
    ┌─────┴─────┐
    ▼           ▼
构建 RSS URL → 发送 HTTP 请求
    │
    ▼
┌─────────────────────┐
│ 解析 JSON 响应       │
│ (rss2json 返回格式)   │
└─────────┬───────────┘
          │
    ┌─────┴─────┐
    ▼           ▼
提取标题/时间 → 关键词检测
    │           │
    ▼           ▼
 去重检查    标签/严重度推断
    │
    ▼
┌─────────────────────┐
│ 保存到数据库          │
└─────────┬───────────┘
          │
          ▼
┌─────────────────────┐
│ SSE 推送通知          │
└─────────────────────┘
```

### 4.3 数据清洗

**标题规范化**（`normalizeTitle()`）：
- 去除标题末尾的来源标识（如 " - BBC News"）
- 去除前后空格
- 长度限制为 497 字符

**时间格式化**（`formatTimeDesc()`）：
- 解析 `yyyy-MM-dd HH:mm:ss` 格式
- 转换为相对时间描述："刚刚"、"5分钟前"、"2小时前"、"3天前"、"30天前+"

**去重机制**：
- 通过 `newsItemRepository.existsByTitle(title)` 检查标题是否已存在
- 已存在的新闻跳过不保存

---

## 五、数据库表结构

### 5.1 news_item 表

| 字段名 | 类型 | 说明 |
|--------|------|------|
| id | BIGINT | 主键，自增 |
| country_id | BIGINT | 关联国家表，外键（推断失败落 GLOBAL 虚拟行） |
| title | VARCHAR(500) | 新闻标题（唯一索引去重） |
| summary | TEXT | 内容摘要（TextRank 抽句生成） |
| time_desc | VARCHAR(100) | 时间描述（如"5分钟前"） |
| tag | VARCHAR(20) | 标签：10 主题类 + GENERAL 兜底 |
| severity | VARCHAR(10) | 严重度：CRIT/WARN/STBL |
| source_url | VARCHAR(1000) | 来源链接 |
| embedding | BLOB | 标题语义向量（MiniLM 384 维，事件聚类用） |
| event_id | BIGINT | 关联事件表 news_event，外键（聚类归属） |
| is_active | TINYINT(1) | 是否活跃（软删除标记） |
| published_at | DATETIME | 发布时间 |
| created_at | DATETIME(6) | 创建时间 |
| updated_at | DATETIME(6) | 更新时间 |

### 5.2 索引设计

| 索引名 | 字段 | 类型 | 用途 |
|--------|------|------|------|
| PRIMARY | id | 主键 | 主键查询 |
| idx_country | country_id | 普通索引 | 按国家查询 |
| idx_tag | tag | 普通索引 | 按标签过滤 |
| idx_severity | severity | 普通索引 | 按严重度过滤 |
| idx_is_active | is_active | 普通索引 | 活跃新闻查询 |
| idx_published_at | published_at | 普通索引 | 时间排序 |
| idx_title | title | 唯一索引 | 去重检查 |

---

## 六、前端状态管理

### 6.1 新闻相关状态（newsStore）

| 状态字段 | 类型 | 说明 |
|---------|------|------|
| tags | string[] | 当前选中的标签过滤器 |
| severities | string[] | 当前选中的严重度过滤器 |
| searchKeyword | string | 搜索关键词 |
| playbackDate | string \| null | 历史回放日期 |
| bookmarkedIds | Set\<number\> | 收藏的新闻 ID 集合（localStorage `news_bookmarks` 持久化） |

**收藏云同步**：登录态下 `toggleBookmark(id)` 经 `bookmarkApi`（`/api/bookmarks`）写云端；登录后 `syncBookmarksFromCloud()` 拉取云端收藏与本地合并；API 失败自动降级纯本地。

**收藏视图的登录门禁**：`BookmarksView` 在 `isAuthenticated === false` 时整块渲染登录引导（`bmLoginTitle` / `bmLoginDesc` / 「登录 →」），不再展示"仅本地收藏"的降级列表；本地写入只作为接口失败时的兜底，不作为未登录可用的功能。

### 6.2 地图相关状态（mapStore）

| 状态字段 | 类型 | 说明 |
|---------|------|------|
| isGlobalView | boolean | 是否全球视图 |
| currentContinent | ContinentConfig \| null | 当前聚焦大洲 |
| selectedCountry | string \| null | 选中的国家代码 |
| geoJsonData | GeoJson \| null | 世界地图 GeoJSON |
| countryCenters / countryToContinentMap | — | 国家中心点与大洲归属映射 |
| riskMapMode | RiskMapMode | 着色模式（heat/density/pop/gdp） |
| riskMapData / layerData | — | 风险地图与图层数据 |

> 地图缩放视角（zoom/center）由 WorldMap 内部 ref 维护并监听 `georoam` 事件驱动 LOD 层级，不进 zustand。

### 6.3 其他状态

| Store | 职责 |
|-------|------|
| readStore | 已读状态（localStorage 持久化、未读计数、批量标记） |
| themeStore | 暗色/亮色主题（localStorage `newsmap_theme` + `chartTheme()` 图表令牌） |
| toastStore | 全局轻提示队列 |
| uiStore | 面板开关（互斥）、`isLibraryOpen` + `libraryTab`（关注与收藏合并面板）、分析标签页、新闻导航队列（newsQueue）、Esc 分层关闭 |

### 6.3 数据获取流程

```
前端页面加载
        │
        ▼
┌─────────────────────┐
│ useNewsData Hook    │
│ (TanStack Query)    │
└─────────┬───────────┘
          │
          ▼
┌─────────────────────┐
│ 调用 API 接口        │
│ /api/news?days=7    │
│ &perCountry=30      │
└─────────┬───────────┘
          │
          ▼
┌─────────────────────┐
│ 缓存到 Query Store  │
│ (5分钟过期)          │
└─────────┬───────────┘
          │
          ▼
┌─────────────────────┐
│ 渲染到 UI 组件       │
└─────────────────────┘
```

**实时更新机制**：
- SSE 连接监听 `/api/news/stream`
- 后端一轮采集只在轮末广播一条汇总事件 `batch:CHINA=3,USA=5`（不再每条新闻各推一次）
- 前端 300ms 防抖后只失效受影响的部分：`['news','all']` + 每个国家的 `['news','country',code]` + `['news','statistics']`
- 旧版载荷（`created:id` 等）仍兼容，走 `invalidateQueries({ queryKey: ['news'] })` 整组失效
- **5 分钟轮询只在 SSE 重试耗尽后启动**，连接恢复（`onopen`）即停止

---

## 七、代码关键位置

| 功能 | 文件路径 | 关键方法/类 |
|------|---------|------------|
| 采集编排 | `service/NewsFetchService.java` | `fetchNewsPeriodically()`（编排层，222 行） |
| 媒体源/GDELT 通道 | `service/HttpFetchChannel.java` / `service/GdeltChannel.java` | 三通道采集实现 |
| 静态 feed 配置 | `service/FetchFeedConfig.java` | 21 国检索参数、媒体源清单 |
| 文本处理 | `service/NewsItemProcessor.java` | `detectTag()`, `detectSeverity()`, 摘要生成 |
| 清洗工具 | `service/RssTextUtil.java` | `normalizeTitle()`, `formatTimeDesc()`, HTML 剥离 |
| 新闻服务 | `service/NewsService.java` | `getAllNewsGroupedByCountry(days, perCountry)`, `getNewsByIds()`, `getNewsStatistics()`, `getNewsTrends()` |
| 新闻实体 | `entity/NewsItem.java` | 新闻数据模型 |
| 国家推断 | `util/ContinentInference.java` / `util/CountryInference.java` | `continentOf()` / 文本归属推断 |
| SSE 推送 | `config/SseBroadcaster.java` | `broadcastNewsUpdate()` |
| 新闻面板 | `components/news/NewsPanel.tsx` | 前端新闻展示 |
| 新闻数据 Hook | `hooks/useNewsData.ts` | 数据获取逻辑 |
| 新闻状态 | `stores/newsStore.ts` | 客户端状态管理 |
