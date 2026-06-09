/* css/js/api.js - 核心地理计算 */

// 全局上下文变量显式声明
var myChart;
var geoJsonData;
var countryFontSizeRegions = [];
var countryCenters = {};

// 统一的大洲及视口配置矩阵
var continents = {
    'asia': { name: '亚洲', center: [100, 30], zoom: 2.5 },
    'europe': { name: '欧洲', center: [15, 50], zoom: 3.5 },
    'africa': { name: '非洲', center: [20, 10], zoom: 2.2 },
    'northamerica': { name: '北美洲', center: [-100, 40], zoom: 2.0 },
    'southamerica': { name: '南美洲', center: [-60, -15], zoom: 2.2 },
    'oceania': { name: '大洋洲', center: [135, -25], zoom: 2.5 },
    'antarctica': { name: '南极洲', center: [0, -70], zoom: 2.0 }
};

// 大写化对齐字典，防止业务层索引击穿
var countryToContinentMap = {
    'CHINA': 'asia',
    'RUSSIA': 'asia',
    'USA': 'northamerica'
};

/**
 * 精密计算国家几何能级与标签自适应字号
 */
function calculateCountryLevels() {
    if (!geoJsonData || !geoJsonData.features) return;
    var countryAreas = [];

    geoJsonData.features.forEach(function(feature) {
        if (!feature.properties) return;
        var name = feature.properties.name;
        if (!name) return;

        // 【核心修复 1】强制转换为全大写
        name = name.toUpperCase();
        // ✨ 新增这一行：将大写名称真正写回 ECharts 的底层数据源中！
        feature.properties.name = name; 

        var area = 0;
        var geom = feature.geometry;
        var center = null;

        if (feature.properties.cp) {
            center = feature.properties.cp;
        }

        if (geom && geom.coordinates) {
            if (geom.type === 'Polygon') {
                var exteriorRing = geom.coordinates[0];
                area = calculatePolygonArea(exteriorRing);
                if (!center) center = calculatePolygonCentroid(exteriorRing);
            } else if (geom.type === 'MultiPolygon') {
                var maxArea = 0;
                geom.coordinates.forEach(function(polygon) {
                    if (!polygon || !polygon[0]) return;
                    var pArea = calculatePolygonArea(polygon[0]);
                    area += pArea;
                    
                    if (pArea > maxArea && !feature.properties.cp) {
                        maxArea = pArea;
                        center = calculatePolygonCentroid(polygon[0]);
                    }
                });
            }
        }

        countryAreas.push({ name: name, area: area });
        countryCenters[name] = center || [0, 0];
    });

    countryAreas.sort(function(a, b) { return a.area - b.area; });

    var len = countryAreas.length;
    var q1 = Math.floor(len * 0.2);
    var q2 = Math.floor(len * 0.4);
    var q3 = Math.floor(len * 0.6);
    var q4 = Math.floor(len * 0.8);

    countryFontSizeRegions = countryAreas.map(function(item, index) {
        var fontSize = 9;
        if (index >= q4) fontSize = 15;
        else if (index >= q3) fontSize = 13;
        else if (index >= q2) fontSize = 11;
        else if (index >= q1) fontSize = 9;
        else fontSize = 0; 

        return {
            name: item.name,
            label: { show: fontSize > 0, fontSize: fontSize }
        };
    });
    
    if (typeof buildBottomTicker === 'function') {
        buildBottomTicker();
    }
}

/**
 * 鞋带公式精密多边形面积计算 (返回绝对值)
 */
function calculatePolygonArea(coords) {
    if (!coords || coords.length < 3) return 0;
    var area = 0;
    var len = coords.length;
    for (var i = 0; i < len; i++) {
        var j = (i + 1) % len;
        area += coords[i][0] * coords[j][1];
        area -= coords[j][0] * coords[i][1];
    }
    return Math.abs(area / 2);
}

/**
 * 【重构】一阶矩积分几何重心算法代替粗暴均值，根治不规则地形标签偏移
 */
function calculatePolygonCentroid(coords) {
    if (!coords || coords.length < 3) return null;
    var cx = 0, cy = 0;
    var area = 0;
    var len = coords.length;

    for (var i = 0; i < len; i++) {
        var j = (i + 1) % len;
        var factor = (coords[i][0] * coords[j][1]) - (coords[j][0] * coords[i][1]);
        cx += (coords[i][0] + coords[j][0]) * factor;
        cy += (coords[i][1] + coords[j][1]) * factor;
        area += factor;
    }

    if (area === 0) return [coords[0][0], coords[0][1]]; // 扁平退化多边形安全兜底

    area = area * 3;
    return [cx / area, cy / area];
}

/**
 * 战术网络接入初始化（双通道降级重试机制）
 */
function initMap() {
    var chartDom = document.getElementById('worldMap');
    if (!chartDom) return;
    
    myChart = echarts.init(chartDom);

    var mapUrls = [
        'https://geo.datav.aliyun.com/areas_v3/bound/world.json',
        'https://cdn.jsdelivr.net/npm/echarts@4.9.0/map/json/world.json'
    ];

    var tryCount = 0;
    loadMapWithRetry();

    function loadMapWithRetry() {
        if (tryCount >= mapUrls.length) {
            loadSimpleMap();
            return;
        }
        $.ajax({
            url: mapUrls[tryCount], 
            dataType: 'json', 
            timeout: 10000,
            success: function(data) {
                geoJsonData = data;
                calculateCountryLevels();
                if (typeof startMap === 'function') {
                    startMap();
                }
            },
            error: function() {
                tryCount++;
                setTimeout(loadMapWithRetry, 300);
            }
        });
    }
}

/**
 * 离线局域网断网硬编码兜底数据集
 */
function loadSimpleMap() {
    geoJsonData = {
        type: 'FeatureCollection',
        features: [
            { type: 'Feature', properties: {name: 'CHINA', cp: [104, 35]}, geometry: { type: 'Polygon', coordinates: [[[73, 18], [135, 18], [135, 54], [73, 54], [73, 18]]] } },
            { type: 'Feature', properties: {name: 'RUSSIA', cp: [105, 60]}, geometry: { type: 'Polygon', coordinates: [[[30, 50], [180, 50], [180, 75], [30, 75], [30, 50]]] } },
            { type: 'Feature', properties: {name: 'USA', cp: [-95, 38]}, geometry: { type: 'Polygon', coordinates: [[[-125, 25], [-66, 25], [-66, 50], [-125, 50], [-125, 25]]] } }
        ]
    };
    calculateCountryLevels();
    if (typeof startMap === 'function') {
        startMap();
    }
}