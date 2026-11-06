package com.mohong.newsmap.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * NewsFetchService.detectTag 单元测试。
 * 覆盖七类关键词分类、优先级顺序与误伤边界（带空格的关键词）。
 */
class NewsFetchServiceDetectTagTest {

    // ============ 七类基础命中 ============

    @Test
    @DisplayName("科技：semiconductor / AI+chip / 中文关键词")
    void techKeywords() {
        assertEquals("TECH", NewsFetchService.detectTag("New semiconductor plant opens in Texas"));
        assertEquals("TECH", NewsFetchService.detectTag("Tech giants unveil new AI chip"));
        assertEquals("TECH", NewsFetchService.detectTag("人工智能产业迎来新一轮升级"));
    }

    @Test
    @DisplayName("防务：drone / military / nato")
    void defenseKeywords() {
        assertEquals("DEFENSE", NewsFetchService.detectTag("Drone strike reported near border region"));
        assertEquals("DEFENSE", NewsFetchService.detectTag("Military exercise begins amid tensions"));
        assertEquals("DEFENSE", NewsFetchService.detectTag("NATO allies agree on new defense posture"));
    }

    @Test
    @DisplayName("政治：president / election / sanction")
    void politicsKeywords() {
        assertEquals("POLITICS", NewsFetchService.detectTag("President signs new treaty at summit"));
        assertEquals("POLITICS", NewsFetchService.detectTag("Election results shift parliament balance"));
        assertEquals("POLITICS", NewsFetchService.detectTag("New sanctions package targets officials"));
    }

    @Test
    @DisplayName("卫生：vaccine / virus / hospital")
    void healthKeywords() {
        assertEquals("HEALTH", NewsFetchService.detectTag("Vaccine campaign expands to rural areas"));
        assertEquals("HEALTH", NewsFetchService.detectTag("Virus outbreak contained, hospital says"));
        assertEquals("HEALTH", NewsFetchService.detectTag("全国疫苗接种持续推进"));
    }

    @Test
    @DisplayName("能源：oil / solar / nuclear")
    void energyKeywords() {
        assertEquals("ENERGY", NewsFetchService.detectTag("Oil prices climb on supply concerns"));
        assertEquals("ENERGY", NewsFetchService.detectTag("Solar capacity hits record high"));
        assertEquals("ENERGY", NewsFetchService.detectTag("Nuclear plant restart approved"));
    }

    @Test
    @DisplayName("经济：trade / inflation / stock")
    void economyKeywords() {
        assertEquals("ECONOMY", NewsFetchService.detectTag("Trade deficit narrows in third quarter"));
        assertEquals("ECONOMY", NewsFetchService.detectTag("Inflation cools, stock market rallies"));
        assertEquals("ECONOMY", NewsFetchService.detectTag("贸易数据超出市场预期"));
    }

    @Test
    @DisplayName("兜底：无命中归 GENERAL")
    void generalFallback() {
        assertEquals("GENERAL", NewsFetchService.detectTag("Local bakery wins annual bread competition"));
        assertEquals("GENERAL", NewsFetchService.detectTag("Museum opens new exhibition this weekend"));
    }

    // ============ 优先级顺序（数组顺序即优先级） ============

    @Test
    @DisplayName("优先级：TECH 排在 DEFENSE 前")
    void techBeatsDefense() {
        // 同时命中科技与防务关键词时，TECH 优先（数组首位）
        assertEquals("TECH", NewsFetchService.detectTag("Military budget funds new semiconductor research"));
    }

    @Test
    @DisplayName("优先级：DEFENSE 排在 POLITICS 前")
    void defenseBeatsPolitics() {
        assertEquals("DEFENSE", NewsFetchService.detectTag("Defence minister quits amid sanction dispute"));
    }

    // ============ 误伤边界（带空格的关键词） ============

    @Test
    @DisplayName("' ai ' 需空格边界：maintain 不应误判为科技")
    void aiRequiresSpaceBoundary() {
        assertEquals("GENERAL", NewsFetchService.detectTag("Crews work to maintain the old bridge"));
    }

    @Test
    @DisplayName("'gas ' 需空格边界：GAZA 不应误判为能源（ceasefire 现在正确归 POLITICS）")
    void gasRequiresTrailingSpace() {
        assertEquals("POLITICS", NewsFetchService.detectTag("Gaza ceasefire talks enter second day"));
        assertEquals("GENERAL", NewsFetchService.detectTag("Gaza residents return to destroyed neighborhoods"));
    }

    @Test
    @DisplayName("'wind ' 需空格边界：window 不应误判为能源")
    void windRequiresTrailingSpace() {
        assertEquals("GENERAL", NewsFetchService.detectTag("Window shattered in downtown protest"));
    }

    // ============ 输入健壮性 ============

    @Test
    @DisplayName("空文本安全兜底为 GENERAL")
    void emptyTextFallsBack() {
        assertEquals("GENERAL", NewsFetchService.detectTag(""));
        assertEquals("GENERAL", NewsFetchService.detectTag(null));
    }

    // ============ 2026-11-05 标签体系扩展：SPORTS / ENTERTAINMENT / 航天入 TECH / 救援词 ============

    @Test
    @DisplayName("体育类：常见赛事词汇命中 SPORTS")
    void sportsKeywords() {
        assertEquals("SPORTS", NewsFetchService.detectTag("Champions League: Real Madrid advances to semifinals"));
        assertEquals("SPORTS", NewsFetchService.detectTag("Mohamed Salah scores in World Cup qualifier as Egypt end 92-year wait"));
        assertEquals("SPORTS", NewsFetchService.detectTag("全国联赛决赛下周开打，教练公布名单"));
    }

    @Test
    @DisplayName("体育词需空格边界：GOfT 不误命中 f1/nba 等")
    void sportsWordBoundaries() {
        assertEquals("GENERAL", NewsFetchService.detectTag("The keyboard is a great piece of hardware"));
        assertEquals("GENERAL", NewsFetchService.detectTag("Urban renewal across the county proceeds"));
    }

    @Test
    @DisplayName("娱乐类：影视音乐词汇命中 ENTERTAINMENT")
    void entertainmentKeywords() {
        assertEquals("ENTERTAINMENT", NewsFetchService.detectTag("New album from the singer tops charts worldwide"));
        assertEquals("ENTERTAINMENT", NewsFetchService.detectTag("Box office: the movie breaks records"));
        assertEquals("ENTERTAINMENT", NewsFetchService.detectTag("Netflix renews drama for another season"));
    }

    @Test
    @DisplayName("航天词并入 TECH：火箭/卫星/太空任务归科技")
    void aerospaceGoesToTech() {
        assertEquals("TECH", NewsFetchService.detectTag("Japan's flagship H3 rocket returns to flight"));
        assertEquals("TECH", NewsFetchService.detectTag("NASA plans lunar mission for next year"));
    }

    @Test
    @DisplayName("政治/经济救援词：停火/G7/IPO/央行不再落入 GENERAL")
    void rescueKeywords() {
        assertEquals("POLITICS", NewsFetchService.detectTag("China Confirms Talks With Russia, US at G7 meeting"));
        assertEquals("ECONOMY", NewsFetchService.detectTag("Jio set to file for IPO as investor demand surges"));
        assertEquals("ECONOMY", NewsFetchService.detectTag("Central bank holds interest rate steady"));
    }

    @Test
    @DisplayName("优先级：硬新闻类先于体育命中（世界杯安全事务归防务）")
    void hardNewsBeatsSports() {
        assertEquals("DEFENSE", NewsFetchService.detectTag("Troops deployed to guard World Cup venues"));
    }

    // ============ 2026-11-05 第二批：DISASTER / JUSTICE ============

    @Test
    @DisplayName("灾害类：地震/洪水/飓风等命中 DISASTER")
    void disasterKeywords() {
        assertEquals("DISASTER", NewsFetchService.detectTag("Magnitude 6.2 earthquake strikes coastal region"));
        assertEquals("DISASTER", NewsFetchService.detectTag("Wildfire forces evacuation of thousands"));
        assertEquals("DISASTER", NewsFetchService.detectTag("台风登陆南部沿海，数万人紧急撤离"));
    }

    @Test
    @DisplayName("司法类：法院/起诉/判决等命中 JUSTICE")
    void justiceKeywords() {
        assertEquals("JUSTICE", NewsFetchService.detectTag("Court rules against agency in landmark case"));
        assertEquals("JUSTICE", NewsFetchService.detectTag("Prosecutor announces charges in corruption probe"));
        assertEquals("JUSTICE", NewsFetchService.detectTag("检察官对涉案高管正式起诉"));
    }

    @Test
    @DisplayName("边界：clinical trial 归 HEALTH，space probe 归 TECH")
    void justiceWordConflicts() {
        assertEquals("HEALTH", NewsFetchService.detectTag("New clinical trial shows promising cancer results"));
        assertEquals("TECH", NewsFetchService.detectTag("Space probe sends first images from deep space"));
    }

    @Test
    @DisplayName("优先级：防务先于灾害（洪水中的军事救援仍归防务）")
    void defenseBeatsDisaster() {
        assertEquals("DEFENSE", NewsFetchService.detectTag("Military deployed for flood rescue operations"));
    }

    // ============ 2026-11-05 第三批：词边界正则重写后的回归 ============

    @Test
    @DisplayName("词边界修复：标题开头的 AI/NBA/Gas 不再漏匹配（旧 ' kw ' 写法的盲区）")
    void titleStartKeywordsNowMatch() {
        assertEquals("SPORTS", NewsFetchService.detectTag("NBA Finals schedule announced"));
        assertEquals("TECH", NewsFetchService.detectTag("AI regulation passes Senate committee"));
        assertEquals("ENERGY", NewsFetchService.detectTag("Gas pipeline explosion in Texas"));
        assertEquals("ECONOMY", NewsFetchService.detectTag("IPO filing delayed amid market turmoil"));
    }

    @Test
    @DisplayName("词边界修复：important/marketing/coupon 不再被子串误伤")
    void substringFalsePositivesFixed() {
        assertEquals("GENERAL", NewsFetchService.detectTag("It is important to note the deadline"));
        assertEquals("GENERAL", NewsFetchService.detectTag("New marketing campaign launches next month"));
        assertEquals("GENERAL", NewsFetchService.detectTag("Shoppers clip coupon for weekend sales"));
    }

    @Test
    @DisplayName("优先级调整：SPORTS 提到 JUSTICE 前，'on court during match' 归体育")
    void sportsBeatsJusticeOnCourt() {
        assertEquals("SPORTS", NewsFetchService.detectTag("Player collapses on court during match"));
    }

    @Test
    @DisplayName("标点后边界：句末 gas/ipo 也能命中（旧 ' gas ' 写法遇标点漏匹配）")
    void punctuationTrailingKeywords() {
        assertEquals("ENERGY", NewsFetchService.detectTag("Europe scrambles for alternative gas."));
        assertEquals("POLITICS", NewsFetchService.detectTag("Gaza ceasefire talks enter second day."));
    }

    // ============ 补词：真实 GENERAL 样本里缺的关键词 ============

    @Test
    @DisplayName("补词：选举类动词、零售/财报、感染、军事行动、司法丑闻")
    void expandedKeywordsCatchRealSamples() {
        assertEquals("POLITICS", NewsFetchService.detectTag(
                "Mississippi Democrat Scott Colom pulls further ahead in vote tally"));
        assertEquals("ECONOMY", NewsFetchService.detectTag(
                "Major Australian retailer David Jones folds after 188 years"));
        assertEquals("HEALTH", NewsFetchService.detectTag(
                "Indonesia records 401,586 respiratory infection cases"));
        assertEquals("DEFENSE", NewsFetchService.detectTag(
                "Passenger plane diverted after bomb threat on board"));
        assertEquals("JUSTICE", NewsFetchService.detectTag(
                "Nidec scandal exposes limits of corporate reform"));
    }

    @Test
    @DisplayName("补词：词干匹配覆盖派生形（bombing/subsidies/legislation/athletes/bankruptcy）")
    void expandedStemKeywordsCoverDerivatives() {
        assertEquals("DEFENSE", NewsFetchService.detectTag("Bombings reported near the border"));
        assertEquals("ECONOMY", NewsFetchService.detectTag("Farm subsidies face budget review"));
        assertEquals("POLITICS", NewsFetchService.detectTag("Legislation advances in the lower house"));
        assertEquals("SPORTS", NewsFetchService.detectTag("Athletes boycott the championship opener"));
        assertEquals("ECONOMY", NewsFetchService.detectTag("Airline files for bankruptcy protection"));
    }
}
