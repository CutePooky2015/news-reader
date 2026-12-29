package com.newsreader.app.source;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class CategoryRulesTest {

    @Test
    public void sportsPriorityOrdersByRequirement() {
        int euro = CategoryRules.sportsPriority("英超第19轮 利物浦3-1阿森纳");
        int china = CategoryRules.sportsPriority("国足公布新一期集训名单");
        int otherFootball = CategoryRules.sportsPriority("梅西梅开二度 迈阿密国际取胜");
        int basketball = CategoryRules.sportsPriority("NBA常规赛 湖人险胜勇士");
        int olympic = CategoryRules.sportsPriority("亚运会乒乓球男单决赛");
        int racing = CategoryRules.sportsPriority("F1赛车 维斯塔潘夺得杆位");
        int tennis = CategoryRules.sportsPriority("温网女单 郑钦文晋级");
        int other = CategoryRules.sportsPriority("斯诺克大师赛 丁俊晖晋级");
        assertEquals(0, euro);
        assertEquals(1, china);
        assertEquals(2, otherFootball);
        assertEquals(3, basketball);
        assertEquals(4, olympic);
        assertEquals(5, racing);
        assertEquals(6, tennis);
        assertEquals(7, other);
        assertTrue(euro < china && china < otherFootball && otherFootball < basketball
                && basketball < olympic && olympic < racing && racing < tennis && tennis < other);
    }

    @Test
    public void sportsFiltersMarathon() {
        List<RawArticle> list = new ArrayList<>();
        list.add(article("2026广州马拉松鸣枪开跑 两万名跑者齐聚", "体育"));
        list.add(article("英超焦点战 曼城客胜", "体育"));
        List<RawArticle> out = CategoryRules.apply("体育", list);
        assertEquals(1, out.size());
        assertEquals("英超焦点战 曼城客胜", out.get(0).title);
        assertEquals(0, out.get(0).priority);
    }

    @Test
    public void autoFiltersHarmonySmartDriving() {
        List<RawArticle> list = Arrays.asList(
                article("鸿蒙智行发布新车型 问界M9改款上市", "汽车"),
                article("比亚迪新平台发布 续航突破1000公里", "汽车"));
        List<RawArticle> out = CategoryRules.apply("汽车", list);
        assertEquals(1, out.size());
        assertTrue(out.get(0).title.contains("比亚迪"));
        assertTrue(CategoryRules.isHarmonyAuto("智界S7推出新版本"));
        assertTrue(CategoryRules.isHarmonyAuto("尊界S800上市"));
        assertFalse(CategoryRules.isHarmonyAuto("小鹏MONA交付"));
    }

    @Test
    public void entertainmentKeepsMovieAndMusicOnly() {
        assertTrue(CategoryRules.isEntertainment("18部新片集中定档 跨年档电影市场蓄势待发"));
        assertTrue(CategoryRules.isEntertainment("华晨宇音乐节自曝意外受伤"));
        assertTrue(CategoryRules.isEntertainment("2026贺岁档总票房破12亿元"));
        assertFalse(CategoryRules.isEntertainment("某偶像剧官宣开机 主演阵容曝光"));
        assertFalse(CategoryRules.isEntertainment("热门短剧上线三天播放破亿"));
        List<RawArticle> out = CategoryRules.apply("娱乐", Arrays.asList(
                article("影评：一部被低估的科幻电影", "娱乐"),
                article("某微短剧上线", "娱乐")));
        assertEquals(1, out.size());
    }

    private static RawArticle article(String title, String category) {
        RawArticle a = new RawArticle();
        a.title = title;
        a.url = "https://example.com/" + title.hashCode();
        a.source = "测试";
        a.category = category;
        return a;
    }
}
