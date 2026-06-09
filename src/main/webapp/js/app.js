/* css/js/app.js - 地图渲染与交互核心 */

var myChart;
const DEFAULT_ZOOM = 1.1;
const MIN_ZOOM = 0.4;
const MAX_ZOOM = 6;
const DEFAULT_CENTER = [0, 10];
var currentContinent = null;
var isGlobalView = true;
var resizeTimeout = null; // 【隐形优化】用于窗口缩放防抖的计时器

function triggerViewportSwitch(viewportKey) {
    isGlobalView = false;
    currentContinent = continents[viewportKey];
    showContinentView(currentContinent);
    $('#continentName').text(currentContinent.name);
    $('#continentIndicator').addClass('show');
    $('#resetMap').text('BACK');
    $('#currentScope').text(currentContinent.name + ' REGION');
}

function showGlobalView() {
    hideAllPanels(); 
    if (!myChart || !geoJsonData) return;

    echarts.registerMap('world', geoJsonData);

    var option = {
        backgroundColor: 'transparent',
        animationDurationUpdate: 1000, 
        animationEasingUpdate: 'cubicOut',
        geo: {
            map: 'world', roam: false, zoom: DEFAULT_ZOOM, center: DEFAULT_CENTER, silent: true, 
            scaleLimit: { min: MIN_ZOOM, max: MAX_ZOOM },
            label: { show: false, emphasis: { show: false } }, 
            itemStyle: {
                // 【核心修改】：地图底色变为暗灰，边框变为浅灰
                areaColor: 'rgba(20, 20, 20, 0.7)', 
                borderColor: 'rgba(255, 255, 255, 0.15)', 
                borderWidth: 1
            },
            emphasis: { disabled: true },
            regions: [] 
        },
        series: [
            {
                type: 'scatter', coordinateSystem: 'geo',
                data: [
                    { name: '亚洲', value: [100, 30], key: 'asia' },
                    { name: '欧洲', value: [15, 50], key: 'europe' },
                    { name: '非洲', value: [20, 10], key: 'africa' },
                    { name: '北美洲', value: [-100, 40], key: 'northamerica' },
                    { name: '南美洲', value: [-60, -15], key: 'southamerica' },
                    { name: '大洋洲', value: [135, -25], key: 'oceania' },
                    { name: '南极洲', value: [0, -70], key: 'antarctica' }
                ],
                symbol: 'circle', symbolSize: 140,
                itemStyle: { color: 'transparent', borderColor: 'transparent', borderWidth: 0 },
                label: {
                    show: true, formatter: '{b}', fontSize: 24, color: '#e0e0e0', fontWeight: 'bold',
                    textBorderColor: 'rgba(0, 0, 0, 0.8)', textBorderWidth: 8, letterSpacing: 6
                },
                emphasis: {
                    label: { fontSize: 26, color: '#4fc3f7', textBorderColor: 'rgba(0, 0, 0, 0.9)', textBorderWidth: 10, fontWeight: 'bold' }
                }
            }
        ]
    };
    
    myChart.setOption(option, false); 
    $('#currentScope').text('GLOBAL SYSTEM');
}

function showContinentView(continent) {
    hideAllPanels(); 
    if (!myChart || !geoJsonData) return;

    var option = {
        backgroundColor: 'transparent',
        animationDurationUpdate: 1000, 
        animationEasingUpdate: 'cubicOut',
        geo: {
            map: 'world', roam: false, zoom: continent.zoom, center: continent.center, silent: false, 
            label: {
                show: true, fontSize: 10, color: '#FFFFFF', textBorderColor: 'rgba(0, 0, 0, 0.8)', textBorderWidth: 2
            },
            itemStyle: {
                // 【核心修改】：大洲视图地图底色
                areaColor: 'rgba(26, 26, 26, 0.8)', 
                borderColor: 'rgba(255, 255, 255, 0.2)', 
                borderWidth: 1
            },
            emphasis: {
                disabled: false,
                // 【核心修改】：鼠标悬浮时变为冰蓝色高亮
                itemStyle: { areaColor: 'rgba(0, 195, 255, 0.15)', borderColor: '#00C3FF', borderWidth: 1.5 },
                label: { fontSize: 13, color: '#ffffff', textBorderColor: 'rgba(0, 0, 0, 0.8)', textBorderWidth: 3 }
            },
            regions: countryFontSizeRegions
        },
        series: [{ type: 'scatter', coordinateSystem: 'geo', data: [] }]
    };
    
    myChart.setOption(option, false); 
}

function handleResize() {
    if (!myChart) return;
    myChart.resize();
    if (!isGlobalView && $('#mapPopup').is(':visible')) {
        var activeCountry = $('#panelCountryTitle').text();
        var matchedName = Object.keys(countryCenters).find(k => k.toUpperCase() === activeCountry);
        if (matchedName) {
            var newPixel = myChart.convertToPixel('geo', countryCenters[matchedName]);
            if (newPixel) $('#mapPopup').css({ left: newPixel[0] + 'px', top: newPixel[1] + 'px' });
        }
    }
}

// ==========================================
// 【修正】将事件提取为独立函数，安全解绑
// ==========================================
function handleZrClick(params) {
    if (params.target) return; // 如果点击了具体元素（如散点、地图板块），则不触发背景逻辑
    if (!isGlobalView) goBackToGlobal();
}

function handleChartClick(params) {
    if (isGlobalView) {
        if (params.seriesType === 'scatter') {
            var continentKey = params.data.key;
            if (continentKey) {
                triggerViewportSwitch(continentKey);
            }
        }
    } else {
        if (params.componentType === 'geo' && params.name) {
            var activeTag = $('.filter-node.active').data('tag');
            if (typeof handleCountrySelection === 'function') {
                handleCountrySelection(params.name, activeTag);
            }
        }
    }
}

function startMap() {
    isGlobalView = true;
    showGlobalView();

    // 【隐形优化修正】只精确解除我们自己绑定的函数，绝不误杀 ECharts 底层路由器
    myChart.getZr().off('click', handleZrClick);
    myChart.off('click', handleChartClick);

    // 重新安全绑定
    myChart.getZr().on('click', handleZrClick);
    myChart.on('click', handleChartClick);

    // 窗口缩放防抖绑定
    window.removeEventListener('resize', debounceResize);
    window.addEventListener('resize', debounceResize);
}

function debounceResize() {
    clearTimeout(resizeTimeout);
    resizeTimeout = setTimeout(handleResize, 100);
}

function goBackToGlobal() {
    isGlobalView = true;
    currentContinent = null;
    showGlobalView();
    $('#continentIndicator').removeClass('show');
    $('#resetMap').text('RESET');
}