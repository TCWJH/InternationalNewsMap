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
- **后台管理** — 新闻 CRUD、身份认证、角色权限控制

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
- **Spring Security** — 管理后台身份认证与 CSRF 防护
- **MySQL 8.0** — 主数据库（utf8mb4 全 Unicode 支持）
- **Rome RSS** — RSS/Atom 订阅源解析
- **SSE (Server-Sent Events)** — 实时新闻推送
- **Multipart File Upload** — 文件上传（头像/图片），支持格式校验与安全路径生成

### 前端
- **React 19** + **TypeScript 5.7** — UI 框架与类型系统
- **Vite 8** — 构建工具与开发服务器
- **ECharts 6.1** — 世界地图、热力图、各类图表
- **TanStack Query (React Query)** — 服务端状态管理与缓存
- **Zustand** — 客户端全局状态管理
- **React Router 7** — 前端路由（Dashboard / Admin / Profile）
- **Ant Design Charts** — 高级统计图表
- **CSS Modules** — 组件级样式隔离

### 部署
- **Docker + Docker Compose** — 一键启动 MySQL + 应用
- 多阶段构建（Maven 编译 + Vite 构建 → JRE Alpine 运行镜像）

---

## 📁 项目结构

```
InternationalNewsMap/
├── pom.xml                          # Maven 依赖与构建配置
├── Dockerfile                       # 多阶段容器构建
├── docker-compose.yml               # MySQL + 应用编排
│
├── src/main/java/com/mohong/newsmap/
│   ├── InternationalNewsMapApplication.java   # 启动入口
│   ├── config/
│   │   ├── SecurityConfig.java      # Spring Security 配置
│   │   ├── WebConfig.java           # MVC / 静态资源配置
│   │   ├── SseBroadcaster.java      # SSE 广播器
│   │   └── GlobalExceptionHandler.java
│   ├── controller/
│   │   ├── NewsController.java      # 新闻查询 / 搜索 / 统计 / SSE
│   │   ├── NewsAdminController.java # 后台 CRUD（需认证）
│   │   ├── CountryController.java   # 国家/大洲/风险图数据
│   │   ├── AuthController.java      # 登录 / 登出 / 认证状态
│   │   └── FileUploadController.java # 文件上传（头像/图片）
│   ├── service/
│   │   ├── NewsFetchService.java    # RSS 定时采集（每 30 分钟）
│   │   ├── NewsService.java         # 新闻业务逻辑
│   │   ├── CountryService.java      # 国家与图层数据
│   │   ├── AdminUserDetailsService.java
│   │   └── FileStorageService.java  # 文件存储服务（格式校验/路径生成）
│   ├── entity/                      # JPA 实体
│   │   ├── NewsItem / Country / Continent
│   │   ├── CountryAlias / AdminUser
│   ├── repository/                  # Spring Data JPA 接口
│   └── dto/                         # 数据传输对象（10 个）
│
├── src/main/resources/
│   ├── application.yml              # 应用配置
│   └── data.sql                     # 初始化数据（国家/大洲）
│
├── frontend/                        # React 前端工程
│   ├── package.json                 # npm 依赖
│   ├── vite.config.ts               # Vite 配置
│   ├── tsconfig.json                # TypeScript 配置
│   ├── index.html                   # HTML 模板
│   └── src/
│       ├── main.tsx                 # React 入口
│       ├── App.tsx                  # 路由与全局布局
│       ├── pages/
│       │   ├── DashboardPage.tsx    # 情报终端主页面
│       │   ├── AdminPage.tsx        # 管理后台
│       │   └── ProfilePage.tsx      # 用户资料
│       ├── components/
│       │   ├── layout/              # Header / Sidebar / BottomTicker / AppLayout
│       │   ├── map/                 # WorldMap（ECharts 地图核心）
│       │   ├── news/                # NewsPanel / NewsDetail
│       │   ├── analytics/           # AnalyticsPanel（统计图表）
│       │   ├── playback/            # PlaybackControls（历史回放）
│       │   ├── auth/                # LoginOverlay
│       │   └── common/              # LoadingScreen / SearchOverlay
│       ├── hooks/
│       │   ├── useECharts.ts        # ECharts 封装
│       │   ├── useCountryData.ts    # 国家/风险数据查询
│       │   ├── useNewsData.ts       # 新闻数据查询
│       │   └── useSSE.ts            # SSE 实时推送
│       ├── stores/
│       │   ├── mapStore.ts          # 地图状态（视图/选中/图层）
│       │   ├── newsStore.ts         # 新闻筛选状态
│       │   ├── uiStore.ts           # UI 覆盖层状态
│       │   └── authStore.ts         # 认证状态
│       ├── data/
│       │   ├── continents.ts        # 大洲配置与散点数据
│       │   ├── countryAliases.ts    # 国家名称标准化
│       │   ├── mockCountryData.ts   # 模拟国家数据
│       │   └── mockNewsData.ts      # 模拟新闻数据
│       ├── types/
│       │   └── index.ts             # TypeScript 类型定义
│       └── styles/
│           ├── global.css           # 全局样式 / CSS 变量
│           └── variables.css        # 设计令牌
│
└── src/main/resources/static/       # Vite 构建产物（自动复制）
    ├── index.html
    └── assets/                      # JS / CSS / 媒体资源
```

---

## 🔌 核心 API

### 认证与用户（公开/需认证）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/auth/login` | 用户登录（用户名+密码+验证码） |
| POST | `/api/auth/register` | 用户注册 |
| POST | `/api/auth/send-verify-code` | 发送邮箱验证码 |
| POST | `/api/auth/login-without-password` | 邮箱验证码登录 |
| GET | `/api/auth/status` | 认证状态检查 |
| GET | `/api/auth/csrf` | 获取CSRF Token |
| GET | `/api/auth/profile` | 获取当前用户信息 |
| PUT | `/api/auth/profile` | 更新用户信息 |
| PUT | `/api/auth/password` | 修改密码 |
| GET | `/api/auth/check-username` | 检查用户名唯一性 |
| GET | `/api/auth/check-email` | 检查邮箱唯一性 |
| GET | `/api/auth/check-phone` | 检查手机号唯一性 |
| GET | `/api/auth/online` | 在线用户统计 |

### 新闻查询（公开）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/news` | 全部新闻列表 |
| GET | `/api/news/paged` | 分页新闻列表 |
| GET | `/api/news/{countryCode}` | 指定国家新闻 |
| GET | `/api/news/item/{id}` | 单条新闻详情 |
| GET | `/api/news/search?keyword=xxx` | 关键词搜索 |
| GET | `/api/news/statistics` | 统计数据 |
| GET | `/api/news/trends` | 时间趋势 |
| GET | `/api/news/correlations` | 国家关联 |
| GET | `/api/news/history?date=YYYY-MM-DD` | 历史快照 |
| GET | `/api/news/stream` | **SSE实时推送** |

### 国家与图层（公开）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/countries` | 国家列表 |
| GET | `/api/countries/{code}` | 指定国家信息 |
| GET | `/api/countries/continents` | 大洲列表 |
| GET | `/api/countries/resolve` | 国家名解析 |
| GET | `/api/countries/risk-map` | 风险热力图 |
| GET | `/api/countries/layers` | 图层数据 |

### 图片验证码

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/captcha` | 获取验证码图片 |
| POST | `/api/captcha/verify` | 验证验证码 |

### 文件上传（需认证 + CSRF）

| 方法 | 路径 | 说明 | 权限 |
|------|------|------|------|
| POST | `/api/upload/image` | 通用图片上传 | 登录用户 |
| POST | `/api/upload/image/avatar` | 头像上传 | 登录用户 |
| POST | `/api/upload/image/news` | 新闻图片上传 | ADMIN |

### 后台管理（需认证 + CSRF + ADMIN角色）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/admin/users` | 用户列表 |
| GET | `/api/admin/users/{id}` | 用户详情 |
| PUT | `/api/admin/users/{id}` | 更新用户 |
| PUT | `/api/admin/users/{id}/password` | 重置密码 |
| GET | `/api/admin/users/stats` | 用户统计 |
| GET | `/api/admin/news` | 后台新闻列表 |
| GET | `/api/admin/news/paged` | 分页新闻 |
| POST | `/api/admin/news` | 新增新闻 |
| PUT | `/api/admin/news/{id}` | 编辑新闻 |
| DELETE | `/api/admin/news/{id}` | 删除新闻 |

---

## 🚀 快速开始

### 方式一：Docker Compose（推荐）

```bash
docker-compose up -d
```

启动后访问：`http://localhost:8080/InternationalNewsMap/`

### 方式二：本地开发

**前置条件**：JDK 17、Maven、Node.js 20+、MySQL 8.0

```bash
# 1. 创建数据库
mysql -u root -p -e "CREATE DATABASE international_news_map CHARACTER SET utf8mb4;"

# 2. 启动后端
mvn spring-boot:run

# 3. 启动前端开发服务器（另开终端）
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

构建产物自动输出到 `src/main/resources/static/`，随后可通过 `mvn spring-boot:run` 或 Docker 部署。

### 测试

```bash
mvn test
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
    url: jdbc:mysql://localhost:3306/international_news_map
    username: root
    password: 123456
  jpa:
    hibernate:
      ddl-auto: update                     # 自动建表/更新

rss:
  fetch-interval: 1800000                  # RSS 采集间隔（30 分钟）
  max-entries-per-feed: 10                 # 每国每次最多抓取条数
  delay-between-feeds-ms: 2000            # 国家间请求间隔（防限速）
```

### Docker Compose

MySQL 映射到主机端口 **3307**（避免与本地 MySQL 冲突）：

```yaml
services:
  mysql:
    ports:
      - "3307:3306"
```

---

## 🔄 数据流

```
Google News RSS
       │
       ▼  (rss2json.com 代理，解决国内访问问题)
NewsFetchService ──定时(30min)──▶ MySQL
       │                              │
       │                              ▼
       └──── SSE 推送 ──────▶  前端 TanStack Query + Zustand
                                     │
                                     ▼
                        React + ECharts 世界地图 + 热力图
```

新闻数据通过 `rss2json.com` 代理从 Google News RSS 抓取（每 30 分钟一次），自动识别国家代码、分类标签（TECH/ECONOMY/ENERGY）与严重度（CRIT/WARN/STBL）后入库。前端通过 REST 拉取 + SSE 实时推送双通道保持数据同步；当后端不可用时，自动降级至内置模拟数据。

---

## 🛡️ 安全说明

- **Spring Security** 保护 `/api/admin/**`、`/api/upload/**` 与后台路由
- **CSRF Token** 贯穿所有写操作（POST/PUT/DELETE）
- **Session Cookie** 配置 `http-only` + `same-site=lax`
- **文件上传安全**：格式白名单校验（JPG/PNG/GIF）、文件大小限制（5MB）、安全路径生成（UUID 文件名）、路径遍历攻击防护
- 软删除机制，误删可恢复

> ⚠️ 默认数据库密码 `123456` 仅供开发使用，生产环境务必修改。

---

## 📄 许可

本项目为学习/个人作品，视觉设计参考《明日方舟》官方官网风格，版权归鹰角网络所有。新闻数据来源于 Google News（公开 RSS）。
