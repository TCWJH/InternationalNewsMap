# -*- coding: utf-8 -*-
"""生成论文 12 张配图的 mermaid 源（素色版式，内容与代码一致）"""
import io, os

D = r"D:\PROGRAM\InternationalNewsMap\docs\figures"

FILES = {}

FILES["图1_1.mmd"] = """flowchart LR
    A1["门户新闻网站"] --> B["人工浏览与汇总"]
    A2["社交媒体"] --> B
    A3["电视与广播"] --> B
    A4["通讯社客户端"] --> B
    B --> P1["来源分散<br/>热点散落数十个站点"]
    B --> P2["时效滞后<br/>突发事件感知迟缓"]
    B --> P3["缺少空间维度<br/>列表剥离地理上下文"]
    B --> P4["报道彼此孤立<br/>同一事件分散在多条"]
    P1 --> R["人工成本高, 信息过载, 地缘关联不可见"]
    P2 --> R
    P3 --> R
    P4 --> R
"""

FILES["图1_2.mmd"] = """flowchart LR
    subgraph OLD["传统列表视图"]
        direction TB
        L1["条目平铺"] --> L2["没有空间概念"]
        L2 --> L3["热点难定位<br/>关联关系不可见"]
    end
    subgraph NEW["地图视图"]
        direction TB
        M1["以地理空间为组织主线"] --> M2["一屏总览全球热点"]
        M2 --> M3["由宏观到微观渐进探索"]
    end
    OLD -->|"改为地图承载"| NEW
    NEW --> N1["空间定位: 事件发生在哪一目了然"]
    NEW --> N2["强度编码: 筹码条高度与颜色映射热度"]
    NEW --> N3["渐进探索: 全球到大洲到国家"]
"""

FILES["图1_3.mmd"] = """flowchart TD
    ROOT["全球新闻地图系统"] --> U1["普通公众"]
    ROOT --> U2["研究人员"]
    ROOT --> U3["运维管理员"]
    U1 --> A1["了解当日世界大事<br/>按国家或主题浏览"]
    U1 --> A2["收藏条目并关注话题"]
    U2 --> B1["追踪事件演化<br/>分析国家关联趋势"]
    U2 --> B2["回溯历史快照<br/>获取结构化简报"]
    U3 --> C1["监控采集健康度<br/>质检聚类结果"]
    U3 --> C2["管理条目与账号"]
"""

FILES["图1_4.mmd"] = """flowchart TD
    SYS["InternationalNewsMap 全球新闻地图系统"]
    SYS --> M1["新闻采集<br/>三通道并行"]
    SYS --> M2["智能分类<br/>词面到向量到模型"]
    SYS --> M3["事件聚类<br/>词面与语义双通道"]
    SYS --> M4["地图可视化<br/>三级 LOD"]
    SYS --> M5["简报服务<br/>每日与每周"]
    SYS --> M6["数据分析<br/>概览趋势关联"]
    SYS --> M7["用户服务<br/>收藏关注已读"]
    SYS --> M8["管理与回放<br/>管理端与历史回看"]
"""

FILES["图2_3.mmd"] = """sequenceDiagram
    autonumber
    participant U as 用户
    participant F as 前端
    participant C as AuthController
    participant S as Security 与 MySQL
    U->>F: 输入账号, 口令与图形验证码
    F->>C: POST /api/auth/login
    C->>S: 校验验证码并比对 BCrypt 散列
    S-->>C: 用户记录与角色
    C-->>F: 写入会话与 remember-me, 返回角色
    F-->>U: 进入主界面, 顶栏显示当前账号
    Note over C,S: 口令只保存 BCrypt 散列, 不可逆
"""

FILES["图2_4.mmd"] = """sequenceDiagram
    autonumber
    participant U as 用户
    participant W as WorldMap
    participant N as NewsController
    participant D as MySQL
    U->>W: 打开首页
    W->>N: GET /api/news?days=7&perCountry=30
    N->>D: 按时间窗查询活跃条目
    D-->>N: 按国家分组的条目
    N-->>W: JSON, 21 国加 GLOBAL
    W->>W: 统计各国条数与最高严重度, 渲染筹码条
    U->>W: 滚轮缩放或 WASD 平移
    W->>W: 按 zoom 切换 WORLD, CONTINENT, COUNTRY
    U->>W: 点击国家或条目
    W-->>U: 聚焦该国或弹出详情卡
"""

FILES["图4_1.mmd"] = """flowchart TD
    A["输入账号与口令"] --> B{"验证码校验"}
    B -->|"失败"| R["拒绝登录并提示"]
    B -->|"通过"| C["查库比对 BCrypt 散列"]
    C --> D{"校验通过"}
    D -->|"否"| R
    D -->|"是"| E["按 role 装配权限<br/>ROLE_USER 或 ROLE_ADMIN"]
    E --> F["写入会话, 可选记住我"]
    F --> G["访问受保护资源"]
    G --> H{"角色校验"}
    H -->|"ADMIN"| I["/api/admin/** 放行"]
    H -->|"USER"| J["普通接口放行"]
    H -->|"越权"| K["403 拒绝"]
"""

FILES["图4_2.mmd"] = """flowchart TD
    A1["媒体源直连 RSS<br/>8 个源"] --> C["节流与熔断<br/>8 秒间隔, 429 递增冷却"]
    A2["GDELT<br/>FIPS 10-4"] --> C
    A3["Google News<br/>按国检索"] --> C
    C --> D["文本清洗<br/>去标签, 反转义, 截断"]
    D --> E["国家归属推断<br/>标题优先, 摘要兜底"]
    E --> F["按标题去重<br/>existsByTitle"]
    F --> G["三层分类"]
    G --> G1["关键词正则"]
    G1 --> G2["向量 kNN 投票"]
    G2 --> G3["模型兜底"]
    G3 --> H["写入 news_item"]
    H --> I["事件聚类"]
    I --> J["轮末 SSE 广播"]
"""

FILES["图4_3.mmd"] = """flowchart TD
    S["新报道入库"] --> E["提取标题词元与 384 维向量"]
    E --> P["词面通道<br/>加权重合度, 下限 0.30"]
    E --> V["向量通道<br/>余弦 0.82 强并, 0.72 起需词面佐证"]
    P --> F{"融合判定"}
    V --> F
    F -->|"并入"| M["并入既有事件<br/>更新标题, 关键词与中心向量"]
    F -->|"新建"| N["新建事件"]
    M --> SEC["主题分节 0.50"]
    N --> SEC
    SEC --> AL["跨事件对齐 0.78"]
    AL --> T["事件树与时间线"]
"""

FILES["图4_4.mmd"] = """flowchart TD
    A["加载 GeoJSON"] --> B["装配大洲与国家多边形"]
    B --> C["绑定新闻数据"]
    C --> D["监听 roam 事件"]
    D --> E1["WORLD: 大洲标签与洲级汇总"]
    D --> E2["CONTINENT: 国家名与筹码条"]
    D --> E3["COUNTRY: 国家级新闻标注"]
    E1 --> F["筹码条高度编码数量, 颜色编码严重度"]
    E2 --> F
    E3 --> F
    F --> G["国家聚焦: 按面积自适应缩放"]
    G --> H["情报框: 悬停刷新该国概览"]
    H --> I["点击条目弹出详情卡"]
"""

# ---- 图2-2 拆成三部分 ----
FILES["图2_2a.mmd"] = """erDiagram
    COUNTRY ||--o{ NEWS_ITEM : "归属"
    COUNTRY ||--o{ NEWS_EVENT : "归属"
    NEWS_EVENT ||--o{ NEWS_ITEM : "归入"
    COUNTRY {
        bigint id PK
        string code UK
        string name_cn
        string name_en
        double center_lng
        double center_lat
        int sort_order
    }
    NEWS_ITEM {
        bigint id PK
        bigint country_id FK
        string title
        string summary
        string time_desc
        string tag
        string severity
        string source_url
        blob embedding
        bigint event_id FK
        tinyint is_active
        datetime published_at
    }
    NEWS_EVENT {
        bigint id PK
        bigint country_id FK
        string title
        string latest_title
        string tag
        string severity
        string keywords
        blob embedding
        int news_count
        datetime first_seen
        datetime last_seen
        string status
    }
"""

FILES["图2_2b.mmd"] = """erDiagram
    ADMIN_USER ||--o{ USER_BOOKMARK : "收藏"
    ADMIN_USER ||--o{ USER_FOLLOW : "订阅"
    ADMIN_USER {
        bigint id PK
        string username UK
        string password
        string role
        tinyint enabled
        string email UK
        string phone UK
    }
    USER_BOOKMARK {
        bigint id PK
        string username
        bigint news_id
        datetime created_at
    }
    USER_FOLLOW {
        bigint id PK
        string username
        string follow_type
        string target_value
        datetime created_at
        datetime last_seen_at
    }
"""

FILES["图2_2c.mmd"] = """erDiagram
    DAILY_BRIEFING {
        bigint id PK
        date brief_date UK
        text payload
        datetime generated_at
        int news_count
        int event_count
    }
    WEEKLY_BRIEFING {
        bigint id PK
        date week_start UK
        text payload
        datetime generated_at
    }
    FETCH_ROUND {
        bigint id PK
        datetime started_at
        int duration_ms
        int media_new
        int gdelt_new
        int country_new
        int total_new
        int country_ok
        int country_failed
        tinyint gdelt_blocked
        tinyint proxy_cooldown
    }
"""

for name, text in FILES.items():
    p = os.path.join(D, name)
    io.open(p, "w", encoding="utf-8", newline="\n").write(text)
    print("wrote", name, len(text))
print("total", len(FILES))
