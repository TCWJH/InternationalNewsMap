# International News Map · PRTS 全球新闻地图

> 一个仿 fz.wiki 终端视觉风格的国际新闻可视化系统。基于 **Spring Boot 3 + React 19 + TypeScript + MySQL + ECharts** 构建，在交互式世界地图上实时呈现全球热点新闻、风险评级与数据分析。

![tech](https://img.shields.io/badge/Java-17-orange) ![tech](https://img.shields.io/badge/Spring%20Boot-3.4.5-green) ![tech](https://img.shields.io/badge/MySQL-8.0-blue) ![tech](https://img.shields.io/badge/React-19-61DAFB) ![tech](https://img.shields.io/badge/TypeScript-6.0-3178C6) ![tech](https://img.shields.io/badge/ECharts-6.1-red)

---

## ✨ 项目简介

本项目将国际新闻数据以 fz.wiki 终端美学呈现：

- **世界地图情报中枢** — 自由缩放拖拽（roam）+ 键盘平移（WASD/方向键，可在偏好设置切换），按缩放比例逐层显示：WORLD层级悬浮国家弹**大洲情报框**（大洲主色边框+整洲高亮描边），点击打开该大洲全部新闻；放大层级悬浮弹国家情报框、点击直达国家新闻面板；LOD三档：世界视角看大洲英文标识 → 大洲视角浮现国家名与国家筹码条 → 国家视角全量标注
- **偏好设置** — 顶栏齿轮打开设置覆盖层（fz偏好设置风格）：界面语言（中文/English，i18n覆盖顶栏/侧栏/地图HUD）、深浅主题切换、快捷键分区（地图移动/缩放方式）、随笔存储分区；设置作为全屏覆盖层叠加显示，打开时不再关闭其它面板，关闭后原界面原样恢复；仅存当前浏览器
- **随笔** — 终端功能组内置本地笔记本：文档列表按创建日期分组（今天/昨天/日期），写作弹窗为全局独立层——边浏览新闻边记录，切换面板/打开新闻详情时弹窗保持开启，可拖拽缩放，Ctrl+S保存，存储位置与一键清理在偏好设置内管理
- **事件语义聚合** — 词面 + 语义向量双通道增量聚类，同一事件的多国报道自动聚合为事件卡片；事件内部分节展示主题小节；跨事件对齐输出合并审查建议
- **全球聚合流** — 推断不出归属国的新闻统一归入 GLOBAL 虚拟国家展示；独立上游 Yonhap / AllAfrica / GDELT world 流补充全球覆盖
- **风险热力图** — 根据新闻频次与严重度自动渲染各国风险等级
- **实时数据流** — RSS 自动采集 + SSE 推送，无需手动刷新
- **采集健康度** — 每轮采集三通道新增量落库 `fetch_round` 表，管理端堆叠柱状图呈现近 7/14 日采集趋势
- **数据分析面板** — KPI 读数条 + 编号档案卡（标签分布/严重度/热门国家/大洲，fz 档案卡风格）、趋势折线、国家关联力导向图
- **收藏云同步** — 登录用户收藏走后端 `/api/bookmarks`（按用户隔离），未登录降级本地；未登录点击收藏引导登录
- **每日简报 / 周报** — 事件打分排序 + TextRank/LLM 摘要 + 周度环比综述，预生成快照
- **历史回放** — 滑动时间轴查看任意日期的全球新闻快照
- **后台管理** — 新闻 CRUD + 配图上传、用户管理、聚类质检、采集健康度、角色权限控制
- **登录体验** — 实时校验用户名/邮箱/手机号唯一性、图形验证码、"记住我"7天免登

---

## 🎨 视觉设计

整体采用 **fz.wiki 终端硬边风格**，支持**暗色 / 亮色双主题**一键切换（顶栏 ☾/☀ 按钮，持久化到 localStorage）：

| 设计元素 | 实现 |
|---------|------|
| 配色体系 | 暗色：深黑纸面 + 实心黄 `#f2cc00` 强调；亮色：纸白 `#ececea` + 暗金 `#a68500` |
| 直角硬边 | 全站无圆角（--radius 0/2/3/4/6），面板直角硬边 + 1px 边框 |
| 标签系统 | 分类/严重度标签：专属色 + `color-mix` 派生同色底/边框 + 实心方块标记 |
| 等高线装饰 | 激活态背景叠加等高线纹理（`deco/contour-lines.png`）+ 滑入动画 |
| mono 编号 | `NEWS-0001` 档案编号、`// SOURCE` 字段标头、mono 大写代号 |
| 等宽字体 | JetBrains Mono（技术标签/编号）+ Noto Sans SC（中文正文） |
| 主题机制 | `themeStore`（zustand + localStorage `newsmap_theme`）+ `data-theme` 属性 + `chartTheme()` 令牌（四组 ECharts 图表与地图配色随主题重建） |

CSS 变量统一定义在 `frontend/src/styles/theme.css`（含 `[data-theme='light']` 全套覆盖），便于全局换肤。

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
- **React 19** + **TypeScript 6.0** — UI 框架与类型系统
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
| `BookmarkController.java` | 收藏云同步 API：列表/切换/取消（按当前登录用户隔离） |
| `ClusterAuditController.java` | 聚类质检 API：随机抽样活跃事件并列出归并得分（需 ADMIN） |
| `CrossEventAlignmentController.java` | 跨事件对齐 API：跨国家流相似事件的合并审查建议（需 ADMIN） |
| `FetchHealthController.java` | 采集健康度 API：实时状态 + 历史趋势（需 ADMIN） |

**服务层 (`service/`)**
| 文件 | 作用 |
|------|------|
| `NewsFetchService.java` | 采集编排入口（`@Scheduled` 30 分钟一轮）：三通道按优先级调度 + 国家轮转游标；HTTP/熔断/代理降级拆至 `HttpFetchChannel`，GDELT 节流与 429 递增熔断拆至 `GdeltChannel`，分类/判级/落库拆至 `NewsItemProcessor`，静态 feed 配置拆至 `FetchFeedConfig`，文本清洗工具拆至 `RssTextUtil` |
| `EventClusterService.java` | 事件聚类（TDT 规则法）：加权 overlap 相似度、事件链维护、陈旧关闭 |
| `EventSectionizer.java` | 事件内部分节：事件成员增大后按语义阈值二次增量聚类，划分主题小节 |
| `CrossEventAlignmentService.java` | 跨事件对齐：不同国家流的相似事件按强阈值输出合并审查建议（不自动合并） |
| `EmbeddingService.java` | 语义向量：ONNX Runtime 本地推理 all-MiniLM-L6-v2（384 维），分类与聚类共用 |
| `EmbeddingKnnClassifier.java` | kNN 向量分类兜底：存量已分类样本近邻投票，命中才改判 GENERAL |
| `TextRankService.java` | TextRank 抽句（纯 Java PageRank）：多条真实摘要生成事件级摘要 |
| `LLMService.java` | LLM 接入（OpenAI 兼容协议，默认 glm-4.5-flash 免费档）：分类兜底 / 头条摘要 / 周报综述，失败熔断与每日配额 |
| `FetchHealthService.java` | 采集健康度：各源成败实时上报、每轮快照落库 `fetch_round` 表 |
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
| `entity/FetchRound.java` | 采集轮次快照：三通道新增量、国家通道成败计数、GDELT 熔断标记（14 天过期清理） |
| `entity/UserFollow.java` | 关注订阅：username + type(COUNTRY/TAG/EVENT) + targetValue 唯一 |
| `entity/UserBookmark.java` | 收藏云同步：username + newsId 唯一，收藏时间 |
| `entity/Country.java` | 国家实体：代码、名称、人口、GDP、风险评分 |
| `entity/AdminUser.java` | 用户实体：用户名、密码（BCrypt）、邮箱、手机、角色 |
| `repository/` | Spring Data JPA 接口，自动生成 CRUD 方法 |
| `dto/` | 数据传输对象，定义 API 请求/响应结构 |

**工具类 (`util/`)**
| 文件 | 作用 |
|------|------|
| `ContinentInference.java` | 国家→大洲归属推断工具，通过 ISO 代码映射到所属大洲 |
| `CountryInference.java` | 媒体源新闻国家归属推断：标题/摘要别名评分 + "国家名:" 标题前缀优先匹配，判定失败落 GLOBAL |
| `EntityAnchorExtractor.java` | 实体锚点抽取：人名/机构等专名，供跨事件对齐加分排序 |
| `SubjectCountryResolver.java` | 主体国判定：区分新闻"报道对象国"与"记录国"，收紧跨事件对齐的跳过条件 |
| `TagCompatibility.java` | 标签兼容性矩阵：聚类候选的标签冲突排除（如 SPORTS vs JUSTICE） |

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
| `AdminPage.tsx` | 后台管理页面外壳：Tab 切换 + 权限门卫（需 ADMIN 角色），实现在 `pages/admin/` 下五个子组件（NewsAdminTab/UsersAdminTab/ClusterAuditTab/FetchHealthTab/AlignmentTab） |
| `ProfilePage.tsx` | 用户个人资料页面：修改信息、修改密码（需登录） |

**组件 (`components/`)**

| 目录 | 文件 | 作用 |
|------|------|------|
| `layout/` | `Header.tsx` | 顶部导航栏（56px）：品牌区、大搜索框（`/` 快捷键角标）、图标组（全球流/回放/简报/关注与收藏☆/主题切换）、时钟、齿轮设置入口、实心黄登录按钮 |
| | `Sidebar.tsx` | 侧边栏：三分组（新闻分类=报纸/区域视角=罗盘/终端功能=手机 主图标徽章）+ 大洲代表字条目（亚/欧/北美/南美/非/洋/南极）+ COLLAPSE 折叠（收起后主徽章与条目细线副图标层级分明） |
| | `SettingsOverlay.tsx` | 偏好设置覆盖层（fz偏好设置风格）：语言（中文/English）+ 主题（深/浅）切换 + 快捷键分区（地图移动WASD/方向键、缩放滚轮/加减键）+ 随笔存储分区（占用统计/位置详情/一键清理）；全屏覆盖层叠加显示，关闭其它面板状态原样保留 |
| | `BottomTicker.tsx` | 底部新闻滚动条：纯黑底 + 闪烁黄方块LIVE标识 + `//` 分隔 + hover暂停；**只滚动最近50条**（按发布时间降序，性能关键——全量渲染5500+条会拖垮整站）；点击新闻**国家级聚焦**（按国家面积自适应缩放倍率，无中心坐标时降级大洲预设视角） |
| | `AppLayout.tsx` | 应用布局容器：整合 Header + 主内容区 + BottomTicker |
| `map/` | `WorldMap.tsx` | ECharts世界地图核心组件：roam自由缩放拖拽+自定义边界拖拽（rAF合帧）、键盘平移（WASD/方向键）、LOD三档逐层显示（WORLD/CONTINENT/COUNTRY）、hover情报框跟随鼠标（WORLD层级=大洲情报框+整洲高亮描边，放大层级=国家情报框）、点击直达新闻面板（无滑动动画）、大洲筹码条、左上角层级指示器、模式图例 |
| `news/` | `NewsPanel.tsx` | 新闻列表面板：按国家分组展示新闻，支持只看未读/只看收藏过滤 |
| | `NewsDetail.tsx` | 新闻详情档案卡：NEWS-编号、SUMMARY 区块、SOURCE 字段、READ 戳、相关新闻、←→ 队列导航 |
| | `NewsItemCard.tsx` | 单条新闻卡片：分类/严重度标签、时间、标题、收藏（未登录引导登录） |
| | `CountryDetailCard.tsx` | 国家详情卡片：风险评分、新闻数量 |
| `overview/` | `OverviewPanel.tsx` | 分类/区域新闻总览覆盖层：分类切换、统计条、已读灰显 + READ 戳、←→ 队列导航 |
| `library/` | `LibraryPanel.tsx` | 关注与收藏合并面板（ovl 覆面骨架）：标题栏带两枚标签「关注频道 / 收藏新闻」，`uiStore.libraryTab` 决定当前页；侧栏入口定位关注、顶栏 ☆ 定位收藏 |
| | `BookmarksView.tsx` | 收藏新闻视图：**未登录先登录门禁**（档案柜需登录，登录后可跨设备云同步）；分类轨道、关键词筛选、勾选批量取消、CSV/JSON 导出；收藏早于 7 天时间窗的条目按 id 回查补齐 |
| | `FollowsView.tsx` | 关注频道视图：订阅列表（国家/主题/事件）、未读进展数、查看动态直达、取消关注、登录引导 |
| `analytics/` | `AnalyticsPanel.tsx` | 数据分析面板容器：统计概览、趋势、关联图 |
| | `OverviewTab.tsx` | 统计概览：KPI 读数条 + 四张编号档案卡（标签/严重度/热门国家/大洲，配色对齐全站色板） |
| | `TrendTab.tsx` | 趋势图表：按日期+标签聚合的折线图 |
| | `CorrelationTab.tsx` | 关联图表：国家间新闻共现力导向图 |
| `events/` | `EventTreePanel.tsx` | 事件脉络面板：活跃事件列表 + 可展开报道树 + 天数筛选 |
| `notes/` | `NotesPanel.tsx` | 随笔面板：**覆面图布局**（ovl 统一骨架，与简报/收藏中心一致）——本地文档列表（按创建日期分组：今天/昨天/日期头，组内新→旧）、标题/摘要/更新时间/字数、二次确认删除 |
| | `NoteEditor.tsx` | 随笔写作弹窗：**全局独立层**（挂载于App根级，z-index高于一切覆盖层）——切换面板/打开新闻详情时保持开启，可边浏览新闻边记录；可拖拽（标题栏）+ 可缩放（右下角手柄，置于包裹层避免被切角裁掉点击区）、Ctrl+S/保存按钮保存后自动关闭、Esc只关弹窗、每次打开全新输入态（seq重挂载防草稿残留） |
| `briefing/` | `BriefingPanel.tsx` | 每日简报页：数字概览、信号、Top 8 看点、主题速览、区域热度、日期切换 |
| `weekly/` | `WeeklyPanel.tsx` | 每周简报页：环比概览、7 天趋势、主题分布、Top 事件、区域热度对照 |
| `playback/` | `PlaybackControls.tsx` | 历史回放控制器：时间轴滑动、日期选择、日/周粒度切换 |
| `auth/` | `LoginOverlay.tsx` | 登录弹窗：用户名/密码登录、免密登录、注册 |
| | `UserDropdown.tsx` | 用户下拉菜单：个人资料、后台管理、退出登录 |
| `common/` | `LoadingScreen.tsx` | 启动加载动画：等高线背景 CSS 关键帧 blur 渐显 + 寰宇志 Logo + 黄色进度条；开屏期间主界面懒加载不挂载 |
| | `Toast.tsx` | 全局轻提示：右下角 mono 黄框播报（收藏/订阅/登录登出等操作反馈），3s 自动消失 |
| | `SearchOverlay.tsx` | 搜索弹窗：全局关键词搜索 + 命中词 mark 高亮 + 分类/国家二次过滤 |

**状态管理 (`stores/`)**
| 文件 | 作用 |
|------|------|
| `authStore.ts` | 认证状态：登录状态、用户信息、CSRF Token、登录/登出/注册方法 |
| `mapStore.ts` | 地图状态：视图模式（全球/大洲）、选中国家、风险地图数据、图层数据 |
| `newsStore.ts` | 新闻状态：标签过滤、严重度过滤、收藏（登录态走云端 API + 本地降级合并）、搜索关键词、回放日期 |
| `readStore.ts` | 已读状态：localStorage 持久化、未读计数、批量标记、容量淘汰 |
| `themeStore.ts` | 主题状态：暗色/亮色切换、localStorage 持久化（`newsmap_theme`）、`chartTheme()` 图表配色令牌 |
| `settingsStore.ts` | 偏好设置：界面语言（中/英）、localStorage 持久化（`newsmap_lang`），仅存当前浏览器 |
| `notesStore.ts` | 随笔存储：文档CRUD、localStorage持久化（`newsmap_notes.v1`）、占用估算、按UA推断物理目录说明；`useNotesEditorStore`管理全局写作弹窗开关与seq |
| `toastStore.ts` | 轻提示状态：消息队列、自动消失计时 |
| `uiStore.ts` | UI 状态：面板开关（互斥）、分析标签页、新闻详情导航队列（newsQueue）、Esc 分层关闭优先级 |

**数据获取 (`hooks/`)**
| 文件 | 作用 |
|------|------|
| `useNewsData.ts` | 新闻数据 hook：获取新闻列表、统计、趋势、搜索结果 |
| `useBriefing.ts` | 每日简报 hook：简报内容 + 可选日期列表 |
| `useFollows.ts` | 关注订阅 hook：订阅列表 + 增删/已读 mutations（未登录不启用） |
| `useWeekly.ts` | 周报 hook：周报内容 + 可选周期列表 |
| `useCountryData.ts` | 国家数据 hook：获取风险地图、图层数据 |
| `useAdminData.ts` | 后台数据 hook：获取用户列表、新闻管理数据 |
| `useECharts.ts` | ECharts 初始化 hook：创建图表实例、响应式更新、暴露 `window.__inmChart` 调试钩子 |
| `useFocusTrap.ts` | 焦点陷阱 hook：弹窗内 Tab/Shift+Tab 循环拦截 |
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
| `bookmarks.ts` | 收藏 API：云端收藏列表/切换/取消（独立 axios client + CSRF 拦截器） |
| `admin.ts` | 后台 API：用户管理、新闻管理、聚类质检、跨事件对齐建议、采集健康度趋势 |
| `upload.ts` | 上传 API：图片上传 |

**数据与工具 (`data/`, `utils/`)**
| 文件 | 作用 |
|------|------|
| `continents.ts` | 大洲配置：名称、中心坐标、缩放级别 |
| `tagLabels.ts` | 分类中英文标签共享映射：`TAG_LABELS`（完整名）与 `TAG_LABELS_SHORT`（短名），全站唯一定义 |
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

1. **GeoJSON 加载**（`WorldMap.tsx`）：依次尝试从本地静态资源 `/data/world.json`、阿里云 CDN、jsDelivr CDN 加载世界地图 GeoJSON 数据
2. **缩放 + 平移（三种方式）**：滚轮缩放（1x~8x）走 `roam: 'scale'`；平移为自定义边界拖拽——容器内任意位置（含海域）按下即可拖动，window级监听使指针移出画布后拖拽不中断，视角中心钳制在经纬度边界（lon ±180 / lat ±85）内；键盘平移（默认WASD，可切方向键）按住30ms步进平滑移动；监听 `georoam` 事件读取zoom/center，驱动LOD层级切换与筹码条跟随。**性能关键**：拖拽setOption经requestAnimationFrame合帧（每帧最多一次）、键盘平移缓存每像素经纬度增量、`chartTheme()`返回值必须useMemo稳定引用（否则任何情报框setState都会全量重渲染整张地图）、拖拽期间抑制悬浮情报框更新
3. **LOD 三档逐层显示**（按缩放比例自动切换，透明度渐变过渡）：
   - **WORLD**（zoom<2.0）：大洲名标签（英文大写，如ASIA/EUROPE）+ 有新闻国家热力着色
   - **CONTINENT**（2.0~3.5）：大洲标签淡出，有新闻国家浮现名称；底部浮出**国家筹码条**（当前大洲内有新闻国家按条数降序top16，点筹码直达新闻）
   - **COUNTRY**（≥3.5）：所有国家名称全量显示
4. **hover情报框跟随鼠标**（分层级）：
   - **WORLD层级**：悬浮国家弹出**大洲情报框**——大洲英文名/中文名/覆盖国家数/新闻总量，边框与标题用大洲主色（亚洲金/欧洲橙/非洲绿/北美棕/南美红/大洋洲天蓝），同时整洲国家统一高亮描边形成"大洲边界"视觉
   - **放大层级**：国家情报框（国家名/中文名/新闻数/模式数值）跟随鼠标像素位置，靠近右/下边缘自动翻转避免溢出；数据仅在跨越国家时更新；层级回落到WORLD时自动清除残留
5. **国家直选（无动画）**：WORLD层级单击国家=选中所属大洲并打开该大洲全部新闻面板；放大层级单击国家=直接选中国家打开新闻面板（原600ms滑动动画因卡顿已删除，更新动画压至200ms）
6. **缩放视角保持**：用户手动缩放/拖拽的视角记录在 ref 中，数据刷新 re-setOption 时不打回预设视角
7. **风险评分计算**（`CountryService.java`）：根据新闻数量和严重度计算每个国家的风险评分
8. **热力图渲染**：根据风险评分/新闻密度/人口/GDP 动态计算颜色，配色随主题（`chartTheme()` 令牌）

**交互逻辑：**
- 滚轮缩放（默认）或加减键（可在设置切换）/ 边界拖拽平移 / WASD或方向键平移 → 自由浏览，LOD逐层展开
- WORLD层级：hover国家 → 大洲情报框+整洲高亮；点击 → 打开该大洲全部新闻（未覆盖国家按坐标就近归属大洲，保证点击总有响应）
- 放大层级：hover国家 → 国家情报框预览；单击 → 直接选中并打开新闻面板（1步，无动画）
- 点击筹码条国家 → 直达该国新闻（小国难点中的可靠入口）
- 点击地图空白 → 不自动返回全局视图（纯自由浏览）
- 左上角层级指示器WORLD/CONTINENT/COUNTRY + RESET一键回全球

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
- NPR World / France24 / Sky News / CBS / LA Times / Anadolu / Yonhap（韩联社）/ AllAfrica 八个源，**均可直连**，不依赖代理
- 这些源的 `description` 是**真实正文首段**，清洗后写入 `news_item.summary`（>1000 字截断），用于详情页展示、简报摘要与聚类词元
- 全球新闻需要判断归属国：`CountryInference` **先看标题**（含 "Kenya:" 式标题前缀优先匹配，标题里的国名才是主角），标题无国名才退到摘要；判定不出且不在 21 国表内的（肯尼亚/坦桑尼亚等）落 GLOBAL 虚拟国家
- 泛读测试过的源（BBC/Guardian/半岛/NYT/DW/Al Jazeera 等）在本机不可达，未纳入

**② GDELT 主聚合层（21 个国家覆盖兜底）**
1. `GET api.gdeltproject.org/api/v2/doc/doc?query=sourcelang:eng sourcecountry:{FIPS}&mode=artlist&timespan=1d`，免费无 key，`sourcecountry` 直接标注归属国（跳过标题推断）；另有 **world 世界流**（不加国家过滤），推断失败的条目经 `CountryInference` 兜底后落入 GLOBAL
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

**统计概览**（`OverviewTab.tsx`，fz 档案卡风格）：
- **KPI 读数条**：活跃条目 / 危急 / 警告 / 稳定 / 覆盖大洲 / 头号国家，mono 大数字 + 左侧指标色条 + 等高线装饰
- **四张编号档案卡**（01 标签分布 / 02 严重度 / 03 热门国家 / 04 大洲分布）：直角切角卡体、`//` mono 编号标题、英文戳、hover 等高线纹理
- 图表配色与全站一致：标签色对齐 `--tag-*` 色板、严重度随主题（暗色青/亮色墨绿）、大洲色与地图一致；标签环形图中心显示 TOTAL 读数；热门国家榜首高亮黄

**趋势分析**（`TrendTab.tsx`）：
- 按日期+标签聚合的折线图，支持按国家筛选，默认最近7天
- **重点分类渐变强调**：按7日总量取前5大类加粗平滑曲线+渐变面积填充，其余分类弱化为背景细线不再互相干扰；scroll图例（roundRect紧凑样式）、虚线分隔线、头部"重点：…"提示

**关联分析**（`CorrelationTab.tsx`）：
- 力导向图展示国家间新闻共现关系，计算同一日期出现≥2次的国家对
- **节点按连接度分级放大**（枢纽国最大，带大洲色光晕），边按源国家大洲着色、粗细随共现新闻数变化
- 顶部终端风统计栏（`// 国家N · 关联N · 共现N条`）+ 大洲颜色图例；力导向参数防节点裁切

### 6. 历史回放

**实现逻辑**（`PlaybackControls.tsx` + `useNewsData.ts`）：

1. 用户通过时间轴选择日期，支持**按日 / 按周**两种粒度（按周=步长 7 天，展示该周结束时的累积快照，后端无需配合）
2. 调用 `/api/news/history?date=YYYY-MM-DD` 获取该日期之前的所有活跃新闻
3. 前端切换到历史数据模式：地图、侧栏、底栏、总览**和右侧新闻面板统一读取同一份历史快照**——`useCountryNews` 在回放态从 `useAllNews` 的历史数据按国家/标签/严重度派生（复用相同 queryKey，不额外发请求），避免"地图是历史、列表是实时"的数据不一致
4. 关闭回放后恢复实时数据（退出路径统一由 `togglePlayback` 清除 `playbackDate`）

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
3. 搜索结果按匹配度排序，显示标题、国家、标签、时间，**命中词 mark 高亮**
4. 支持**二次过滤**：结果内按分类/国家下拉再筛（`// FILTER`）
5. 点击结果打开新闻详情

**键盘快捷键**（`App.tsx` 全局监听 + `WorldMap.tsx` 地图监听）：

| 按键 | 行为 |
|------|------|
| `W/A/S/D`（默认，可切方向键） | 平移地图（按住30ms步进平滑移动，输入框聚焦时不响应） |
| `+` / `-`（需在设置将缩放切为"加减键"） | 缩放地图（步进0.3，范围1x~8x；默认缩放为鼠标滚轮） |
| `/` 或 `Ctrl+K` | 打开全局搜索 |
| `Esc` | 分层关闭最顶层浮层（优先级：登录 > 搜索 > 新闻详情 > 总览 > 面板），只关一层不误伤 |
| `←` / `→` | 新闻详情内按当前来源列表顺序切换上一篇/下一篇（导航队列） |

快捷键偏好（地图移动WASD/方向键、缩放滚轮/加减键）在偏好设置「快捷键」分区切换，持久化localStorage（`newsmap_shortcuts`）。

### 9. 收藏功能（云同步）

**实现逻辑**（`newsStore.ts` + `BookmarkController.java` + `user_bookmark` 表）：

1. 用户点击新闻卡片/详情页的收藏按钮（星标）
2. **未登录**：点击即引导登录（打开登录弹窗），本地收藏仅作降级浏览
3. **已登录**：`toggleBookmark(id)` 调用 `/api/bookmarks`（POST 切换 / DELETE 取消），后端按当前用户隔离存储
4. 登录后 `syncBookmarksFromCloud()` 拉取云端收藏并与本地合并
5. API 失败时自动降级本地 localStorage（`news_bookmarks`），恢复后可用"只看收藏"过滤
6. 顶栏 ☆ 图标（带条数角标）打开**关注与收藏**合并面板并直接落在「收藏新闻」标签页；新闻面板另支持"只看收藏"过滤模式

**收藏新闻视图**（`components/library/BookmarksView.tsx`，随 `LibraryPanel` 走 lazy chunk）：

- **未登录先门禁**：正文区换成"收藏档案柜需要登录 / 登录后即可收藏新闻并跨设备云同步"的入口，点「登录 →」开登录弹窗；不再有"仅本地收藏"的降级浏览
- 分类轨道（全部 + 出现过的分类，带各自条数）+ 标题/国家代号关键词筛选
- 按分类分组展示（fz 档案柜风格），行内显示分类/严重度/国家/时间，点击标题直达新闻详情
- **超出 7 天时间窗的收藏按 id 回查**：首页只下发近 7 天，`useNewsByIds` 把 `bookmarkedIds` 里不在窗口内的 id 批量补回，避免"收藏过几天自己消失"
- 勾选后批量取消：`newsStore.removeBookmarks(ids)` 一次本地写入 + 一次 toast，云端逐条删除并汇总失败提示
- 导出当前筛选结果：CSV（UTF-8 BOM，Excel 中文不乱码）或 JSON，文件名带日期
- 与其余覆盖层互斥，Esc 分层关闭优先级链已纳入；标签页切换时视图整体卸载，勾选状态自然重置

### 10. 加载动画

**启动序列**（`LoadingScreen.tsx`）：

1. 等高线背景随加载进度 blur 渐显（8→0px）+ 寰宇志 Logo 白字 + 黄色进度条
2. 进度条完成后短暂停留即淡出（0.6s）并自动卸载
3. 支持手动跳过

**流畅度设计**（曾出现"开屏卡顿/进度条冻结后突跳"，已修复）：

1. **blur 走 CSS 关键帧动画**：背景模糊度由 `@keyframes bgFocus` 在 GPU 合成层完成，不再随每帧进度在 JS 里重算 `filter`（配合 `will-change` 会导致全屏重合成抢占主线程）
2. **主界面延迟挂载**：开屏期间 `DashboardPage` 不渲染且改为 lazy chunk， echarts（~648KB）与地图初始化不占用开屏动画的主线程——这是进度条冻结/突跳的真正根因；开屏结束后再加载主界面
3. **离场时序对齐**：淡出动画（0.6s）与组件 `hide()` 时机一致，避免淡出没播完就硬切卸载


### 11. 事件脉络（词面规则 + 向量语义双通道聚类）

**实现逻辑**（`EventClusterService.java`）：

1. 同一国家 + 14 天时间窗内的新闻作为归并候选（最多 120 条）；标签冲突（如 SPORTS vs JUSTICE）直接排除，GENERAL 不参与排除
2. 词元提取（**带权重**）：标题实词 2.0、数字 2.0、引号内专名 2.5、中文二元组 1.0；摘要**只取专有名词与数字**（1.5）——摘要里的套话会把同题材新闻拉成一团，所以不进词元
3. 国家名与派生词（Russian/Japanese/australia's…）全部剔除，否则"澳大利亚的天气"会因共享 australian 并进"澳大利亚的世界杯"（实测最主要的误并来源）；通用新闻词（live/update/breaking/strategy/unveil…）进停用表
4. **词面通道**：加权 overlap 系数（交集权重 / 较小一侧总权重）≥ 0.30（同标签 +0.04）判定为同一事件；至少共享 2 个词元。用 overlap 而不是 Jaccard：标题只有 8~12 个词，Jaccard 的分母会随事件词元累积不断膨胀，导致"标题 vs 事件"天然打不满分（这是改造前 92% 事件只有一条报道的根因）
5. **向量通道**（模型可用时）：新闻向量与事件语义中心的余弦相似度融合进词面分（`fuse`）——余弦 ≥0.82 直接并入（完全改写也能聚上）；0.72~0.82 需词面沾边（≥0.08）防"同题材不同事件"；词面通道行为完全不变。事件语义中心 = 成员向量的**运行均值**，随报道演进
6. 命中则挂到已有事件下，否则新建事件；事件关键词随报道合并（上限 40 个）
7. 每日 3:30 自动关闭 14 天无新报道的事件（ACTIVE → CLOSED）
8. 前端 `EventTreePanel` 以**时间线**展示：全部报道（含起点，标「起点」徽标）按时间升序排列，节点带来源国标记与单行摘要——同一事件的多国报道演化一目了然；大事件再按 `EventSectionizer` 的主题小节分组渲染（单条离群报道进「收容节」）
9. **聚类质检**：管理面板「聚类质检」标签页随机抽 8 个活跃事件（`GET /api/admin/cluster/audit`），列出成员标题与归并得分
10. **跨事件对齐**（`CrossEventAlignmentService.java`）：不同国家流的相似事件按 0.78 强对齐阈值 + 实体锚点加分（`ANCHOR_BONUS=0.02`，只影响排序）输出合并审查建议（`GET /api/admin/alignment/suggestions`），**不自动合并**——对齐判错只多一条建议，自动合并判错会不可逆地污染统计与简报
11. **阈值标定**：`scripts/dev/cluster_tune.py` 用库里真实标题在内存里重放聚类（词面通道），改参数前先在这里试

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

### 13. 关注与收藏（关注频道）

**实现逻辑**（`FollowService.java` + `user_follow` 表）：关注国家 / 主题 / 事件，有新报道时提示。前端与收藏共用一个覆盖层，此节讲其中「关注频道」标签页。

1. 一张表覆盖三种类型：`targetValue` 统一存字符串——COUNTRY 存国家代码（USA）、TAG 存标签名（DEFENSE）、EVENT 存事件 id
2. 「新进展」判定：`publishedAt > lastSeenAt` 的活跃报道数，**实时查询不冗余存储**；lastSeenAt 在查看动态时推进
3. 目标存在性校验（国家代码/十类主题标签/事件 id），重复订阅幂等，每人上限 30 条
4. 未读报道 id 一并返回（新→旧最多 20 条），点「查看动态」批量记入本地已读
5. 全部接口需登录；未认证 AJAX 由 Security 入口点返回 401 JSON
6. 入口：新闻面板顶部「☆ 关注」（选中国家优先，其次当前主题）、事件脉络每行星标、分类/区域总览头部「☆ 关注此类」、侧栏「关注与收藏」入口定位到本标签页

### 14. 每周简报

**实现逻辑**（`WeeklyService.java` + `weekly_briefing` 表）：回答「这周世界上发生了什么」。

1. 报告周期固定周一~周日；默认展示「最新数据所在周」，可切换历史周期
2. 复用每日简报的聚合查询：报道数/事件数/新起事件数/危急数/国家数 + **上周环比**
3. 内容：数字概览（含环比）、**LLM 综述**（`narrative`，见第 15 节；未配置 LLM 时此区块不显示）、一句话信号、7 天趋势条形图、主题分布、Top 10 事件（跨度天数）、区域热度 Top 10（含上周对照）
4. 快照语义与简报一致：周期结束后冻结；进行中的周期每 60 分钟刷新；每周一 08:00 预生成上周完整报告
5. 空周期返回 empty 而不落库，避免污染周期列表

### 15. LLM 接入（免费 DeepSeek）

**实现逻辑**（`LLMService.java`）：OpenAI 兼容协议，默认接入智谱 BigModel 的**免费档** `glm-4.5-flash`（DeepSeek 官方 API 无免费档；硅基流动 2026 起免费模型也要求账户有余额）。端点/模型/key 全部由 `.env` 的 `LLM_BASE_URL` / `LLM_MODEL` / `LLM_API_KEY` 决定，换平台无需改代码；**未配置时所有落点自动降级回原模板逻辑，主流程零依赖**。
连续 3 次调用失败会自动熔断（常规 30 分钟、余额类 6 小时），成功一次即恢复。

三个落点（全部有每日配额上限 `llm.daily-cap`，默认 300 次）：

1. **GENERAL 语义分类兜底**（`NewsService.createNews`）：关键词表 → kNN 近邻投票 → LLM 三道漏斗。LLM 只在 kNN 未命中时调用，输出 JSON 分类并在 10 类白名单内校验，输出 GENERAL/无效/失败都保持原分类
2. **简报头条摘要升级**（`BriefingService.upgradeHighlightSummaries`）：先按原逻辑生成全量候选并排序，再对选中头条按分数顺序做 LLM 摘要升级（预算 10 条/次），低分事件不消耗预算
3. **周报叙述**（`WeeklyService.buildNarrative`）：统计数字 + Top 事件 → 2~3 段通讯社风格综述，前端在信号列表上方展示

工程细节：R1 蒸馏模型输出带 `<think>` 思考块，交付前统一剥离；JSON 解析容忍代码块围栏与说明文字；调用失败只记日志返回 null，永不阻断入库/生成主流程。

### 16. 采集健康度面板

**实现逻辑**（`FetchHealthService.java` + `FetchHealthController.java` + AdminPage「采集健康」标签页）：

- 实时明细为内存聚合（重启清零）：最近 **48 轮**（24h）采集明细、各源累计成功/失败、最近成功/失败时间与 HTTP 状态
- **每轮快照落库**：`fetch_round` 表记录三通道新增量（媒体源/GDELT/国家源）、国家通道成败计数、GDELT 熔断标记，14 天过期自动清理（落库失败不影响采集主流程）
- 每源成功/失败实时上报（`媒体·NPR World` / `国家·USA` / `GDELT`）
- 状态卡片：采集中/空闲、GDELT 熔断截止时间、rss2json 冷却截止时间、LLM 可用性与今日调用数
- 接口 `GET /api/admin/health/fetch`（实时，ADMIN）与 `GET /api/admin/health/fetch/history?days=N`（按日聚合历史趋势，内存聚合避免 JPQL 方言坑）
- 前端实时状态 30 秒自刷新；顶部堆叠柱状图呈现近 7/14 日三通道采集趋势（5 分钟自刷新）

### 17. 性能设计

实测定位（CDP CPU采样/长任务统计）后落地的关键优化，诊断脚本见 `frontend/scripts/diag-*.mjs`：

**底部滚动条（整站卡顿的最大来源，已修复）**
- LIVE新闻滚动条原将全部新闻（5500+条）×2循环复制≈1.1万DOM节点挂无限transform动画+`will-change`巨型合成层，整站布局/样式计算/合成被持续拖累
- 修复：按发布时间降序只取最近50条循环滚动；效果：CPU合成开销-84%，全页DOM约1400节点，空闲CPU基本归零

**地图平移（WorldMap）**
- `chartTheme(theme)`每次调用返回新对象→option useMemo依赖失效→任何情报框setState都全量setOption整张地图。**教训：返回新对象的函数作useMemo/effect依赖必须包useMemo稳定引用**
- 拖拽setOption经requestAnimationFrame合帧：只记录最新目标中心点，每渲染帧最多应用一次，帧末应用保证终点精确；中心未变（纯点击）跳过setOption避免干扰click事件
- 拖拽期间抑制悬浮情报框setState；注意不能在mousedown清除hoverContinent——regions重建会让图表在mousedown→click之间重渲染吞掉点击
- 键盘平移缓存每像素经纬度增量（zoom键失效重算），不再每30ms步进做3次convertFromPixel
- 大洲标签scatter（纯装饰silent）关闭更新动画；georoam处理rAF合帧

**开屏序列**
- blur背景走CSS关键帧（GPU合成）；DashboardPage在开屏结束前不渲染（echarts~648KB与地图初始化不占动画主线程）

**数据分析图表**
- 同类教训：TrendTab曾因`ct=chartTheme(theme)`引用不稳定导致effect死循环+图表空白，改useMemo修复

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
| GET | `/api/news?days=7&perCountry=30` | 首页新闻（按国家分组，**时间窗下发**：默认最近 7 天、每国 30 条） |
| GET | `/api/news/by-ids?ids=1,2,3` | 按 id 批量取新闻（收藏中心用，收藏可能早于时间窗） |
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
| GET | `/api/events/{id}` | 事件详情（含按时间升序的报道链与主题分节） |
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
| GET | `/api/admin/cluster/audit` | 聚类质检：随机抽样事件与归并得分 |
| GET | `/api/admin/alignment/suggestions` | 跨事件对齐：合并审查建议列表 |
| GET | `/api/admin/health/fetch` | 采集健康度实时状态 |
| GET | `/api/admin/health/fetch/history?days=N` | 采集健康度按日聚合历史 |

### 收藏云同步（需登录）

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| GET | `/api/bookmarks` | 当前用户收藏列表（新闻 id 集合） | 登录 |
| POST | `/api/bookmarks` | 切换收藏（已收藏则取消，未收藏则添加） | 登录 |
| DELETE | `/api/bookmarks/{newsId}` | 取消收藏指定新闻 | 登录 |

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

**vendor 拆包**（`vite.config.ts` 的 `manualChunks`）：echarts / react-vendor / vendor 各自独立 chunk 长期缓存，业务主包 `index-*.js` 仅 ~94KB（gzip ~29KB，早期与 echarts 混合时为 967KB/319KB）。业务迭代只重新下载业务 chunk，基础库不失效；面板与页面继续 lazy 加载。

### 测试

```bash
mvn test          # 运行后端单元测试
npm run smoke     # 前端全站冒烟（frontend/ 内执行，15 项：页面加载/地图/覆盖层/详情/Esc 分层/简报内容与渲染/搜索/收藏中心种子行与批量取消/LOD 缩放筹码条与复位/亮暗主题与地图配色；playwright-core + 系统 Edge）
```

**专项诊断脚本**（`frontend/scripts/diag-*.mjs`，`node scripts/diag-xxx.mjs` 直接运行）：
- `diag-today.mjs` — 15项综合功能诊断（侧栏/WASD/大洲情报框/大洲新闻面板/快捷键持久化/随笔全流程/英文模式抽查）
- `diag-pan-perf.mjs` / `diag-interact-perf.mjs` — 地图拖拽帧率与交互长任务测量
- `diag-site-perf.mjs` — CDP CPU采样定位整站热点（含动画枚举）
- `diag-notes-editor.mjs` / `diag-settings.mjs` / `diag-click-repro.mjs` — 随笔编辑器跨面板存活 / 设置面板状态保留 / 地图点击最小复现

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
- `RSS2JSON_API_KEY`（可选）— 解除 rss2json 免费额度限流
- `LLM_API_KEY` / `LLM_BASE_URL` / `LLM_MODEL`（可选）— 智谱 key（open.bigmodel.cn 注册即得，默认 `glm-4.5-flash` 免费档），启用摘要/分类/周报综述；不配置时自动模板降级
- `RSS2JSON_API_KEY`（可选）— rss2json key（rss2json.com 注册即得，免费档 1 万次/天），配置后代理通道不再受限流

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
- 21 个国家的基础信息（代码、名称、人口、GDP）+ `GLOBAL` 虚拟国家行（承接推断失败的全球流新闻，靠 code 判定、不加额外列）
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

### 数据模型

当前实体：
- `AdminUser`（用户）/ `Country`（国家，含人口、GDP、风险评分）/ `NewsItem`（新闻，含分类、严重度、来源、摘要、语义向量）
- `NewsEvent`（事件聚类）/ `DailyBriefing` + `WeeklyBriefing`（简报快照）/ `FetchRound`（采集轮次快照）
- `UserFollow`（关注订阅）/ `UserBookmark`（收藏云同步）

国家→大洲的归属关系通过 `util/ContinentInference` 工具类静态推断。

### 已知限制

- **GDELT（主聚合层）**：免费无 key，但限流按**出口 IP** 计（官方 1 次/5 秒，实际更敏感），且封锁期内再请求会**重置封锁时钟**——因此命中 429 立即熔断不重试，且熔断时长随连续 429 递增（30min→2h→6h），否则固定节奏的探测会让服务端封锁永远不过期；响应无摘要；`sourcecountry` 偶有媒体转驻地标注偏差
- **rss2json.com**（第三通道）：免费额度对突发请求返回 **429**，采集已做退避（90 秒重试一次 → 冷却 10 分钟）与**国家源游标轮转**。彻底解除需配置 `RSS2JSON_API_KEY`。媒体源（NPR/France24/Sky/CBS/LA Times/Anadolu/Yonhap/AllAfrica）全部直连，不受代理限流影响。
- **摘要覆盖不完整**：只有媒体源能提供真实摘要，GDELT/Google News 通道的 `summary` 为空，因此详情页摘要的覆盖率随媒体源占比增长（TextRank 事件级摘要只在多条真实摘要齐备时生效）
- **向量模型**：`models/all-MiniLM-L6-v2/` 需手动下载（见「新闻数据采集与处理」）；缺失时分类退回关键词、聚类退回词面，功能不中断但效果降级
- **数据累积**：关联图（`/api/news/correlations`）需要至少 2 个国家在多个日期共同出现，新闻量 < 100 时通常为空
- **Remember-Me**：当前为内存存储（`InMemoryTokenRepositoryImpl`），重启容器会失效；生产建议改用 JDBC 持久化

---

## 📄 许可

本项目为学习/个人作品，视觉设计参考 fz.wiki 终端风格。新闻数据来源于 Google News（公开 RSS）。
---

## 更新日志

### 2026-12-07 关注与收藏合并为一个面板 + 登录体验修复

- **面板合并**：`components/bookmarks/BookmarkCenter.tsx` 与 `components/follows/FollowsPanel.tsx` 退役，合并为 `components/library/`（`LibraryPanel` + `BookmarksView` + `FollowsView`）。`uiStore` 的 `isFollowsOpen` / `isBookmarkCenterOpen` 收敛为 `isLibraryOpen` + `libraryTab: 'follows' | 'bookmarks'`，`openLibrary(tab)` 为幂等操作（已打开时传 tab 只切标签页）。侧栏「关注与收藏」定位关注频道，顶栏 ☆ 定位收藏新闻；Esc 分层链少了一层。
- **收藏改为必须登录**：未登录时「收藏新闻」页显示"收藏档案柜需要登录 / 登录后即可收藏新闻并跨设备云同步"的入口，去掉原先"仅本地收藏，登录后自动云同步"的降级浏览；`newsStore` 的本地降级写入保留，仅用于 API 失败时兜底。
- **收藏按 id 回查**：首页改 7 天时间窗后，超窗收藏由 `useNewsByIds` 补齐（`BookmarksView` 内 `missingIds` 计算），避免收藏自己消失。
- **分类总览可一键订阅**：`OverviewPanel` 头部按分类浏览时出现「☆ 关注此类 / ✦ 已关注」，写 `TAG` 类型关注，已关注时点击跳到关注频道。
- **登录弹窗交互修复**：去掉"点击遮罩关闭"的 60px 死区判定（改为严格由 ✕ / Esc 关闭，杜绝误触关闭）；打开后焦点自动进入当前表单首个输入框，回车由表单 `onSubmit` 处理，焦点不在表单内时 `requestSubmit()` 兜底（保留 `required`/`minLength` 原生校验）；关闭按钮由 `<span onClick>` 改为带 `aria-label` 的 `<button type="button">`。
- **回归**：tsc/lint/build 0 错误；`index-*.js` 70.24kB（gzip 23.17kB）。

### 2026-12-07 首页改时间窗下发 + SSE 由逐条改轮末汇总

- **问题**：`GET /api/news` 返回整表（news 只增不减，README 自己的记录里底栏曾 5500+ 条），而地图/侧栏/底栏/新闻面板共 9 处共用这一份数据；采集每入库一条就 SSE 推一次 `created:id`，一轮 26 条即触发 26 次全量重拉；`useSSE` 还每 5 分钟无条件全量重拉一次。
- **后端**：`GET /api/news` 新增 `days`（默认 7，clamp 1~365）与 `perCountry`（默认 30，clamp 1~200）；`NewsItemRepository` 新增 `findActiveSince` / `findRecentByCountry`；窗口内无新闻的国家回补最近 3 条，避免地图上整块国家消失。新增 `GET /api/news/by-ids`（≤200 条，按入参顺序返回，过滤软删）。
- **SSE**：采集通道 `createNews(request, false)` 不再逐条广播；`NewsItemProcessor` 在本轮结束时汇总一次 `batch:CHINA=3,USA=5`。管理端手工创建/编辑仍逐条推送。
- **前端**：`useAllNews` 走 `NEWS_WINDOW_DAYS = 7`；`useSSE` 解析 `batch:` 后 **300ms 防抖**，只失效 `['news','all']` + 受影响国家 + 统计，不再 `['news']` 全量失效；**5 分钟轮询仅在 SSE 重试耗尽后启动**，连接恢复即停。收藏中心对窗口外的收藏用 `useNewsByIds` 回查，避免"收藏的新闻过几天自己消失"。侧栏分类标题标注 `· 7D`。
- **测试**：`NewsServiceTest` 新增 3 个用例（单国上限、窗口为空回补、by-ids 顺序与软删过滤）。

### 2026-12-07 底部新闻条国家级聚焦 + 右侧详情栏切换过渡

- **点击底部滚动条新闻跳转升级**：原逻辑只跳到大洲预设视角（且用户手动平移过时 `viewRef` 残留会导致地图不动）——现改为**国家级聚焦**：`mapStore.focusCountry()` 按国家中心坐标 + 面积自适应缩放倍率（小国 5.6x → 大国 3.6x，均达 country LOD）直达该国，`WorldMap` 订阅 `countryFocus` 请求直接 `setOption`（seq 递增保证重复聚焦同一国家也触发）；国家无中心坐标时降级大洲预设视角；顶部搜索跳转（SearchOverlay）同步升级
- **geoCalculations 新增 `countryFocusZoom`**：按国家面积排名计算各国聚焦倍率（≥3.5 保证到达即显示国家名标签）
- **右侧新闻详情栏切换过渡**：切选国家/大洲时内容层 keyed 重挂载，播放 220ms 淡入+右滑入动画，消除硬切感
- 修复 diag-today 随笔检查条件（面板改为 ovl 覆面后类名变化导致误报）
- 回归：tsc/lint/build 0 错误、diag-today 15/15、diag-notes-editor 6/6、0 JS 错误

### 2026-12-07 随笔写作弹窗：保存自动关闭 + 缩放手柄修复

- 保存按钮 / Ctrl+S 保存成功后**自动关闭弹窗**（写入本地后列表即时可见，无需再手动点 ✕）
- 修复右下角缩放手柄**无法拖拽缩放**的问题：手柄原先挂在窗口本体上，而窗口的终端切角 `clip-path` 会把右下角三角区域裁掉（裁剪区不响应指针事件），手柄大部分落在了裁剪区外——现将窗口拆为「包裹层（定位+手柄）+ 窗口本体（视觉切角）」两层，手柄不再被裁剪
- 回归：diag-notes-editor 6/6、缩放手柄拖拽增量精确、保存按钮与 Ctrl+S 两条路径均验证自动关闭且 localStorage 落库

### 2026-12-07 随笔面板覆面图布局

- NotesPanel 从居中小弹窗改为 **ovl 统一覆面骨架**（与每日简报/收藏中心/数据分析等一致）：占据侧栏右侧整个内容区，头部 FIELD NOTES 副标题 + DOCS 计数戳 + 网格底纹；文档列表内容列限宽居中，日期分组/二次确认删除逻辑不变
- 写作弹窗（NoteEditor 全局独立层）仍在覆面之上，跨面板写入流程不受影响；回归 diag-notes-editor 6/6

### 2026-12-06 i18n 全覆盖补全 + 前后端大文件拆分

**i18n 补全（清除全部硬编码中文残留）**
- BookmarkCenter 全面接入 i18n：收藏中心标题/导出按钮与提示/批量操作/空态文案/CSV 导出表头与行内容分类名/复选框 aria-label（此前英文模式下显示中文）
- BriefingPanel 事件徽章（新起/进展/延续）接入 i18n（badgeNEW/badgeUPDATE/badgeONGOING）
- NewsDetail 接入 i18n：分类/严重度徽章（中文模式显示「经济/危急」，英文显示 TECHNOLOGY/CRIT）、摘要与相关新闻节标签、查看来源/上下条提示、收藏提示；保留 NEWS-编号与 READ 戳的终端原始码设计
- 新增 `diag-i18n-coverage.mjs`（英文模式收藏中心无中文残留 + 中文模式详情徽章为中文分类）

**前端 AdminPage 拆分（750 行 → 外壳 52 行 + 5 个 Tab 子组件）**
- `pages/admin/` 目录：AdminPage.tsx（外壳：Tab 切换 + 权限门卫）、NewsAdminTab / UsersAdminTab（含 StatCard/UserEditDialog）/ ClusterAuditTab / FetchHealthTab / AlignmentTab；样式随迁 `admin/AdminPage.module.css`

**后端 NewsFetchService 拆分（1179 行 → 编排层 222 行 + 5 个职责类）**
- `HttpFetchChannel`：HTTP 请求 + 按主机直连熔断（30min→2h→6h 递增退避）+ rss2json 代理降级与限流冷却
- `GdeltChannel`：GDELT 全局节流（8s）+ 429 连续递增熔断（30min→2h→6h，防服务端封锁时钟重置）+ artlist/world JSON 解析
- `NewsItemProcessor`：标题归一/去重、摘要清洗、关键词分类（词边界正则）、严重度判定、发布时间解析、落库
- `FetchFeedConfig`：21 国检索参数/媒体源清单/GDELT sourcecountry 映射（静态配置）
- `RssTextUtil`：XML 前处理、HTML 实体反转义、HTML 剥离（全静态无状态）；`RssItem`/`WorldItem` 提升为顶层 record
- 6 个单测文件同步改指向新类；全量 165 测试通过，采集行为与日志文案不变

### 2026-12-06 整站性能优化 + 地图平移流畅度 + 数据分析视觉升级

**整站性能（底部滚动条，最大收益）**
- LIVE滚动条原全量渲染5500+条新闻×2循环复制≈1.1万DOM节点+`will-change`巨型合成层，持续拖垮整站（CDP采样：合成占1/3 CPU）
- 修复：按发布时间降序只取最近50条循环滚动；CPU合成开销-84%，全页DOM约1400节点
- 新增`diag-site-perf.mjs`（CDP CPU采样）/`diag-interact-perf.mjs`（交互长任务）实测工具

**地图平移流畅度（983d961）**
- 根因：`chartTheme(theme)`每次渲染返回新对象→option useMemo失效→每次情报框setState都全量setOption整张地图；改useMemo稳定引用
- 拖拽setOption改rAF合帧（每帧最多一次+帧末收尾+纯点击跳过setOption防吞click）；拖拽期间抑制情报框更新；键盘平移缓存经纬度增量；scatter装饰层关闭更新动画；georoam处理rAF合帧
- 修复踩坑：mousedown清hoverContinent曾吞掉geo click（regions重建致图表在mousedown→click间重渲染）；新增`diag-pan-perf.mjs`帧率实测（拖拽满帧）

**数据分析趋势/关联页视觉升级（5163330）**
- 趋势页：按7日总量前5大类加粗渐变面积强调（其余弱化细线）、smooth曲线、scroll图例、dashed分隔线、"重点"提示、高度340→400；修复`ct`引用不稳定导致effect死循环图表空白的同类根因
- 关联页：节点按连接度分级放大+大洲色光晕、边按源大洲着色+共现数定宽、顶部统计栏+大洲图例、力导向参数防裁切
- 顺带修复隐藏bug：周报主题分布徽章对全大写tag拼错i18n键（fPOLITICS原始键泄漏）→新增`tagI18nKey()`辅助统一替换5个组件的中文硬编码徽章；总览子组件漏t定义运行时报错

**设置面板不再关闭其它界面（905c750）**
- `toggleSettings`打开时不再清空新闻面板/分析/事件/简报/关注/周报/收藏中心等状态——设置作为全屏覆盖层叠加在最上层，关闭后原界面原样恢复；新增`diag-settings.mjs`验证

**随笔编辑器全局化+日期分组（67aaf30）**
- 写作弹窗提升为全局独立层（App根级挂载，z-index高于一切覆盖层）：点击其它面板/打开新闻详情时保持开启，可边浏览新闻边记录，未保存内容不丢失
- 文档列表按创建日期分组（今天/昨天/日期头）；每次打开全新输入态（seq重挂载防草稿残留）
- 新增`diag-notes-editor.mjs`（6项：跨面板存活/内容保留/详情页输入/跨流程保存/分组头）

**文案与i18n收尾**
- 侧栏「全部情报」→「全部新闻」（92641b6）；英文模式反向中文残留9处清理（761b29a/ba26890：侧栏分类覆盖层/NewsPanel/OverviewTab/WeeklyPanel徽章/NewsItemCard/LoginOverlay/BookmarkCenter/BriefingPanel/SearchOverlay/OverviewPanel）
- 点击未覆盖国家静默无响应修复：`countryCenters`订阅补回+`nearestContinentKey`坐标就近兜底（c5c5226）
- 周报事件排行徽章原始TECH泄漏+硬编码"n条报道·跨度n天"+severity原始值接入i18n（70af4e5）

### 2026-12-06 地图键盘快捷键
- 新增 WASD 平移地图（默认）：按住 W/A/S/D 平滑移动视角（30ms 步进），与拖拽共用经纬度边界钳制，视角不会移出地图；输入框/文本域聚焦时不响应
- 缩放方式可配置：偏好设置新增「快捷键」分区——地图移动（WASD 键（默认）/ 方向键）、地图缩放（鼠标滚轮（默认）/ 加减键 + / -）；选加减键时滚轮缩放停用
- 快捷键偏好持久化 localStorage（`newsmap_shortcuts`）

### 2026-12-06 中文化补漏 + 侧栏等高线装饰增强
- 中文模式下残留的英文功能性文案全部接入 i18n：侧栏所有副标签（TECH/BRIEF/CATEGORIES…→科技/简报/分类…）、地图缩放 HUD（WORLD/CONTINENT/COUNTRY/RESET→世界/大洲/国家/复位）、情报框数值行（RISK SCORE/NEWS DENSITY/POPULATION/GDP/REGIONS→风险评分/新闻密度/人口/GDP/覆盖国家）、国家详情卡（CAPITAL/POPULATION/GDP/RISK→首都/人口/GDP/风险）、地图加载文案、新闻面板（标题/关注/未读/分类与严重度过滤按钮）、筹码条提示；英文模式保持原英文显示
- 侧栏底部等高线装饰修复：原填充色 rgba(10,12,14,0.55) 为"暗叠暗"（暗色背景上画更暗的线，几乎不可见），改为亮灰线条 rgba(158,168,178,0.15)（亮色主题深灰），装饰带 96px→128px

### 2026-12-06 大洲级地图交互 + 随笔功能

**地图（WorldMap）**
- WORLD 层级（只显示大洲名）恢复交互：悬浮国家弹出**大洲情报框**（大洲英文名/中文名/覆盖国家数/新闻总量），边框与标题使用**大洲主色**（亚洲金/欧洲橙/非洲绿/北美棕/南美红/大洋洲天蓝），同时整洲国家高亮描边形成"大洲边界"；点击弹出该大洲**全部新闻**（右侧新闻面板大洲模式，标题为大洲名，与回放快照同源）
- 放大层级（CONTINENT/COUNTRY）悬浮仍为国家情报框，此时点击才选中国家——与"国家信息框才能选中国家"的规则一致
- **删除点击国家滑动动画**（原 600ms zoom+center 过渡为卡顿根源）：点击直接选中并打开面板；全局更新动画 600→200ms，切换国家更流畅

**随笔功能（终端功能组）**
- 侧栏终端功能新增「随笔」入口（钢笔图标）：本地文档列表 + 「新建文档」按钮
- 写作弹窗**可拖拽**（标题栏按住拖动）**可缩放**（右下角手柄，最小 420×300），Ctrl+S 保存、Esc 只关弹窗
- 文档存储在浏览器 localStorage（`newsmap_notes.v1`），列表显示标题/摘要/更新时间/字数，删除需二次确认
- 偏好设置新增「随笔存储」分区：文档数与占用统计、「查找文件位置」展开存储位置详情（浏览器/localStorage 键名/物理目录参考 + 复制路径）、「清理文档」一键清空（二次确认）

### 2026-12-06 地图边界拖拽
- 平移从内置 `roam: true` 改为自定义边界拖拽（`roam: 'scale'` 保留滚轮缩放）：容器内任意位置（含海域/空白）按下即可拖动；window 级 mousemove/mouseup 使指针拖出画布后不中断；视角中心钳制在经纬度边界（lon ±180 / lat ±85）内，显示区域拖不出地图
- 光标 grab/grabbing 反馈；实测出界继续平移 PASS、边界钳制 PASS、滚轮缩放与点击选国家不受影响

### 2026-12-06 亮色主题地图标签描边修复
- 地图三处标签（国家区域/geo 全局/大洲标识）原硬编码黑色描边，亮色浅色地图上显示为怪异黑块
- `chartTheme()` 新增 `mapLabelBorder` 令牌：暗色黑晕（亮字+黑描边）/ 亮色白晕（暗字+白描边），标签清晰自然

### 2026-12-06 数据分析面板视觉重构（fz 档案卡风格）
- 概览 Tab：新增顶部 KPI 读数条（活跃/危急/警告/稳定/覆盖大洲/头号国家，mono 大数字+指标色条+等高线装饰）；四张图表改为编号档案卡（01-04，直角切角、`//` 编号标题、英文戳、hover 等高线纹理）
- 图表配色对齐全站：标签色 = `--tag-*` 色板、严重度随主题（暗色 STBL 青 #00c7bd / 亮色墨绿）、大洲色与地图一致；标签环形图中心 TOTAL 读数、热门国家榜首高亮
- 趋势/关联容器统一切角卡体；趋势标题去重 `//`、图表高度增大
- 验证：playwright 三 Tab + 亮色主题截图审查，冒烟 15 项 PASS，tsc/lint 0

### 2026-12-06 地图层级门槛 + 侧栏图标体系 + 偏好设置批次

**地图（WorldMap）**
- hover 情报框与单击选国家**仅在放大层级（CONTINENT/COUNTRY）启用**：WORLD 层级（大洲名阶段）不弹框、不可点选，层级回落自动清除残留
- 层级指示器 WORLD/CONTINENT/COUNTRY/RESET 从右下角移到**左上角**并整体放大（9px→12px 字号），不再被右侧新闻面板遮挡

**侧边栏图标体系（主/副图标分层）**
- 分组主图标具象化：新闻分类=报纸、区域视角=罗盘、终端功能=手机（新增 `IconNewspaper`/`IconPhone`）
- Rail 收起后主图标为 30px 黄框徽章，条目副图标缩小降权，主副层级一眼可辨
- 区域视角条目罗盘图标改为**大洲代表字**：亚/欧/非/北美/南美/洋/南极（全球视图保留罗盘）

**偏好设置 + 双语 i18n**
- 顶栏时钟与登录按钮之间新增齿轮入口，打开偏好设置覆盖层（语言/主题，fz 偏好设置风格）
- 语言切换（中文/English）：`settingsStore`（localStorage `newsmap_lang`）+ `src/i18n` 字典，覆盖顶栏/侧栏/地图 popup 与图例；顶栏 ☾/☀ 主题快捷键保留，设置面板同样可切换主题
- 设置覆盖层加入面板互斥链与 Esc 分层关闭；组件 lazy 加载

### 2026-12-06 地图交互优化

- hover 情报框由钉在首都坐标改为**实时跟随鼠标像素位置**（mousemove 更新坐标、mouseover 更新数据、边缘自动翻转防溢出）
- 单击国家新增**平滑滑动到位动画**（600ms cubicOut 的 zoom+center 过渡，zoom 提升到 continent 阈值以上），再打开新闻面板
- 大洲标签由中文改为**英文大写**（ASIA/EUROPE...），与国家标签格式统一；字号 24→13 保持层级协调
- 大洲 scatter 设为 `silent: true`，**仅作视觉标识**：取消点击大洲的位移动画与跳转
- **取消点击地图空白返回全局视图**（删除 zrender 空白点击的 resetToGlobal），纯自由浏览；RESET 按钮与 Esc/其它入口的 setViewport 保留
- 冒烟 15 项全 PASS；playwright 实测五项交互（hover 跟随/点击滑动/点空白不返回/大洲英文 silent）通过

### 2026-12-06 开屏流畅度 + 历史回放数据一致性修复

**开屏卡顿修复**
- 根因：开屏遮罩覆盖期间主界面（WorldMap + echarts ~648KB + 多面板）已全量挂载初始化，抢占 JS 主线程，`setInterval` 回调积压导致进度条冻结后突跳
- 修复：`DashboardPage` 改为 lazy chunk 且在开屏结束前不渲染（echarts/地图不再占用动画主线程）；背景 blur 改为纯 CSS 关键帧（GPU 合成，不随每帧重算 `filter`）；离场淡出 0.6s 与卸载时机对齐
- 效果：进度到 100 从 ~4.6s 降至 ~3.1s，采样突跳从 1~2 次降为 0~1 次，进度推进平滑

**历史回放数据一致性修复**
- 修复：`useCountryNews` 在回放态改为从 `useAllNews` 历史快照按国家/标签/严重度派生（复用相同 queryKey 不额外请求），右侧新闻面板不再读取实时 `/news/{code}`
- 效果：回放时地图与新闻列表同源（实测实时 213 条 → 历史 160 条 → 关闭恢复 213 条），回放期间 0 个新增实时请求

**测试**
- 冒烟脚本页面加载等待改为 `waitForSelector('canvas')` 以适配 DashboardPage 延迟挂载（仍 15 项全 PASS）

### 2026-12-06 收藏中心 + 工程收尾批次

**收藏中心**
- 顶栏 ☆ 入口（带条数角标）打开独立收藏中心：按分类分组整理、关键词筛选、勾选批量取消、CSV（UTF-8 BOM）/JSON 导出
- `newsStore.removeBookmarks(ids)` 批量操作：一次本地写入、一次 toast，云端逐条删除并汇总失败
- 纳入面板互斥与 Esc 分层关闭链；独立 lazy chunk（~6.7KB）

**工程收尾**
- 后端移除死代码 `/api/auth/online` 与 `OnlineUserListener`（前端 ONLINE 徽标已删）
- vendor 拆包：echarts / react-vendor / vendor 独立缓存，业务主包 gzip 319→28.8KB
- ESLint 15→0：渲染期调整模式治理六处 setState-in-effect；useECharts 实例 state 化；useSSE 自引用改 ref；图表 cleanup 捕获实例
- 冒烟测试 9→15 项：新增简报内容渲染、收藏中心种子行与批量取消、LOD 缩放筹码条与复位、地图配色随主题重建

### 2026-12-06 全量审计与交互精修批次

**冗余清理与 i18n 全覆盖**
- 标签配色映射去重：5 处组件内 11 项 TAG 类映射合并为全局 `tagBadges.css`（.fb-TECH…fb-GENERAL）+ `tagBadgeClass()`（未知标签回退 GENERAL），净删约 90 行；WeeklyPanel 严重度硬编码色改主题变量
- i18n 键 199→232：BookmarkCenter / BriefingPanel 徽章 / NewsDetail / 设置面板 / 严重度体系全量接入（英文模式零中文残留）；CSV 表头与行分类按语言输出
- 新增 `diag-i18n-coverage.mjs` / `diag-tagbadge.mjs` 诊断脚本；diag-today 随笔检查随覆面改造同步更新（15/15 PASS）

**前后端大文件拆分**
- 后端 `NewsFetchService` 1179→222 行编排层，拆出 HttpFetchChannel / GdeltChannel / NewsItemProcessor / FetchFeedConfig / RssTextUtil + 顶层 record，165 单测全通过
- 前端 `AdminPage` 拆为外壳（52 行）+ NewsAdminTab / UsersAdminTab / ClusterAuditTab / FetchHealthTab / AlignmentTab 五个子组件，CSS 随迁；修复 ProfilePage 对 admin CSS 的引用路径

**随笔与交互修复**
- NotesPanel 重构为 ovl 统一覆面布局（FIELD NOTES 头 + 内容列 max-width 860 居中），与简报/收藏中心一致
- NoteEditor：保存按钮与 Ctrl+S 保存后自动关闭；缩放手柄移至外层包裹层修复 clip-path 裁掉右下角点击区导致无法缩放；手柄命中区再裁成右下角三角，消除与保存按钮 7px 重叠导致的"按钮点击被截胡"
- 底部新闻条/搜索跳转升级为**国家级聚焦**：`mapStore.focusCountry()` 按国家面积自适应缩放（小国 5.6→大国 3.6，均 ≥3.5 保证 country LOD），修复点击不移动与 viewRef 残留导致的缩放不对
- 右侧详情栏切换新增 220ms 淡入右滑过渡（内容层 key 重挂载 + panelContentIn）

### 2026-12-05 fz.wiki 风格改造 + 地图 LOD 交互批次

**视觉体系**
- 全站 fz.wiki 终端硬边风格：直角标签系统（专属色 + color-mix 派生底/边框 + 方块标记）、等高线装饰（`deco/contour-lines.png`，SecurityConfig 放行 `/deco/**`）、mono 编号语言
- **暗色/亮色双主题**：`themeStore`（zustand + localStorage）+ `data-theme` + `chartTheme()` 令牌，四组 ECharts 图表与地图配色随主题重建；顶栏 ☾/☀ 快捷切换 + 偏好设置面板可选
- 新闻详情重写为**档案卡**：NEWS-编号 / SUMMARY / SOURCE / READ 戳 / 相关新闻
- 顶栏重做（56px）：品牌区、大搜索框、图标组、实心黄登录按钮；底部滚动条终端化（LIVE 闪烁方块 + hover 暂停）

**地图 LOD 交互**
- roam 自由缩放（1x~8x）+ 拖拽平移，`georoam` 事件驱动 LOD 三档：WORLD（大洲标签）→ CONTINENT（国家标名 + 筹码条）→ COUNTRY（全量标名）
- 国家直选（放大层级单击直达新闻）、hover 情报框（放大层级）、大洲筹码条（top16 降序）、左上角层级指示器 + RESET
- 缩放视角 ref 保持：数据刷新不打回预设视角；拖拽位移 >6px 防误触

**交互修复**
- Esc 分层关闭（getState() 优先级链：登录 > 搜索 > 详情 > 总览 > 面板）；←→ 按来源列表队列导航（`uiStore.newsQueue`）
- Sidebar 与新闻面板高亮彻底解耦；未登录点收藏引导登录；LoginOverlay 层级修复（--z-modal-top）
- 焦点陷阱（`useFocusTrap`）；窄屏媒体查询（1440/1280 侧栏收窄）

**功能新增**
- **收藏云同步**：后端 `BookmarkController` + `UserBookmark`（按用户隔离，`/api/bookmarks`），前端登录态走云端 + 本地降级合并，Toast 操作反馈（`toastStore` + `Toast.tsx`）
- 搜索命中词 mark 高亮 + 分类/国家二次过滤；地图 hover 情报卡 + 模式图例；已读状态贯通（覆盖层灰显 + READ 戳）
- React.lazy 面板代码分割（首屏 gzip 364→319KB）；调试钩子（`window.__inmChart/__mapStore/__continents`）

**工程**
- 冗余清理：死 CSS 41 块、`authApi.getOnline` 移除、`TAG_LABELS` 四处重复收敛到 `data/tagLabels.ts`
- 测试设施：`npm run smoke` 全站冒烟（9 项，playwright-core + 系统 Edge）

### 2026-11-07 智能化升级批次

**事件语义层（聚类的延伸）**
- `service/EventSectionizer.java`：事件内部分节——事件成员量增大后按 0.50 阈值二次增量聚类划分主题小节（≥2 成员出节，单条离群报道进"收容节"），节名回查原词形标题，前端事件详情按节分组渲染
- `service/CrossEventAlignmentService.java`：跨事件对齐——不同国家流的相似事件按 0.78 强对齐阈值（比聚类的 0.82 更严：对齐判错只多一条审查建议，合并判错会污染统计）+ 实体锚点加分（ANCHOR_BONUS=0.02，只影响排序）输出合并审查建议，不自动合并

**全球聚合流**
- 采集失败的新闻经标题/摘要别名评分（`util/CountryInference.java`）自动推断国家归属，无法判定者归入 GLOBAL 虚拟国家统一展示（country 表虚拟行，列表/地图/图层排除、详情保留）
- 独立上游扩容：Yonhap（韩联社）、AllAfrica 直连采集；AllAfrica 的 "Kenya:" 式标题前缀已纳入归属推断，RDF 源 `dc:date` 发布时间有解析回退
- `fetch_round` 表落库每轮采集快照（三通道新增量、国家成败计数、GDELT 熔断标记，14 天过期清理）

**采集健康度监控**
- `service/FetchHealthService.java` + `controller/FetchHealthController.java`：`GET /api/admin/health/fetch/history?days=N` 按日聚合历史趋势
- 管理端顶部新增堆叠柱状图（近 7/14 日三通道采集趋势，5 分钟自刷新）

**质量保障**
- 单元测试扩充至 165 个（国家归属推断、事件聚类分节、对齐阈值边界、RSS 多格式解析等），全部通过

**部署备忘**
- 沙盒/容器环境若注入 `SERVER__PORT` 环境变量，启动需显式覆盖：`mvn -o spring-boot:run -Dspring-boot.run.jvmArguments="-Dserver.port=8080"`
- 前端构建产物输出到 `src/main/resources/static`，改前端后无需重启 JVM：执行 `cp -r src/main/resources/static/. target/classes/static/` 同步即生效
