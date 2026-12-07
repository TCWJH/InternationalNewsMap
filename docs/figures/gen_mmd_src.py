# -*- coding: utf-8 -*-
"""生成12张规范图的Mermaid源码。内容基于设计文档与代码事实。"""
import os
OUT = os.path.dirname(os.path.abspath(__file__))

figs = {}

figs['图1_1'] = '''flowchart LR
    A["门户新闻网站"] --> E["人工汇总"]
    B["社交媒体"] --> E
    C["电视/广播"] --> E
    D["通讯社客户端"] --> E
    E --> F["来源分散<br/>热点散落数十站点"]
    E --> G["时效滞后<br/>突发event感知迟缓"]
    E --> H["缺失空间维度<br/>列表剥离地理上下文"]
    E --> I["缺乏事件聚合<br/>多家报道彼此孤立"]
    F --> J(["人工成本高·信息过载·地缘关联不可见"])
    G --> J
    H --> J
    I --> J
'''

figs['图1_2'] = '''flowchart LR
    subgraph OLD["传统列表视图"]
        direction TB
        L1["条目平铺:俄乌局势/欧洲威胁/..."] --> L2["无空间概念"]
        L2 --> L3["热点难定位·关联不可见"]
    end
    subgraph NEW["地图可视化视图"]
        direction TB
        M1["以地理空间为组织主线"] --> M2["一屏总览全球热点"]
        M2 --> M3["由宏观到微观渐进探索"]
    end
    OLD ==>|"可视化改造"| NEW
    NEW --> N1["空间定位:事件落在哪里一目了然"]
    NEW --> N2["强度编码:筹码条高度与颜色映射热度"]
    NEW --> N3["渐进探索:全球→大洲→国家"]
'''

figs['图1_3'] = '''flowchart TD
    ROOT["全球新闻地图系统"] --> U1["普通公众"]
    ROOT --> U2["研究人员"]
    ROOT --> U3["运维管理员"]
    U1 --> A1["快速了解今日世界大事"]
    U1 --> A2["按国家/主题浏览新闻"]
    U1 --> A3["收藏感兴趣条目·关注特定话题"]
    U2 --> B1["追踪事件演化脉络"]
    U2 --> B2["分析国家关联与趋势"]
    U2 --> B3["回溯历史快照·获取结构化简报"]
    U3 --> C1["监控三通道采集健康度"]
    U3 --> C2["质检事件聚类结果"]
    U3 --> C3["管理条目与账号"]
'''

figs['图1_4'] = '''flowchart TD
    SYS["InternationalNewsMap全球新闻地图系统"] --> M1["新闻采集<br/>三通道并行RSS/GDELT/Google"]
    SYS --> M2["智能分类<br/>三道漏斗词面→向量→LLM"]
    SYS --> M3["事件聚类<br/>词面+语义双通道+对齐"]
    SYS --> M4["地图可视化<br/>三级LOD+国家级聚焦"]
    SYS --> M5["简报服务<br/>每日/每周快照冻结"]
    SYS --> M6["数据分析<br/>概览/趋势/关联三视角"]
    SYS --> M7["用户服务<br/>收藏/关注/已读云同步"]
    SYS --> M8["管理与回放<br/>管理端五页+历史回放"]
    M1 --> T["React19前端 ⇄ SpringBoot后端 ⇄ MySQL8存储"]
    M8 --> T
'''

figs['图2_1'] = '''flowchart TB
    subgraph L1["展示层 · React19 + TS + Vite + zustand"]
        A1["世界地图ECharts"] --- A2["新闻面板"] --- A3["简报"] --- A4["数据分析"] --- A5["管理端"]
    end
    subgraph L2["服务层 · Spring Boot 3.4.5 · 18个Controller"]
        B1["NewsController"] --- B2["EventController"] --- B3["BriefingController"] --- B4["AuthController"] --- B5["AdminController"]
    end
    subgraph L3["领域层"]
        C1["采集调度"] --- C2["分类漏斗"] --- C3["聚类服务"] --- C4["向量服务"] --- C5["LLM兜底"] --- C6["简报生成"] --- C7["RBAC"]
    end
    subgraph L4["数据层 · MySQL8 / InnoDB"]
        D1["news"] --- D2["country"] --- D3["news_event"] --- D4["user"] --- D5["bookmark"] --- D6["follow"] --- D7["briefing"] --- D8["fetch_round"]
    end
    subgraph L5["采集层"]
        E1["媒体源直连RSS"] --- E2["GDELT(FIPS10-4)"] --- E3["Google News按国检索"]
    end
    L1 -->|"HTTP/SSE"| L2
    L2 --> L3
    L3 -->|"JPA"| L4
    L5 -->|"入库"| L4
'''

figs['图2_2'] = '''erDiagram
    COUNTRY ||--o{ NEWS : "包含"
    NEWS }o--o| NEWS_EVENT : "归入"
    USER ||--o{ USER_BOOKMARK : "收藏"
    USER_BOOKMARK }o--|| NEWS : "指向"
    USER ||--o{ USER_FOLLOW : "订阅"
    NEWS ||--o{ DAILY_BRIEFING : "汇总入"
    NEWS ||--o{ WEEKLY_BRIEFING : "汇总入"
    FETCH_ROUND ||--o{ NEWS : "产出"
    COUNTRY {
        string code PK
        string name
        string continent
    }
    NEWS {
        bigint id PK
        string title UK
        string tag
        string severity
        blob embedding
        bigint event_id FK
    }
    NEWS_EVENT {
        bigint id PK
        string title
        string center
        int member_count
    }
    USER {
        bigint id PK
        string username UK
        string password_hash
        string role
    }
    USER_BOOKMARK {
        bigint id PK
        bigint user_id FK
        bigint news_id FK
    }
    USER_FOLLOW {
        bigint id PK
        bigint user_id FK
        string target_type
        string target_value
    }
    DAILY_BRIEFING {
        bigint id PK
        date briefing_date
        string country_code FK
    }
    WEEKLY_BRIEFING {
        bigint id PK
        int week_no
        string country_code FK
    }
    FETCH_ROUND {
        bigint id PK
        datetime started_at
        int rss_added
        int gdelt_added
    }
'''

figs['图2_3'] = '''sequenceDiagram
    autonumber
    participant U as 用户
    participant F as 前端
    participant A as AuthController
    participant D as MySQL/Security
    U->>F: 输入用户名/口令/验证码
    F->>A: POST /api/auth/login
    A->>D: BCrypt校验口令散列
    D-->>A: 返回用户记录与角色
    A-->>F: 签发会话令牌(ROLE_USER/ADMIN)
    F-->>U: 令牌写入请求头,跳转主界面
    Note over A,D: 口令仅存BCrypt自适应散列,不可逆
'''

figs['图2_4'] = '''sequenceDiagram
    autonumber
    participant U as 用户
    participant W as WorldMap组件
    participant N as NewsController
    participant D as MySQL
    U->>W: 打开首页
    W->>N: GET /api/news(按国家分组)
    N->>D: 查询is_active并按country_id聚合
    D-->>N: 返回分组统计结果
    N-->>W: 返回JSON
    W->>W: 计算各国条目数与最高严重度,渲染筹码条
    U->>W: 滚轮缩放/WASD
    W->>W: 按zoomLevel切换三级LOD
    U->>W: 点击国家/条目
    W-->>U: 聚焦或弹出详情档案卡
'''

figs['图4_1'] = '''flowchart TD
    S([开始]) --> IN["输入账号/口令"]
    IN --> CAP{"验证码校验"}
    CAP -->|失败| REJ["拒绝登录并返回错误提示"]
    CAP -->|通过| Q["查库比对BCrypt散列"]
    Q --> OK{"校验通过?"}
    OK -->|否| REJ
    OK -->|是| TOKEN["按role签发令牌<br/>ROLE_USER/ROLE_ADMIN"]
    TOKEN --> SESS["写入会话"]
    SESS --> RES["访问受保护资源"]
    RES --> CHK{"角色校验"}
    CHK -->|ADMIN| ADMIN["管理接口/api/admin/**"]
    CHK -->|USER| USER["普通用户接口"]
    CHK -->|越权| E403["403 Forbidden"]
'''

figs['图4_2'] = '''flowchart TD
    A["媒体源直连RSS"] --> C["8秒节流·429递增熔断·游标轮转"]
    B["GDELT(FIPS10-4)"] --> C
    D["Google News按国检索"] --> C
    C --> E["文本清洗"]
    E --> F["国家归属推断"]
    F --> G["标题唯一去重"]
    G --> H["三道漏斗分类"]
    H --> H1["词面关键词正则"]
    H1 --> H2["kNN向量投票"]
    H2 --> H3["LLM兜底"]
    H3 --> I["写入news表"]
    I --> J["触发事件聚类"]
    J --> K["SSE推送前端"]
'''

figs['图4_3'] = '''flowchart TD
    S["新报道条目"] --> E["提取标题词面+MiniLM384维向量"]
    E --> P["词面通道:加权overlap,下限0.30"]
    E --> V["向量通道:余弦相似度,强并0.82/中等0.72"]
    P --> F{"双通道融合判定"}
    V --> F
    F -->|相似| M["并入既有事件"]
    F -->|不相似| N["新建事件"]
    M --> SEC["主题分节0.50"]
    N --> SEC
    SEC --> ALIGN["跨事件对齐0.78"]
    ALIGN --> TREE["事件树+时间线"]
'''

figs['图4_4'] = '''flowchart TD
    A["加载GeoJSON"] --> B["装配大洲/国家多边形"]
    B --> C["绑定新闻数据"]
    C --> D["读取roam事件zoomLevel"]
    D --> E1["WORLD:大洲标签+洲级汇总"]
    D --> E2["CONTINENT:国家名+新闻筹码条"]
    D --> E3["COUNTRY:国家级新闻标名"]
    E1 --> F["筹码条高度编码数量·颜色编码严重度"]
    E2 --> F
    E3 --> F
    F --> G["国家聚焦:按面积自适应缩放"]
    G --> H["情报框:悬停刷新该国概览"]
    H --> I["点击条目弹出详情档案卡"]
'''

for name, code in figs.items():
    with open(os.path.join(OUT, name + '.mmd'), 'w', encoding='utf-8') as f:
        f.write(code)
print('written', len(figs), 'mmd files')
for n in figs:
    print(' ', n)
