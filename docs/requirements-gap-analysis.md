# 项目需求差距分析报告

## 项目概况
- **项目名称**: InternationalNewsMap (国际新闻地图)
- **技术栈**: Spring Boot 3.4.5 + Java 17 + MySQL 8.0 + Spring Data JPA + Spring Security
- **当前架构**: 现代 Spring Boot 分层架构（Controller → Service → Repository → Entity）

---

## 逐项评估

### ✅ 已满足（6 项）

| 序号 | 要求 | 实现情况 | 文件位置 |
|---|---|---|---|
| 1 | **密码加密** | ✅ BCryptPasswordEncoder 已配置 | SecurityConfig.java:41-43 |
| 2 | **数据库连接池** | ✅ Spring Boot 默认 HikariCP | pom.xml (spring-boot-starter-data-jpa) |
| 3 | **配置文件读取** | ✅ application.yml | src/main/resources/application.yml |
| 4 | **底层 CRUD** | ✅ Spring Data JPA 自动 CRUD | 各 Repository 接口 |
| 5 | **分层架构** | ✅ Controller/Service/Repository/Entity 四层 | 完整分层 |
| 6 | **强制身份验证** | ✅ Spring Security 基于角色控制 | SecurityConfig.java:52-69 |
| 7 | **JS 注册表单校验** | ✅ 长度校验+密码确认校验 | main.js:531-549（刚添加） |

---

### ❌ 未满足（11 项）

#### 用户模块

| 序号 | 要求 | 问题 | 优先级 |
|---|---|---|---|
| 1 | **AJAX onBlur 唯一性校验** | 注册只在提交时检查用户名是否重复，没有焦点切换时的实时校验 | 高 |
| 2 | **Email/Phone 字段** | AdminUser 实体只有 username/password/role，没有 email/phone 字段 | 高 |
| 3 | **图片验证码** | 无任何 CAPTCHA 实现 | 中 |
| 4 | **免密登录（Remember Me）** | SecurityConfig 中没有配置 remember-me，登录表单没有"记住我"选项 | 低 |
| 5 | **用户信息修改** | 没有修改个人资料、修改密码的页面和 API | 中 |
| 6 | **注册地址分级生成** | 注册表单没有省/市/区地址选择，且实体中无地址字段 | 低 |

#### 数据库模块

| 序号 | 要求 | 问题 | 优先级 |
|---|---|---|---|
| 7 | **IDAO 和 DAOImpl 分离** | 使用 Spring Data JPA 接口模式，没有手写 DAO 实现类 | 高 |
| 8 | **数据库连接池显式配置** | 虽然 HikariCP 是 Spring Boot 默认，但没有 c3p0-cfg.xml 或连接池参数配置 | 低 |

#### MVC 设计模式

| 序号 | 要求 | 问题 | 优先级 |
|---|---|---|---|
| 9 | **代理模式** | 没有显式使用代理模式，仅依赖 Spring 内置 AOP 代理 | 中 |

#### 过滤器与监听器

| 序号 | 要求 | 问题 | 优先级 |
|---|---|---|---|
| 10 | **统一字符编码过滤器** | 没有自定义 CharacterEncodingFilter（Spring Boot 默认 UTF-8，但无显式 Filter 类） | 中 |
| 11 | **在线用户列表（监听器）** | 没有 HttpSessionListener 或任何 Servlet 监听器 | 中 |

#### 分页与文件

| 序号 | 要求 | 问题 | 优先级 |
|---|---|---|---|
| 12 | **分页查询** | 所有列表接口返回全部数据，无 Page/Pageable/limit/offset 参数 | 高 |
| 13 | **图片上传** | 无 MultipartFile、无文件上传表单、无文件存储逻辑 | 中 |

---

## 架构差异说明

### 当前架构 vs 传统课程要求

| 维度 | 课程要求（传统 Servlet/JDBC） | 本项目（Spring Boot/JPA） | 是否冲突 |
|---|---|---|---|
| DAO 层 | IDAO 接口 + DAOImpl 实现类（手写 SQL） | Spring Data JPA 接口（自动实现） | ⚠️ 模式不同但功能等价 |
| 过滤器 | web.xml 中注册 Filter | Spring Security Filter Chain | ⚠️ 用 Spring 方式实现了相同功能 |
| 配置 | properties/c3p0-cfg.xml | application.yml + Spring Boot 自动配置 | ⚠️ 更现代的替代方案 |
| 编码过滤 | CharacterEncodingFilter | Spring Boot 默认 UTF-8 | ✅ 功能满足，无需额外代码 |

**关键判断**：项目的现代 Spring Boot 架构**在功能上等价**于传统要求，但**在实现方式上不同**。如果课程评审严格基于传统模式（IDAO/DAOImpl、web.xml Filter 等），需要补充实现。

---

## 完成计划

### 阶段一：核心必做项（高优先级）

#### 1. AdminUser 实体扩展
- 添加 `email`（String, unique）
- 添加 `phone`（String, unique）
- 添加 `address`（String）
- 更新 data.sql 初始数据
- 文件：[AdminUser.java](src/main/java/com/mohong/newsmap/entity/AdminUser.java)、[data.sql](src/main/resources/data.sql)

#### 2. 注册唯一性 AJAX 校验（onBlur）
- 注册表单用户名/邮箱输入框绑定 `blur` 事件
- 新增 `GET /api/auth/check-username?username=xxx` 接口
- 新增 `GET /api/auth/check-email?email=xxx` 接口
- 文件：[AuthController.java](src/main/java/com/mohong/newsmap/controller/AuthController.java)、[main.js](src/main/webapp/js/main.js)

#### 3. IDAO/DAOImpl 分离（传统模式）
- 为 NewsItem 和 AdminUser 创建 DAO 接口和实现类
- 使用 JPA EntityManager 手写 SQL/JPQL 实现
- 文件：
  - `src/main/java/com/mohong/newsmap/dao/INewsItemDAO.java`（接口）
  - `src/main/java/com/mohong/newsmap/dao/NewsItemDAOImpl.java`（实现）
  - `src/main/java/com/mohong/newsmap/dao/IAdminUserDAO.java`（接口）
  - `src/main/java/com/mohong/newsmap/dao/AdminUserDAOImpl.java`（实现）

#### 4. 分页查询
- 新闻列表 API 添加 `?page=1&size=10` 参数
- 后台管理新闻列表添加分页
- 使用 Spring Data Pageable
- 文件：[NewsController.java](src/main/java/com/mohong/newsmap/controller/NewsController.java)、[NewsAdminController.java](src/main/java/com/mohong/newsmap/controller/NewsAdminController.java)

### 阶段二：中优先级

#### 5. 图片验证码（CAPTCHA）
- 引入 Kaptcha 或自定义生成图片验证码
- 登录页面增加验证码图片 + 输入框
- 登录时验证验证码正确性
- 文件：新增 `CaptchaController.java`、修改登录表单 HTML/JS

#### 6. 用户信息修改模块
- 新增 `GET/PUT /api/user/profile` 端点
- 实现修改个人资料（昵称、邮箱、密码）
- 新增用户个人中心页面（或在 admin.html 中添加标签页）
- 文件：新增 `UserController.java`

#### 7. 自定义过滤器
- 添加 `CharacterEncodingFilter` Bean
- 添加统一日志/编码 Filter
- 文件：`src/main/java/com/mohong/newsmap/config/EncodingFilter.java`

#### 8. 在线用户监听器
- 实现 `HttpSessionListener` 追踪在线用户
- 在管理后台显示在线用户列表
- 文件：`src/main/java/com/mohong/newsmap/listener/OnlineUserListener.java`

#### 9. 代理模式
- 在 Service 层引入代理模式（装饰器或 JDK 动态代理）
- 例如：缓存代理、日志代理
- 文件：`src/main/java/com/mohong/newsmap/proxy/ServiceProxy.java`

### 阶段三：低优先级

#### 10. 图片上传
- 管理后台新闻新增图片字段
- 新增 `POST /api/admin/upload` 文件上传端点
- 前端添加 `<input type="file">`
- 文件：修改 [NewsAdminController.java](src/main/java/com/mohong/newsmap/controller/NewsAdminController.java)

#### 11. 注册地址分级生成
- 引入省/市/区三级联动的地址数据
- 注册表单添加地址选择
- 用 AJAX 逐级加载（选省→加载市→选市→加载区）
- 文件：修改注册表单 HTML/JS

#### 12. 免密登录（Remember Me）
- SecurityConfig 添加 `.rememberMe()`
- 登录表单添加"记住我"复选框
- 文件：[SecurityConfig.java](src/main/java/com/mohong/newsmap/config/SecurityConfig.java)

#### 13. c3p0-cfg.xml（可选）
- 如果需要严格满足"读取 c3p0-cfg.xml"要求，可添加配置
- 但 Spring Boot 用 HikariCP 更好，可和课程老师确认
