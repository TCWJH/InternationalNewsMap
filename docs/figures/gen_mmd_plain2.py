# -*- coding: utf-8 -*-
"""重写图1-4 与图4-1~4-4：竖向紧凑版式，适合 12~13cm 宽插入"""
import io, os
D = r"D:\PROGRAM\InternationalNewsMap\docs\figures"
F = {}

F["图1_4.mmd"] = """flowchart TD
    SYS["InternationalNewsMap 全球新闻地图系统"]
    subgraph G1[" "]
        direction LR
        M1["新闻采集<br/>三通道并行"] --- M2["智能分类<br/>词面到向量到模型"] --- M3["事件聚类<br/>词面与语义双通道"] --- M4["地图可视化<br/>三级 LOD"]
    end
    subgraph G2[" "]
        direction LR
        M5["简报服务<br/>每日与每周"] --- M6["数据分析<br/>概览趋势关联"] --- M7["用户服务<br/>收藏关注已读"] --- M8["管理与回放<br/>管理端与历史回看"]
    end
    SYS --> G1
    SYS --> G2
"""

F["图4_1.mmd"] = """flowchart TD
    A["输入账号, 口令与图形验证码"] --> B{"验证码校验"}
    B -->|"失败"| R["拒绝登录并提示"]
    B -->|"通过"| C["查库比对 BCrypt 散列"]
    C --> D{"口令正确"}
    D -->|"否"| R
    D -->|"是"| E["按 role 装配权限<br/>ROLE_USER 或 ROLE_ADMIN"]
    E --> F["写入会话, 可选记住我 7 天"]
    F --> G["访问受保护资源"]
    G --> H{"角色校验"}
    H -->|"ADMIN"| I["/api/admin/** 放行"]
    H -->|"USER"| J["普通接口放行"]
    H -->|"越权"| K["403 拒绝"]
"""

F["图4_2.mmd"] = """flowchart TD
    A1["媒体源直连 RSS"]
    A2["GDELT, FIPS 10-4"]
    A3["Google News 按国检索"]
    A1 --> C
    A2 --> C
    A3 --> C
    C["节流与熔断<br/>8 秒间隔, 429 递增冷却"] --> D["文本清洗<br/>去标签, 反转义, 截断"]
    D --> E["国家归属推断<br/>标题优先, 摘要兜底"]
    E --> F["按标题去重<br/>existsByTitle"]
    F --> G["三层分类"]
    G --> G1["关键词正则"]
    G1 --> G2["向量 kNN 投票, 5 邻居取 3 票"]
    G2 --> G3["模型兜底"]
    G3 --> H["写入 news_item"]
    H --> I["事件聚类"]
    I --> J["轮末 SSE 广播"]
"""

F["图4_3.mmd"] = """flowchart TD
    S["新报道入库"] --> E["提取标题词元与 384 维向量"]
    E --> P["词面通道<br/>加权重合度, 下限 0.30"]
    E --> V["向量通道<br/>0.82 直接并入, 0.72 起需词面佐证"]
    P --> F{"双通道融合判定"}
    V --> F
    F -->|"相似"| M["并入既有事件<br/>更新标题, 关键词与中心向量"]
    F -->|"不相似"| N["新建事件"]
    M --> SEC["主题分节 0.50"]
    N --> SEC
    SEC --> AL["跨事件对齐 0.78"]
    AL --> T["事件树与时间线"]
"""

F["图4_4.mmd"] = """flowchart TD
    A["加载 GeoJSON"] --> B["装配大洲与国家多边形"]
    B --> C["绑定新闻数据"]
    C --> D["监听 roam 事件"]
    D --> E1["WORLD: 大洲标签与洲级汇总"]
    D --> E2["CONTINENT: 国家名与筹码条"]
    D --> E3["COUNTRY: 国家级新闻标注"]
    E1 --> F
    E2 --> F
    E3 --> F
    F["筹码条高度编码数量, 颜色编码严重度"] --> G["国家聚焦: 按面积自适应缩放"]
    G --> H["情报框: 悬停刷新该国概览"]
    H --> I["点击条目弹出详情卡"]
"""

for name, text in F.items():
    io.open(os.path.join(D, name), "w", encoding="utf-8", newline="\n").write(text)
    print("wrote", name)
