var continents = {
    'asia': {name:'亚洲', center:[100, 30], zoom:2.5},
    'europe': {name:'欧洲', center:[15, 50], zoom:3.5},
    'africa': {name:'非洲', center:[20, 10], zoom:2.2},
    'northamerica': {name:'北美洲', center:[-100, 40], zoom:2.0},
    'southamerica': {name:'南美洲', center:[-60, -15], zoom:2.2},
    'oceania': {name:'大洋洲', center:[135, -25], zoom:2.5},
    'antarctica': {name:'南极洲', center:[0, -70], zoom:2.0}
};

// 用于将国家快捷映射到对应大洲的字典配置
var countryToContinentMap = {
    'CHINA': 'asia',
    'RUSSIA': 'asia',
    'USA': 'northamerica'
};

var mockNewsData = {
    // 【关键修复】：将这里的 China, Russia 统一改为全大写，与系统点击事件保持一致
    'CHINA': [
        { title: "前沿技术产业带全线升级，数智化转型取得突破性进展", time: "10分钟前", tag: "ECONOMY" },
        { title: "国际科技创新博览会在京隆重开幕，全球巨头联合参展", time: "1小时前", tag: "TECH" },
        { title: "新一轮清洁能源保障方案出台，西北超大型风光基地并网", time: "3小时前", tag: "ENERGY" }
    ],
    'RUSSIA': [
        { title: "跨境极地物流大通道货运量创历史新高，北极航道全面提速", time: "25分钟前", tag: "ECONOMY" },
        { title: "远东跨国经济合作区正式挂牌，多国联合投资全面落地", time: "2小时前", tag: "ECONOMY" }
    ],
    'USA': [
        { title: "会议纪要流出，市场对下季度核心流动性预期持平", time: "5分钟前", tag: "ECONOMY" },
        { title: "东海岸核心枢纽遭遇强对流气候，部分跨国航班与供应链调配受阻", time: "45分钟前", tag: "ENERGY" },
        { title: "科技巨头联合发布全新量子计算架构，运算效率迎来指数级攀升", time: "4小时前", tag: "TECH" }
    ]
};