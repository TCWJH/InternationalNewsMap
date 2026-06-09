// ==============================================
// ARKNIGHTS - PRTS INTELLIGENCE TERMINAL MAIN JS
// ==============================================

// --- [1] 安全音频播放核心函数 (提前至最顶层防调用死锁) ---
function safePlayAudio(selector) {
    try {
        var $audio = $(selector);
        // 严格检查：必须元素存在、且具备 HTML5 Audio 的 play 接口
        if ($audio && $audio.length && $audio[0] && typeof $audio[0].play === 'function') {
            $audio[0].currentTime = 0;
            var playPromise = $audio[0].play();
            if (playPromise !== undefined) {
                playPromise.catch(function(e) {
                    // 优雅降级：捕获并吞掉浏览器的“未交互前禁止自动播放”警告，不影响主线程
                    console.warn("PRTS AUDIO: 浏览器拦截了自动播放音效或音频流未加载完成");
                });
            }
        }
    } catch(e) {
        console.error("PRTS AUDIO: 音频内核播放异常:", e);
    }
}

// 2. 系统时间更新函数
function updateTime() {
    var now = new Date();
    var y = now.getFullYear();
    var m = (now.getMonth() + 1).toString().padStart(2, '0');
    var d = now.getDate().toString().padStart(2, '0');
    var h = now.getHours().toString().padStart(2, '0');
    var mm = now.getMinutes().toString().padStart(2, '0');
    var ss = now.getSeconds().toString().padStart(2, '0');
    $('#timeValue').text(y + '-' + m + '-' + d + ' ' + h + ':' + mm + ':' + ss);
}

// 3. 国家/区域选中后的数据渲染抽屉
// 3. 国家/区域选中后的数据渲染抽屉
function handleCountrySelection(countryName, filterTag = "ALL") {
    // ✨ 新增这一行防御：强制将所有传进来的国家名转为大写，确保绝对匹配
    countryName = countryName.toUpperCase();
    
    if (typeof countryCenters === 'undefined' || !countryCenters[countryName]) {
        console.warn("PRTS 终端提示: 暂无该区域坐标数据 -", countryName);
        return;
    }
    
    var coords = countryCenters[countryName];

    var newsItems = (typeof mockNewsData !== 'undefined' && mockNewsData[countryName]) ? mockNewsData[countryName] : [
        { title: "该区域实时双边经济贸易指标稳健，地缘供应链合作深化", time: "30分钟前", tag: "ECONOMY" },
        { title: "本土区域前沿数字基础设施扩容升级工程正式启动", time: "2小时前", tag: "TECH" }
    ];

    if (filterTag !== "ALL") {
        newsItems = newsItems.filter(item => item.tag === filterTag);
    }
    var count = newsItems.length;

    if (typeof myChart !== 'undefined' && myChart) {
        var pixelPos = myChart.convertToPixel('geo', coords);
        if (pixelPos) {
            $('#popupCountryName').text(countryName);
            $('#popupNewsCount').text(count);
            $('#mapPopup').css({ left: pixelPos[0] + 'px', top: pixelPos[1] + 'px' }).fadeIn(200);
        }
    }

    $('#panelCountryTitle').text(countryName);
    var $listContainer = $('#panelNewsList').empty();
    
    if (count === 0) {
        $listContainer.append(`<div style="color:#648096;font-size:12px;text-align:center;margin-top:30px;">该分类下暂无突发热点事件</div>`);
    } else {
        newsItems.forEach(function(item) {
            var tagStyle = item.tag === 'TECH' ? 'color:#00f0ff;border-color:rgba(0,240,255,0.3);background:rgba(0,240,255,0.1)' : '';
            var html = `
                <div class="news-item">
                    <span class="news-tag" style="${tagStyle}">${item.tag}</span>
                    <div class="news-item-title">${item.title}</div>
                    <div class="news-item-time">${item.time}</div>
                </div>
            `;
            $listContainer.append(html);
        });
    }

    $('#newsPanel').addClass('active');
}

// 4. 构建底部滚动跑马灯
function buildBottomTicker() {
    if (typeof mockNewsData === 'undefined') return;
    var $ticker = $('#bottomTicker');
    if (!$ticker.length) return; // 容错防御
    
    $ticker.empty();

    Object.keys(mockNewsData).forEach(function(country) {
        if (!mockNewsData[country]) return;
        mockNewsData[country].forEach(function(news) {
            // 补充 tabindex="0" 让跑马灯项目也能被键盘访问
            var $node = $(`<span class="ticker-node-item" data-country="${country}" style="cursor: pointer;" tabindex="0">${news.title} (${country})</span>`);
            var $wrapper = $('<div class="ticker-news-node"></div>').append($node);
            $ticker.append($wrapper);
        });
    });

    $('.ticker-node-item').off('click').on('click', function(e) {
        e.stopPropagation();
        var targetCountry = $(this).data('country'); 
        if (!targetCountry) return;

        var normalizedKey = targetCountry.toUpperCase();
        
        if (typeof countryToContinentMap === 'undefined' || typeof isGlobalView === 'undefined') return;
        var targetContinentKey = countryToContinentMap[normalizedKey];

        if (isGlobalView && targetContinentKey) {
            if (typeof triggerViewportSwitch === 'function') {
                triggerViewportSwitch(targetContinentKey);
            }
        }

        setTimeout(function() {
            var currentActiveTag = $('.filter-node.active').data('tag') || 'ALL';
            handleCountrySelection(targetCountry, currentActiveTag);
        }, 450);
    });
}

// 5. 关闭所有浮动面板
function hideAllPanels() {
    $('#mapPopup').fadeOut(150);
    $('#newsPanel').removeClass('active');
}

// ==============================================
// 统一生命周期管理：文档就绪事件
// ==============================================
$(document).ready(function() {
    
    // --- [1] 初始化基础时钟与定时器 ---
    updateTime();
    setInterval(updateTime, 1000);
    
    // --- [2] 地图与视图控制按钮绑定 ---
    $('#resetMap').click(function() {
        if (typeof isGlobalView !== 'undefined' && !isGlobalView) {
            if (typeof goBackToGlobal === 'function') goBackToGlobal();
        } else if (typeof myChart !== 'undefined' && myChart) {
            if (typeof showGlobalView === 'function') showGlobalView();
        }
    });

    $('#closePanelBtn').click(function() {
        hideAllPanels();
    });

    // --- [3] 分类过滤器点击事件 ---
    $('.filter-node').click(function() {
        $('.filter-node').removeClass('active');
        $(this).addClass('active');
        
        var selectedTag = $(this).data('tag');
        var activeCountry = $('#panelCountryTitle').text();
        
        if ($('#newsPanel').hasClass('active') && activeCountry && typeof countryCenters !== 'undefined') {
            var matchedName = Object.keys(countryCenters).find(k => k.toUpperCase() === activeCountry);
            if (matchedName) {
                handleCountrySelection(matchedName, selectedTag);
            }
        }
    });

    // --- [4] 宏观视角切换按钮 ---
    $('.viewport-btn').click(function() {
        var targetRegion = $(this).data('viewport');
        if (targetRegion && typeof triggerViewportSwitch === 'function') {
            triggerViewportSwitch(targetRegion);
        }
    });

    // --- [5] 地图内核初始化 ---
    if (typeof initMap === 'function') {
        initMap(); // 初始化图表实例，内部包含 ajax 请求。
        // 【隐形优化】去除了这里同步执行的 startMap()，交由 ajax success 回调执行，彻底避免竞态异常。
    }

    // --- [6] PRTS 终端开机加载模拟 (明日方舟风格) ---
    function initArknightsLoading() {
        let progress = 0;
        const $percentText = $('#loadingPercent');
        const $fillBar = $('#loadingBarFill');
        const $loadingScreen = $('#arkLoading');
        const $a11yTrack = $('.ark-progress-track'); // 获取进度条的无障碍属性载体

        // 安全校验防御
        if (!$percentText.length || !$fillBar.length || !$loadingScreen.length) {
            console.warn("PRTS: Loading screen elements missing in DOM.");
            return;
        }

        const loadingInterval = setInterval(() => {
            let increment = Math.floor(Math.random() * 12) + 1;
            progress += increment;

            if (progress >= 100) {
                progress = 100;
                clearInterval(loadingInterval);
                
                $percentText.text(progress);
                $fillBar.css('width', progress + '%');
                $a11yTrack.attr('aria-valuenow', progress); // 【隐形优化】同步给屏幕阅读器

                // 满载停顿 600ms 后淡出
                setTimeout(() => {
                    safePlayAudio('#ark-open');

                    $loadingScreen.fadeOut(800, function() {
                        // 1. 直接从 DOM 中移除，彻底释放内存，防止遮挡
                        $loadingScreen.remove(); 
                        
                        // 2. 延迟执行 resize，确保布局已完全生效
                        setTimeout(() => {
                            if (typeof myChart !== 'undefined' && myChart && typeof myChart.resize === 'function') {
                                myChart.resize();
                            }
                        }, 100);
                    });
                }, 600); 
            } else {
                $percentText.text(progress);
                $fillBar.css('width', progress + '%');
                $a11yTrack.attr('aria-valuenow', progress); // 【隐形优化】实时同步进度
            }
        }, 60);
    }

    // 触发加载动画
    initArknightsLoading();

    // --- [7] 交互音效事件流安全绑定 ---
    $(document).on('mouseenter', '.reset-map-btn, .viewport-btn, .filter-node, .panel-close-btn, .ticker-node-item', function(){
        safePlayAudio('#ark-hover');
    });

    $(document).on('click', '.reset-map-btn, .viewport-btn, .filter-node, .ticker-node-item', function(){
        safePlayAudio('#ark-click');
    });

    // --- 【隐形优化】 响应键盘事件 ---
    // 由于标签使用的是 div 并赋予了 role="button"，这里补齐 Enter/Space 键触发点击的功能
    $(document).on('keydown', '.reset-map-btn, .viewport-btn, .filter-node, .panel-close-btn, .ticker-node-item', function(e) {
        if (e.key === 'Enter' || e.key === ' ') {
            e.preventDefault(); // 防止空格键使页面滚动
            $(this).click();
        }
    });

    // 侧边栏抽屉滑动音效监听
    var $newsPanel = $('#newsPanel');
    if ($newsPanel.length) {
        $newsPanel.off('webkitTransitionEnd transitionend').on('webkitTransitionEnd transitionend', function(e) {
            // 确保只响应外壳容器自身的 Transition，过滤掉子元素的冒泡干扰
            if (e.target === this) {
                if ($(this).hasClass('active')) {
                    safePlayAudio('#ark-open');
                } else {
                    safePlayAudio('#ark-close');
                }
            }
        });
    }

    // --- [8] UI 样式强化补丁注入 ---
    $('body').addClass('ark-font');
    $('.reset-map-btn, .viewport-btn, .filter-node, .panel-close-btn').addClass('ark-btn-hover ark-btn-active');
});