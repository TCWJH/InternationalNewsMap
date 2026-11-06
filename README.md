# International News Map · PRTS 全球情报终端

> 一个仿《明日方舟》官方官网视觉风格的国际新闻可视化监控系统。基于 **Spring Boot 3 + React 19 + TypeScript + MySQL + ECharts** 构建，在交互式世界地图上实时呈现全球热点新闻、风险评级与数据分析。

![tech](https://img.shields.io/badge/Java-17-orange) ![tech](https://img.shields.io/badge/Spring%20Boot-3.4.5-green) ![tech](https://img.shields.io/badge/MySQL-8.0-blue) ![tech](https://img.shields.io/badge/React-19-61DAFB) ![tech](https://img.shields.io/badge/TypeScript-5.7-3178C6) ![tech](https://img.shields.io/badge/ECharts-6.1-red)

---

## ✨ 项目简介

本项目将国际新闻数据以「明日方舟 PRTS 终端」的赛博军事美学呈现：

- **世界地图情报中枢** — 点击大洲进入区域视图，点击国家查看实时新闻
- **风险热力图** — 根据新闻频次与严重度自动渲染各国风险等级
- **实时数据流** — RSS 自动采集 + SSE 推送，无需手动刷新
- **数据分析面板** — 标签分布、严重度统计、趋势折线、国家关联力导向图
- **历史回放** — 滑动时间轴查看任意日期的全球新闻快照
- **后台管理** — 新闻 CRUD + 配图上传、用户管理、角色权限控制
- **登录体验** — 实时校验用户名/邮箱/手机号唯一性、图形验证码、"记住我"7天免登

---

## 🎨 视觉设计

整体沿用明日方舟官网 `#world` / `#media` 板块的**深黑 + 冰蓝青色赛博终端**风格：

| 设计元素 | 实现 |
|---------|------|
| 配色体系 | 深黑底色 `#0d1117` + 青色强调 `#00D1FF` + 警戒色（红/橙/绿） |
| 斜切角面板 | `clip-path: polygon()` 实现工业切角边框 |
| 角标装饰 | L 型青色边角线（`::before` / `::after`） |
| 终端噪点 | 固定层半透明纹理叠加，营造 CRT 质感 |
| 加载序列 | 仿方舟启动动画 + 进度条 + 版权信息 |
| 字体 | JetBrains Mono（技术标签）+ Noto Sans SC（中文正文） |

CSS 变量统一定义在 `frontend/src/styles/global.css` 的 `:root`，便于全局换肤。

---

## 🏗️ 技术栈

### 后端
- **Spring Boot 3.4.5** / **Java 17**
- **Spring Data JPA** — 数据持久化（Hibernate `ddl-auto: update`）
- **Spring Security 6** — 身份认证、CSRF 防护、Remember-Me（7 天免密登录）
- **MySQL 8.0** — 主数据库（utf8mb4 全 Unicode 支持）
- **SSE (Server-Sent Events)** — 实时新闻推送
- **Multipart File Upload** — 文件上传（头像/新闻配图），格式与路径安全校验

### 前端
- **React 19** + **TypeScript 5.7** — UI 框架与类型系统
- **Vite 8** — 构建工具与开发服务器
- **ECharts 6.1** — 世界地图、热力图、各类图表
- **TanStack Query (React Query)** — 服务端状态管理与缓存
- **Zustand** — 客户端全局状态管理
- **React Router 7** — 前端路由（Dashboard / Admin / Profile）
- **CSS Modules** — 组件级样式隔离

---

## 📁 项目结构

### 项目根目录

| 文件 | 作用 |
|------|------|
| `pom.xml` | Maven 依赖与构建配置，管理 Spring Boot、MySQL、JPA 等依赖 |
| `.env.example` | 环境变量模板（数据库密码、Remember-Me 密钥） |

### 后端代码 (`src/main/java/com/mohong/newsmap/`)

**启动入口**
| 文件 | 作用 |
|------|------|
| `InternationalNewsMapApplication.java` | Spring Boot 启动类，`@EnableScheduling` 启用定时任务，`@ServletComponentScan` 扫描 Web 组件 |

**配置层 (`config/`)**
| 文件 | 作用 |
|------|------|
| `SecurityConfig.java` | Spring Security 6 配置：授权规则、CSRF、CORS、Remember-Me、异常处理 |
| `WebConfig.java` | MVC 配置：静态资源路径、跨域、JSON 序列化 |
| `SseBroadcaster.java` | SSE 广播中心，管理所有客户端连接，新闻变更时推送通知 |
| `GlobalExceptionHandler.java` | 全局异常处理，统一返回 JSON 错误格式 |
| `EncodingFilter.java` | UTF-8 编码 + 异步支持过滤器 |
| `OnlineUserListener.java` | 在线用户监听器，统计在线人数 |
| `RememberMeConfig.java` | Remember-Me 配置，暴露 Bean 供 Controller 注入 |
| `SpaForwardController.java` | SPA 路由转发，处理前端路由刷新问题 |

**控制层 (`controller/`)**
| 文件 | 作用 |
|------|------|
| `NewsController.java` | 新闻查询 API：列表、分页、搜索、统计、趋势、关联、SSE 推送 |
| `NewsAdminController.java` | 后台新闻管理：新增、编辑、删除（需 ADMIN 角色） |
| `CountryController.java` | 国家数据 API：列表、详情、风险热力图、图层数据 |
| `AuthController.java` | 认证 API：登录、注册、免密登录、验证码、用户信息、密码修改 |
| `AdminUserController.java` | 用户管理 API：列表、详情、更新、重置密码（需 ADMIN） |
| `CaptchaController.java` | 图形验证码 API：生成、验证 |
| `FileUploadController.java` | 文件上传 API：头像、新闻配图 |
| `EventController.java` | 事件脉络 API：活跃事件列表、事件详情（含报道链） |
| `EventAdminController.java` | 事件聚类维护 API：全量重建（需 ADMIN） |
| `BriefingController.java` | 每日简报 API：按日期取简报、可选日期列表 |
| `BriefingAdminController.java` | 简报维护 API：强制重算快照（需 ADMIN） |
| `FollowController.java` | 关注订阅 API：列表/新增/取消/标记已读（需登录） |
| `WeeklyController.java` | 周报 API：按周期取周报、可选周期列表 |
| `WeeklyAdminController.java` | 周报维护 API：强制重算（需 ADMIN） |

**服务层 (`service/`)**
| 文件 | 作用 |
|------|------|
| `NewsFetchService.java` | RSS 定时采集：6 个媒体源（真实摘要）+ 21 国 Google News（含限流退避与轮转） |
| `EventClusterService.java` | 事件聚类（TDT 规则法）：加权 overlap 相似度、事件链维护、陈旧关闭 |
| `BriefingService.java` | 每日简报：当日事件打分排序、多样性约束、快照冻结、07:00 预生成 |
| `FollowService.java` | 关注订阅：目标校验、未读进展实时计算、已读推进、上限 30 |
| `WeeklyService.java` | 每周简报：周度聚合与环比、Top 事件/区域热度、周期冻结、周一 08:00 预生成 |
| `NewsService.java` | 新闻业务逻辑：查询、统计、趋势分析、关联计算 |
| `CountryService.java` | 国家数据服务：风险评分计算、图层数据管理 |
| `AuthServiceImpl.java` | 认证业务逻辑：登录验证、注册、密码修改、免密登录 |
| `FileStorageService.java` | 文件存储服务：格式校验、路径生成、安全处理 |
| `CaptchaService.java` | 图形验证码生成与验证 |
| `VerifyCodeService.java` | 邮箱/手机验证码发送与验证 |
| `AdminUserDetailsService.java` | Spring Security 用户详情服务，从数据库加载用户 |

**数据层 (`entity/`, `repository/`, `dto/`)**
| 文件 | 作用 |
|------|------|
| `entity/NewsItem.java` | 新闻实体：标题、标签、严重度、国家、来源、发布时间、所属事件 |
| `entity/NewsEvent.java` | 新闻事件实体：首报/最新标题、标签、关键词、报道数、状态 |
| `entity/DailyBriefing.java` | 每日简报快照：日期唯一、JSON payload、生成时间 |
| `entity/WeeklyBriefing.java` | 每周简报快照：周期起始日唯一、JSON payload |
| `entity/UserFollow.java` | 关注订阅：username + type(COUNTRY/TAG/EVENT) + targetValue 唯一 |
| `entity/Country.java` | 国家实体：代码、名称、人口、GDP、风险评分 |
| `entity/AdminUser.java` | 用户实体：用户名、密码（BCrypt）、邮箱、手机、角色 |
| `repository/` | Spring Data JPA 接口，自动生成 CRUD 方法 |
| `dto/` | 数据传输对象，定义 API 请求/响应结构 |

**工具类 (`util/`)**
| 文件 | 作用 |
|------|------|
| `ContinentInference.java` | 国家→大洲归属推断工具，通过 ISO 代码映射到所属大洲 |

### 前端代码 (`frontend/src/`)

**入口与路由**
| 文件 | 作用 |
|------|------|
| `main.tsx` | React 入口，创建根节点并渲染 App |
| `App.tsx` | 应用主组件：路由配置、全局状态初始化、SSE 连接、键盘快捷键 |

**页面 (`pages/`)**
| 文件 | 作用 |
|------|------|
| `DashboardPage.tsx` | 主仪表盘：世界地图 + 新闻面板 + 数据分析面板 |
| `AdminPage.tsx` | 后台管理页面：新闻管理、用户管理、聚类质检（需 ADMIN 角色） |
| `ProfilePage.tsx` | 用户个人资料页面：修改信息、修改密码（需登录） |

**组件 (`components/`)**

| 目录 | 文件 | 作用 |
|------|------|------|
| `layout/` | `Header.tsx` | 顶部导航栏：Logo、搜索框、播放按钮、时钟、用户信息 |
| | `Sidebar.tsx` | 侧边栏：标签过滤、严重度过滤、收藏列表 |
| | `BottomTicker.tsx` | 底部新闻滚动条：实时新闻标题滚动展示 |
| | `AppLayout.tsx` | 应用布局容器：整合 Header + 主内容区 + BottomTicker |
| `map/` | `WorldMap.tsx` | ECharts 世界地图核心组件：全球/大洲视图切换、风险热力图、国家点击 |
| `news/` | `NewsPanel.tsx` | 新闻列表面板：按国家分组展示新闻 |
| | `NewsDetail.tsx` | 新闻详情弹窗：标题、内容、来源链接 |
| | `NewsItemCard.tsx` | 单条新闻卡片：标签、严重度、时间、标题 |
| | `CountryDetailCard.tsx` | 国家详情卡片：风险评分、新闻数量 |
| `analytics/` | `AnalyticsPanel.tsx` | 数据分析面板容器：统计概览、趋势、关联图 |
| | `OverviewTab.tsx` | 统计概览：标签分布、严重度统计、大洲分布 |
| | `TrendTab.tsx` | 趋势图表：按日期+标签聚合的折线图 |
| | `CorrelationTab.tsx` | 关联图表：国家间新闻共现力导向图 |
| `events/` | `EventTreePanel.tsx` | 事件脉络面板：活跃事件列表 + 可展开报道树 + 天数筛选 |
| `briefing/` | `BriefingPanel.tsx` | 每日简报页：数字概览、信号、Top 8 看点、主题速览、区域热度、日期切换 |
| `follows/` | `FollowsPanel.tsx` | 关注订阅面板：订阅列表、未读进展数、查看动态直达、取消关注、登录引导 |
| `weekly/` | `WeeklyPanel.tsx` | 每周简报页：环比概览、7 天趋势、主题分布、Top 事件、区域热度对照 |
| `playback/` | `PlaybackControls.tsx` | 历史回放控制器：时间轴滑动、日期选择、日/周粒度切换 |
| `auth/` | `LoginOverlay.tsx` | 登录弹窗：用户名/密码登录、免密登录、注册 |
| | `UserDropdown.tsx` | 用户下拉菜单：个人资料、后台管理、退出登录 |
| `common/` | `LoadingScreen.tsx` | 启动加载动画：仿明日方舟启动序列 |
| | `SearchOverlay.tsx` | 搜索弹窗：全局关键词搜索 |

**状态管理 (`stores/`)**
| 文件 | 作用 |
|------|------|
| `authStore.ts` | 认证状态：登录状态、用户信息、CSRF Token、登录/登出/注册方法 |
| `mapStore.ts` | 地图状态：视图模式（全球/大洲）、选中国家、风险地图数据、图层数据 |
| `newsStore.ts` | 新闻状态：标签过滤、严重度过滤、收藏列表、搜索关键词、回放日期 |
| `readStore.ts` | 已读状态：localStorage 持久化、未读计数、批量标记、容量淘汰 |
| `uiStore.ts` | UI 状态：面板开关（新闻/分析/搜索/登录）、分析标签页、加载状态 |

**数据获取 (`hooks/`)**
| 文件 | 作用 |
|------|------|
| `useNewsData.ts` | 新闻数据 hook：获取新闻列表、统计、趋势、搜索结果 |
| `useBriefing.ts` | 每日简报 hook：简报内容 + 可选日期列表 |
| `useFollows.ts` | 关注订阅 hook：订阅列表 + 增删/已读 mutations（未登录不启用） |
| `useWeekly.ts` | 周报 hook：周报内容 + 可选周期列表 |
| `useCountryData.ts` | 国家数据 hook：获取风险地图、图层数据 |
| `useAdminData.ts` | 后台数据 hook：获取用户列表、新闻管理数据 |
| `useECharts.ts` | ECharts 初始化 hook：创建图表实例、响应式更新 |
| `useSSE.ts` | SSE 连接 hook：实时推送订阅、自动重连、轮询降级 |

**API 封装 (`api/`)**
| 文件 | 作用 |
|------|------|
| `client.ts` | 基础 API 客户端：axios 实例、请求/响应拦截器、认证相关 API |
| `news.ts` | 新闻 API：列表、搜索、统计、趋势、关联、历史 |
| `events.ts` | 事件 API：活跃事件列表、事件详情 |
| `briefing.ts` | 简报 API：按日期取简报、可选日期 |
| `follows.ts` | 关注订阅 API：列表/新增/取消/已读 |
| `weekly.ts` | 周报 API：按周期取周报、周期列表 |
| `country.ts` | 国家 API：列表、详情、风险地图、图层 |
| `admin.ts` | 后台 API：用户管理、新闻管理 |
| `upload.ts` | 上传 API：图片上传 |

**数据与工具 (`data/`, `utils/`)**
| 文件 | 作用 |
|------|------|
| `continents.ts` | 大洲配置：名称、中心坐标、缩放级别 |
| `countryToContinent.ts` | 国家→大洲映射表：ISO 代码到大洲名称 |
| `countryAliases.ts` | 国家别名映射：处理不同数据源的国家名称差异 |
| `area-data.json` | 大洲区域数据：大洲视图的地理区域定义 |
| `mockCountryData.ts` | 模拟国家数据：人口、GDP、风险评分 |
| `mockNewsData.ts` | 模拟新闻数据：后端不可用时的降级数据 |

**样式与类型 (`styles/`, `types/`)**
| 文件 | 作用 |
|------|------|
| `global.css` | 全局样式：CSS 变量、重置样式、通用类 |
| `theme.css` | 主题样式：赛博终端风格定义 |
| `types/index.ts` | TypeScript 类型定义：所有接口、枚举、类型别名 |

---

## 🔧 功能实现逻辑

### 1. 世界地图与风险热力图

**实现流程：**

1. **GeoJSON 加载**（`WorldMap.tsx:43-75`）：依次尝试从本地静态资源 `/data/world.json`、阿里云 CDN、jsDelivr CDN 加载世界地图 GeoJSON 数据
2. **视图模式切换**：
   - **全局视图**：显示 6 个大洲的散点标记，点击散点进入大洲视图
   - **大洲视图**：聚焦所选大洲，显示国家名称和边界，支持风险热力图渲染
3. **风险评分计算**（`CountryService.java`）：根据新闻数量和严重度计算每个国家的风险评分
4. **热力图渲染**（`WorldMap.tsx:87-117`）：根据风险评分/新闻密度/人口/GDP 动态计算颜色透明度

**交互逻辑：**
- 点击大洲散点 → 切换到大洲视图
- 点击国家 → 选中该国家并打开新闻面板
- 点击空白区域 → 返回全球视图
- 鼠标悬停国家 → 显示国家名称和新闻数量弹窗

### 2. 实时新闻推送（SSE）

**后端实现**（`SseBroadcaster.java` + `NewsController.java`）：

1. `SseBroadcaster` 维护一个 `CopyOnWriteArrayList<SseEmitter>` 存储所有客户端连接
2. 客户端连接 `/api/news/stream` 时，创建 `SseEmitter` 并注册到列表
3. 新闻数据变更时（新增/更新/删除），调用 `broadcastNewsUpdate()` 向所有客户端推送 `news-update` 事件
4. 连接关闭/超时/出错时自动从列表移除

**前端实现**（`useSSE.ts`）：

1. 使用 `EventSource` 连接 SSE 端点
2. 收到 `news-update` 事件时，调用 `queryClient.invalidateQueries({ queryKey: ['news'] })` 刷新所有新闻数据
3. 连接失败时自动重试（指数退避：1s → 2s → 4s）
4. 超过最大重试次数后静默降级，依赖 5 分钟轮询机制

### 3. 用户认证系统

**登录流程：**

1. 前端调用 `/api/auth/captcha` 获取图形验证码
2. 用户输入用户名、密码、验证码后，调用 `/api/auth/login`
3. 后端验证：验证码 → 用户名密码 → 创建认证会话
4. 若勾选"记住我"，写入 7 天有效期的 `remember-me` cookie
5. 登录成功后获取 CSRF Token 并存储到 localStorage
6. 后续所有写请求自动在请求头注入 `X-CSRF-TOKEN`

**免密登录流程：**

1. 用户选择"免密登录"，输入邮箱/手机号
2. 调用 `/api/auth/send-verify-code` 发送验证码
3. 用户输入验证码后，调用 `/api/auth/login-without-password`
4. 后端验证验证码有效性，通过后创建认证会话

**权限控制**（`SecurityConfig.java`）：
- `/api/news/**` GET 请求：公开访问
- `/api/countries/**` GET 请求：公开访问
- `/api/auth/**`：公开访问
- `/api/admin/**`：需要 ADMIN 角色
- `/api/upload/image/news`：需要 ADMIN 角色
- `/api/upload/image/avatar`：需要登录
- `/admin` 页面：需要登录
- `/profile` 页面：需要登录

### 4. 新闻数据采集与处理

**RSS 采集流程**（`NewsFetchService.java`）：

一轮采集分三段（按优先级），任一段失败不影响其它段：

**① 媒体源（先跑，真实摘要来源）**
- NPR World / France24 / Sky News / CBS / LA Times / Anadolu 六个源，**均可直连**，不依赖代理
- 这些源的 `description` 是**真实正文首段**，清洗后写入 `news_item.summary`（>1000 字截断），用于详情页展示、简报摘要与聚类词元
- 全球新闻需要判断归属国：`CountryInference` **先看标题**（标题里的国名才是主角），标题无国名才退到摘要；库里没有的国家（伊朗/以色列等）直接跳过，不硬塞
- 泛读测试过的源（BBC/Guardian/半岛/NYT/DW 等）在本机不可达，未纳入

**② GDELT 主聚合层（21 个国家覆盖兜底）**
1. `GET api.gdeltproject.org/api/v2/doc/doc?query=sourcelang:eng sourcecountry:{FIPS}&mode=artlist&timespan=1d`，免费无 key，`sourcecountry` 直接标注归属国（跳过标题推断）
2. **GDELT 用 FIPS 10-4 国家码而非 ISO**——俄罗斯 RS、德国 GM、澳大利亚 AS、西班牙 SP，用 ISO 会直接报 Invalid Country
3. **全局节流 8 秒/次**（官方限流 1 次/5 秒，按出口 IP 计）；命中 429 **立即熔断、不做短退避重试**——GDELT 的封锁策略是封锁期内再次请求会重置封锁时钟，探测越频繁锁得越死。熔断时长按**连续 429 次数递增：30 分钟 → 2 小时 → 6 小时封顶**（固定 30 分钟的探测节奏恰好每半小时重置一次服务端时钟，实测会导致永远无法解封）；任何一次成功响应即清零计数。专用 30 秒超时（GDELT 慢查询常超 15 秒全局超时）
4. 低质过滤：标题 < 30 字符的转载农场垃圾文直接丢弃；无摘要（入库 summary 为空）
5. 实测注意：本机出口 IP 与其它 GDELT 用户共享限流窗口；封锁一般几十分钟自愈，开发期别用 curl 手打 GDELT（与应用抢同一个限流窗口）

**③ 按国家检索的 Google News（补充通道）**
1. 优先直连 `news.google.com`；不可达时降级 rss2json.com 代理。**直连按 host 熔断**：连续失败 2 次后 30 分钟内不再直连（否则每个源白等 15 秒超时）
2. **限流治理**：rss2json 免费额度对突发请求返回 429，命中后退避 90 秒重试一次，仍限流则冷却 10 分钟并结束本轮；**国家源按游标轮转**，本轮被打断就从断点续传，避免"每轮都从 CHINA 开始、后面的国家永远轮不到"
3. 解析 RSS 响应，提取标题、发布时间；标题做 **HTML 实体反转义**（`unescapeHtml`）

**分类（三档漏斗，全部免费）**
1. 关键词表：10 主题类 + GENERAL 兜底，按优先级依次匹配，英文统一走**词边界正则**（`\b`：词干词按前缀匹配、完整词允许复数但排除子串误伤）
2. **kNN 向量兜底**（`EmbeddingKnnClassifier`）：GENERAL 的新闻用标题+摘要向量在存量已分类样本（启动时约 1800 个）中找 top-5 邻居投票，≥3 票且最相似邻居余弦 ≥0.55 才改判，宁缺毋滥；样本随入库自动生长
3. 仍不足 → GENERAL
4. 严重度（CRIT/WARN/STBL）仍由关键词判定，英文用词边界正则避免子串误报
5. **语义向量**（`EmbeddingService`）：ONNX Runtime 本地跑 all-MiniLM-L6-v2（384 维，CPU 毫秒级），标题+摘要编码后存 `news_item.embedding`，分类与聚类共用；模型缺失时全链路自动退回纯词面，功能不中断
6. 去重（`existsByTitle`）后保存；`ContinentInference` 推断大洲；`SseBroadcaster` 推送更新

> Google News 与 GDELT 的响应都**没有可用摘要**，这两条通道入库的 `summary` 为空；真实摘要只来自媒体源。

**模型准备**（向量功能一次性准备，~90MB）：
```bash
mkdir -p models/all-MiniLM-L6-v2 && cd models/all-MiniLM-L6-v2
base=https://hf-mirror.com/sentence-transformers/all-MiniLM-L6-v2/resolve/main
curl -sL -o tokenizer.json $base/tokenizer.json
curl -sL -o config.json $base/config.json
curl -sL -o tokenizer_config.json $base/tokenizer_config.json
curl -sL -o model.onnx $base/onnx/model.onnx
```
不下载也能正常使用——只是分类与聚类退回纯关键词/词面模式。

### 5. 数据分析面板

**统计概览**（`OverviewTab.tsx`）：
- 标签分布饼图：统计各标签新闻数量占比
- 严重度统计柱状图：CRIT/WARN/STBL 分布
- 大洲分布图：各大洲新闻数量
- Top 国家列表：新闻数量最多的国家

**趋势分析**（`TrendTab.tsx`）：
- 按日期+标签聚合的折线图
- 支持按国家筛选
- 默认显示最近 7 天数据

**关联分析**（`CorrelationTab.tsx`）：
- 力导向图展示国家间新闻共现关系
- 计算同一日期出现 ≥2 次的国家对
- 边的粗细表示共现频率

### 6. 历史回放

**实现逻辑**（`PlaybackControls.tsx` + `useNewsData.ts`）：

1. 用户通过时间轴选择日期，支持**按日 / 按周**两种粒度（按周=步长 7 天，展示该周结束时的累积快照，后端无需配合）
2. 调用 `/api/news/history?date=YYYY-MM-DD` 获取该日期之前的所有活跃新闻
3. 前端切换到历史数据模式，地图和新闻面板显示历史快照
4. 关闭回放后恢复实时数据

### 7. 后台管理

**新闻管理**（`AdminPage.tsx` + `NewsAdminController.java`）：
- 分页显示所有新闻（含已删除）
- 新增新闻：填写标题、国家、标签、严重度、来源链接
- 编辑新闻：修改各项字段，支持上传配图
- 删除新闻：软删除（设置 `is_active = false`）

**用户管理**（`AdminPage.tsx` + `AdminUserController.java`）：
- 分页显示所有用户
- 查看用户详情：用户名、邮箱、手机、角色、注册时间
- 更新用户信息：邮箱、手机、地址、启用状态
- 重置用户密码

### 8. 搜索功能

**全局搜索**（`SearchOverlay.tsx`）：

1. 按 `Ctrl+K` 或 `/` 打开搜索弹窗
2. 输入关键词，实时调用 `/api/news/search?keyword=xxx`
3. 搜索结果按匹配度排序，显示标题、国家、标签、时间
4. 点击结果打开新闻详情

### 9. 收藏功能

**实现逻辑**（`newsStore.ts`）：

1. 用户点击新闻卡片的收藏按钮
2. `toggleBookmark(id)` 切换收藏状态
3. 收藏列表持久化到 localStorage（`news_bookmarks`）
4. 侧边栏显示收藏列表
5. 支持"只看收藏"过滤模式

### 10. 加载动画

**启动序列**（`LoadingScreen.tsx`）：

1. 仿明日方舟启动动画：背景渐变 + 进度条
2. 显示"初始化系统..."、"加载地图数据..."等提示文字
3. 进度条完成后自动隐藏
4. 支持手动跳过


### 11. 事件脉络（词面规则 + 向量语义双通道聚类）

**实现逻辑**（`EventClusterService.java`）：

1. 同一国家 + 14 天时间窗内的新闻作为归并候选（最多 120 条）；标签冲突（如 SPORTS vs JUSTICE）直接排除，GENERAL 不参与排除
2. 词元提取（**带权重**）：标题实词 2.0、数字 2.0、引号内专名 2.5、中文二元组 1.0；摘要**只取专有名词与数字**（1.5）——摘要里的套话会把同题材新闻拉成一团，所以不进词元
3. 国家名与派生词（Russian/Japanese/australia's…）全部剔除，否则"澳大利亚的天气"会因共享 australian 并进"澳大利亚的世界杯"（实测最主要的误并来源）；通用新闻词（live/update/breaking/strategy/unveil…）进停用表
4. **词面通道**：加权 overlap 系数（交集权重 / 较小一侧总权重）≥ 0.30（同标签 +0.04）判定为同一事件；至少共享 2 个词元。用 overlap 而不是 Jaccard：标题只有 8~12 个词，Jaccard 的分母会随事件词元累积不断膨胀，导致"标题 vs 事件"天然打不满分（这是改造前 92% 事件只有一条报道的根因）
5. **向量通道**（模型可用时）：新闻向量与事件语义中心的余弦相似度融合进词面分（`fuse`）——余弦 ≥0.82 直接并入（完全改写也能聚上）；0.72~0.82 需词面沾边（≥0.08）防"同题材不同事件"；词面通道行为完全不变。事件语义中心 = 成员向量的**运行均值**，随报道演进
6. 命中则挂到已有事件下，否则新建事件；事件关键词随报道合并（上限 40 个）
7. 每日 3:30 自动关闭 14 天无新报道的事件（ACTIVE → CLOSED）
8. 前端 `EventTreePanel` 以**时间线**展示：全部报道（含起点，标「起点」徽标）按时间升序排列，节点带来源国标记与单行摘要——同一事件的多国报道演化一目了然
9. **聚类质检**：管理面板「聚类质检」标签页随机抽 8 个活跃事件（`GET /api/admin/cluster/audit`），列出成员标题与归并得分
10. **阈值标定**：`scripts/dev/cluster_tune.py` 用库里真实标题在内存里重放聚类（词面通道），改参数前先在这里试

**实测效果**：词面时代 3465 条 → 单条 83% / 平均 1.34；引入向量融合后 3540 条 → 2221 事件（平均 **1.59 条/事件**），最大事件 21 条，全量向量回填仅 11.7 秒（CPU）

**已知局限**：跨国覆盖的同一事件会按归属国拆开（实验过跨国家聚类，平均报道数反而下降且出现"不同国家的世界杯门票"误并，故不采用；后续可做实体锚点跨语言对齐）

### 12. 每日简报与已读标记

**简报**（`BriefingService.java`）：回答「今天世界上发生了什么」

1. 数据源：当日有报道推进的事件（复用事件聚类结果）
2. 排序分 = 严重度权重（CRIT 5 / WARN 2.6 / STBL 1）× 当日报道加成 × 事件链加成 × 新事件加成；持续发酵的事件可追平孤立的危急消息
3. 多样性约束：头条同一主题最多 2 条，小众主题优先占位；主题分组剔除已进头条的事件
4. 快照冻结：历史日期生成一次即冻结；「最新数据日」的简报按 15 分钟粒度刷新（页面标注「数据截至 HH:mm」；以最新数据日而非日历日为基准，避免凌晨 0 点后简报被冻结）；每天 07:00 预生成
5. 内容：数字概览 + 一句话信号 + Top 8 看点（NEW/UPDATE/ONGOING 徽标 + **一句话摘要**（事件有 ≥2 条真实摘要时用 **TextRank**（`TextRankService.java`，纯 Java PageRank 抽句）从多条报道中抽 2 句生成事件级摘要；单条真实摘要直接用；没有就退回当日最新 3 条标题拼接）+ **排序理由标注**（危急/当日 N 条/已追踪 N 天/新事件））+ 主题速览 + 区域热度
6. 快照序列化为 JSON 存 `daily_briefing` 表（含 LONGTEXT payload）

**已读标记**（`readStore.ts`，纯前端）：

1. 打开新闻详情即标记已读，状态存 localStorage（`prts_read_state`，上限 4000 条，超出淘汰最旧）
2. 简报条目计算未读数（`n 未读` / `已读`），支持「全部已读」
3. 顶栏「简报」按钮与侧栏 BRIEF 入口展示未读计数；已读卡片在新闻列表中压暗显示
4. 每天首次打开网站且最新简报未看过时，自动弹出简报（1.5s 延迟避开加载动画，每浏览器每天至多一次）
5. 新闻面板提供「只看未读」开关（打开/关闭面板时自动复位，与收藏过滤一致）
6. 阅读状态是私人数据且无跨设备需求，故放浏览器本地；将来要云同步只需替换 readStore 的读写

### 13. 关注订阅

**实现逻辑**（`FollowService.java` + `user_follow` 表）：关注国家 / 主题 / 事件，有新报道时提示。

1. 一张表覆盖三种类型：`targetValue` 统一存字符串——COUNTRY 存国家代码（USA）、TAG 存标签名（DEFENSE）、EVENT 存事件 id
2. 「新进展」判定：`publishedAt > lastSeenAt` 的活跃报道数，**实时查询不冗余存储**；lastSeenAt 在查看动态时推进
3. 目标存在性校验（国家代码/十类主题标签/事件 id），重复订阅幂等，每人上限 30 条
4. 未读报道 id 一并返回（新→旧最多 20 条），点「查看动态」批量记入本地已读
5. 全部接口需登录；未认证 AJAX 由 Security 入口点返回 401 JSON
6. 入口：新闻面板顶部「☆ 关注」（选中国家优先，其次当前主题）、事件脉络每行星标、侧栏 FOLLOW 面板管理

### 14. 每周简报

**实现逻辑**（`WeeklyService.java` + `weekly_briefing` 表）：回答「这周世界上发生了什么」。

1. 报告周期固定周一~周日；默认展示「最新数据所在周」，可切换历史周期
2. 复用每日简报的聚合查询：报道数/事件数/新起事件数/危急数/国家数 + **上周环比**
3. 内容：数字概览（含环比）、一句话信号、7 天趋势条形图、主题分布、Top 10 事件（跨度天数）、区域热度 Top 10（含上周对照）
4. 快照语义与简报一致：周期结束后冻结；进行中的周期每 60 分钟刷新；每周一 08:00 预生成上周完整报告
5. 空周期返回 empty 而不落库，避免污染周期列表

---

## 🔌 核心 API

### 认证与用户

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| POST | `/api/auth/login` | 用户登录（含图形验证码 + Remember-Me） | 公开 |
| POST | `/api/auth/register` | 用户注册 | 公开 |
| POST | `/api/auth/send-verify-code` | 发送邮箱/手机验证码 | 公开 |
| POST | `/api/auth/login-without-password` | 邮箱/手机验证码免密登录 | 公开 |
| GET | `/api/auth/status` | 当前认证状态 | 公开 |
| GET | `/api/auth/csrf` | 获取 CSRF Token | 公开 |
| GET | `/api/auth/profile` | 当前用户资料 | 登录 |
| PUT | `/api/auth/profile` | 更新个人资料 | 登录 |
| PUT | `/api/auth/password` | 修改密码 | 登录 |
| GET | `/api/auth/check-username` | 检查用户名唯一性 | 公开 |
| GET | `/api/auth/check-email` | 检查邮箱唯一性 | 公开 |
| GET | `/api/auth/check-phone` | 检查手机号唯一性 | 公开 |
| GET | `/api/auth/online` | 在线用户数 | 公开 |
| POST | `/api/auth/logout` | 登出 | 登录 |

### 新闻查询（公开读取）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/news` | 全部新闻列表 |
| GET | `/api/news/paged` | 分页新闻列表 |
| GET | `/api/news/{countryCode}` | 指定国家新闻（支持 tag/severity 过滤） |
| GET | `/api/news/item/{id}` | 单条新闻详情 |
| GET | `/api/news/search?keyword=xxx` | 关键词搜索 |
| GET | `/api/news/statistics` | 统计数据（标签/严重度/大洲分布/Top 国家） |
| GET | `/api/news/trends` | 时间趋势（按日期+标签聚合） |
| GET | `/api/news/correlations` | 国家关联（同一日期出现 ≥2 次的国家对） |
| GET | `/api/news/history?date=YYYY-MM-DD` | 历史快照 |
| GET | `/api/news/stream` | **SSE 实时推送**（`text/event-stream`） |

### 事件与每日简报（公开读取）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/events?days=14&limit=50` | 活跃事件列表（按最近活动倒序） |
| GET | `/api/events/{id}` | 事件详情（含按时间升序的报道链） |
| GET | `/api/briefing` | 每日简报（默认最近有数据的一天，支持 `?date=YYYY-MM-DD`） |
| GET | `/api/briefing/dates?limit=14` | 有数据的最近日期列表 |
| POST | `/api/admin/events/rebuild` | 全量重建事件聚类 | ADMIN |
| POST | `/api/admin/briefing/regenerate` | 强制重算指定日期简报 | ADMIN |

### 国家与图层（公开）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/countries` | 国家列表 |
| GET | `/api/countries/{code}` | 指定国家信息 |
| GET | `/api/countries/risk-map` | 风险热力图（含新闻计数） |
| GET | `/api/countries/layers` | 图层叠加数据（人口、GDP、风险评分） |

### 图片验证码

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/auth/captcha` | 获取验证码图片（Base64） |
| POST | `/api/auth/captcha/verify` | 验证验证码 |

### 文件上传（需登录 + CSRF）

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| POST | `/api/upload/image` | 通用图片上传 | 登录用户 |
| POST | `/api/upload/image/avatar` | 头像上传 | 登录用户 |
| POST | `/api/upload/image/news` | 新闻配图上传 | ADMIN |

### 后台管理（需登录 + CSRF + ADMIN 角色）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/admin/users` | 用户列表 |
| GET | `/api/admin/users/{id}` | 用户详情 |
| PUT | `/api/admin/users/{id}` | 更新用户（邮箱/手机/地址/启用状态） |
| PUT | `/api/admin/users/{id}/password` | 重置密码 |
| GET | `/api/admin/users/stats` | 用户统计 |
| GET | `/api/admin/news` | 后台新闻列表 |
| GET | `/api/admin/news/paged` | 分页新闻 |
| POST | `/api/admin/news` | 新增新闻 |
| PUT | `/api/admin/news/{id}` | 编辑新闻（含配图） |
| DELETE | `/api/admin/news/{id}` | 删除新闻（软删除） |

---

## 🚀 快速开始

### 本地开发

**前置条件**：JDK 17、Maven、Node.js 20+、MySQL 8.0

```bash
# 1. 创建数据库
mysql -u root -p -e "CREATE DATABASE international_news_map CHARACTER SET utf8mb4;"

# 2. 复制环境变量模板并填入真实值
cp .env.example .env
# 编辑 .env：填入 DB_PASSWORD 和 REMEMBER_ME_KEY

# 3. 启动后端
mvn spring-boot:run

# 4. 启动前端开发服务器（另开终端）
cd frontend
npm install
npm run dev
```

访问：
- 主页面：`http://localhost:5173/InternationalNewsMap/`（开发）或 `http://localhost:8080/InternationalNewsMap/`（生产）
- 管理后台：`http://localhost:5173/InternationalNewsMap/admin`

### 前端生产构建

```bash
cd frontend
npm run build
```

构建产物自动输出到 `src/main/resources/static/`，随后通过 `mvn spring-boot:run` 运行。

### 测试

```bash
mvn test  # 运行后端单元测试
```

---

## ⚙️ 关键配置

### 后端 `application.yml`

```yaml
server:
  port: 8080
  servlet:
    context-path: /InternationalNewsMap    # 应用上下文路径

spring:
  datasource:
    url: jdbc:mysql://${DB_HOST:localhost}:${DB_PORT:3306}/${DB_NAME:international_news_map}
    username: ${DB_USERNAME:root}
    password: ${DB_PASSWORD:123456}       # 自动读取项目根目录 .env（spring-dotenv）
  jpa:
    hibernate:
      ddl-auto: update                     # 自动建表/更新

rss:
  fetch-interval: 1800000                  # RSS 采集间隔（30 分钟）
  max-entries-per-feed: 10                 # 每个源每次最多抓取条数
  delay-between-feeds-ms: 4000             # 源间请求间隔（太密会触发 rss2json 突发限流）
  direct-enabled: true                     # 直连开关；按 host 连续失败 2 次自动熔断 30 分钟
  global-feeds-enabled: true               # 媒体源（NPR/France24/…）开关：真实摘要来源
  proxy-api-key: ${RSS2JSON_API_KEY:}      # rss2json API Key，配置后不再触发免费额度限流
  rate-limit-pause-ms: 90000               # 命中限流后的退避时长

security:
  remember-me:
    key: ${REMEMBER_ME_KEY}                # 7 天免密登录密钥
```

### 环境变量（`.env`）

`.env` 由 `spring-dotenv` 自动加载（优先级：系统环境变量 > `.env` > 代码默认值），项目根目录放置即可生效。

参考 `.env.example` 填入：
- `DB_PASSWORD` — MySQL 密码
- `REMEMBER_ME_KEY` — 32+ 字符的随机密钥

---

## 🔄 系统工作流程

### 完整数据流

```
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              后端服务 (Spring Boot)                               │
├─────────────────────────────────────────────────────────────────────────────────┤
│                                                                                 │
│  ┌──────────────────┐    定时(30min)    ┌──────────────────┐                   │
│  │ RSS 新闻源        │ ────────────────▶ │ NewsFetchService │                   │
│  │ (Google News)    │                   │                  │                   │
│  └──────────────────┘                   └────────┬─────────┘                   │
│                                                  │                              │
│                                                  ▼                              │
│  ┌──────────────────┐    自动推断      ┌──────────────────┐                   │
│  │                   │ ◀───────────────│ 标签/严重度/大洲 │                   │
│  │   MySQL 数据库    │                   └──────────────────┘                   │
│  │   news_item表     │                          │                              │
│  │   country表       │                          ▼                              │
│  │   admin_user表    │              ┌──────────────────┐                        │
│  └────────┬─────────┘              │ SseBroadcaster   │                        │
│           │                        │ (实时推送)        │                        │
│           ▼                        └────────┬─────────┘                        │
│  ┌──────────────────┐                       │                                  │
│  │  REST API        │ ◀─────────────────────┘                                  │
│  │  NewsController  │                                                          │
│  │  CountryController│                                                         │
│  │  AuthController  │                                                          │
│  │  AdminController │                                                          │
│  └────────┬─────────┘                                                          │
└───────────┼─────────────────────────────────────────────────────────────────────┘
            │ HTTP / SSE
            ▼
┌─────────────────────────────────────────────────────────────────────────────────┐
│                              前端应用 (React)                                    │
├─────────────────────────────────────────────────────────────────────────────────┤
│                                                                                 │
│  ┌──────────────────────────────────────────────────────────────────────────┐   │
│  │                         App.tsx (根组件)                                  │   │
│  │  ├── 路由配置 (Dashboard / Admin / Profile)                             │   │
│  │  ├── 认证状态初始化 (checkStatus)                                        │   │
│  │  ├── CSRF Token 加载                                                    │   │
│  │  └── SSE 实时推送订阅 (useSSE)                                           │   │
│  └──────────────────────────────────────────────────────────────────────────┘   │
│                                          │                                      │
│          ┌───────────────────────────────┼───────────────────────────────┐      │
│          ▼                               ▼                               ▼      │
│  ┌──────────────────┐         ┌──────────────────┐         ┌──────────────────┐ │
│  │   Zustand Stores │         │   TanStack Query │         │   ECharts        │ │
│  │  (客户端状态)     │         │   (服务端状态)    │         │   (可视化)       │ │
│  │  authStore       │         │   useNewsData    │         │   WorldMap       │ │
│  │  mapStore        │         │   useCountryData │         │   AnalyticsPanel │ │
│  │  newsStore       │         │   useAdminData   │         │   Charts         │ │
│  │  uiStore         │         │                  │         │                  │ │
│  └──────────────────┘         └──────────────────┘         └──────────────────┘ │
│                                                                                 │
│  ┌──────────────────────────────────────────────────────────────────────────┐   │
│  │                           UI 组件层                                       │   │
│  │  layout/: Header / Sidebar / BottomTicker                                │   │
│  │  map/: WorldMap (ECharts 世界地图)                                        │   │
│  │  news/: NewsPanel / NewsDetail / NewsItemCard                            │   │
│  │  analytics/: AnalyticsPanel / OverviewTab / TrendTab / CorrelationTab    │   │
│  │  auth/: LoginOverlay / UserDropdown                                      │   │
│  │  common/: LoadingScreen / SearchOverlay                                  │   │
│  └──────────────────────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────────────────────┘
```

### 启动流程

1. **Spring Boot 启动序列**：
   - 加载 `application.yml` 配置
   - 初始化 JPA 实体，自动创建/更新数据库表
   - 执行 `data.sql` 初始化种子数据
   - 启动定时任务 `NewsFetchService`（首次执行在启动后）
   - 初始化 `SseBroadcaster`
   - 启动嵌入式 Tomcat 服务

2. **前端启动序列**：
   - Vite 开发服务器启动
   - `main.tsx` 创建 React 根节点
   - `App.tsx` 初始化：
     - 调用 `checkStatus()` 检查认证状态（通过 cookie 自动恢复会话）
     - 调用 `loadCsrf()` 获取 CSRF Token
     - 调用 `useSSE()` 建立 SSE 连接
   - 渲染 `LoadingScreen` 启动动画
   - 加载完成后显示主界面

### 数据初始化

**初始数据**（`data.sql`）：
- 21 个国家的基础信息（代码、名称、人口、GDP）
- 管理员账号：`admin` / `admin123`（密码已 BCrypt 加密）
- 示例新闻数据

**运行时数据**：
- `NewsFetchService` 定时从 Google News RSS 采集新闻
- 自动推断标签和严重度
- 支持手动在后台管理页面新增/编辑/删除新闻

---

## 🛡️ 安全说明

- **Spring Security 6** 保护 `/api/admin/**`、`/api/upload/**` 与后台路由
- **CSRF Token** 贯穿所有写操作（POST/PUT/DELETE）
- **Remember-Me**（7 天）通过显式 `RememberMeConfig` bean 注入到 `AuthController`，配合 `application.yml` 的 `REMEMBER_ME_KEY` 实现安全令牌
- **Session Cookie** 配置 `http-only` + `same-site=lax`
- **文件上传安全**：格式白名单校验（JPG/PNG/GIF）、文件大小限制（5MB）、安全路径生成（UUID 文件名）、路径遍历攻击防护
- **接口限流**：内存固定窗口限流（`RateLimitService`，按"动作+IP"维度）——登录 10 次/分、注册 5 次/分、实时唯一性校验 30 次/分、验证码发送 3 次/分，缓解用户枚举与批量注册
- **注册验证码**：注册必须携带图形验证码（`captchaKey` 由服务端签发，一次性消费）
- **会话固定防护**：登录成功后销毁旧会话、分配全新会话 ID
- **密码加密**：BCrypt 存储
- 软删除机制（`is_active` 字段），误删可恢复

> ⚠️ 默认数据库密码 `123456` 仅供开发使用，生产环境务必修改。

---

## 🛠️ 维护笔记

### 数据模型（精简后）

经过冗余代码清理后，实体精简为 **3 个**：
- `AdminUser`（用户）
- `Country`（国家，含人口、GDP、风险评分）
- `NewsItem`（新闻，含分类、严重度、来源、摘要）

国家→大洲的归属关系通过 `util/ContinentInference` 工具类静态推断（替代原 `Continent` 实体 + `CountryAlias` 实体 + `/api/countries/resolve` 端点）。

### 已知限制

- **GDELT（主聚合层）**：免费无 key，但限流按**出口 IP** 计（官方 1 次/5 秒，实际更敏感），且封锁期内再请求会**重置封锁时钟**——因此命中 429 立即熔断不重试，且熔断时长随连续 429 递增（30min→2h→6h），否则固定节奏的探测会让服务端封锁永远不过期；响应无摘要；`sourcecountry` 偶有媒体转驻地标注偏差
- **rss2json.com**（第三通道）：免费额度对突发请求返回 **429**，采集已做退避（90 秒重试一次 → 冷却 10 分钟）与**国家源游标轮转**。彻底解除需配置 `RSS2JSON_API_KEY`。媒体源（NPR/France24/Sky/CBS/LA Times/Anadolu）全部直连，不受代理限流影响。
- **摘要覆盖不完整**：只有媒体源能提供真实摘要，GDELT/Google News 通道的 `summary` 为空，因此详情页摘要的覆盖率随媒体源占比增长（TextRank 事件级摘要只在多条真实摘要齐备时生效）
- **向量模型**：`models/all-MiniLM-L6-v2/` 需手动下载（见「新闻数据采集与处理」）；缺失时分类退回关键词、聚类退回词面，功能不中断但效果降级
- **数据累积**：关联图（`/api/news/correlations`）需要至少 2 个国家在多个日期共同出现，新闻量 < 100 时通常为空
- **Remember-Me**：当前为内存存储（`InMemoryTokenRepositoryImpl`），重启容器会失效；生产建议改用 JDBC 持久化

---

## 📄 许可

本项目为学习/个人作品，视觉设计参考《明日方舟》官方官网风格，版权归鹰角网络所有。新闻数据来源于 Google News（公开 RSS）。