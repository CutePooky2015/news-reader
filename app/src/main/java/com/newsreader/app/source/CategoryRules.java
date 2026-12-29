package com.newsreader.app.source;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 分类内容规则：
 * 体育按「欧洲足球-中国足球-其他足球-篮球-奥运/亚运-赛车-网球-其他体育」分档并过滤马拉松；
 * 汽车过滤鸿蒙智行相关；娱乐只保留电影/音乐为主的内容。
 */
public final class CategoryRules {
    private CategoryRules() {
    }

    // ---------------- 体育 ----------------
    private static final String[] EURO_FOOTBALL = {
            "英超", "西甲", "意甲", "德甲", "法甲", "欧冠", "欧联", "欧协", "欧洲杯", "欧国联",
            "皇马", "皇家马德里", "巴萨", "巴塞罗那", "马竞", "马德里竞技", "利物浦", "曼联",
            "曼城", "阿森纳", "切尔西", "热刺", "纽卡斯尔", "阿斯顿维拉", "拜仁", "多特蒙德",
            "勒沃库森", "莱比锡", "尤文", "国米", "国际米兰", "ac米兰", "那不勒斯", "罗马",
            "拉齐奥", "巴黎圣日耳曼", "大巴黎", "姆巴佩", "哈兰德", "萨拉赫", "凯恩",
            "贝林厄姆", "维尼修斯", "亚马尔", "莱万", "五大联赛", "欧战"
    };

    private static final String[] CHINA_FOOTBALL = {
            "国足", "中国男足", "中国女足", "男足国家队", "女足国家队", "中国国家队", "世预赛",
            "18强赛", "12强赛", "中超", "中甲", "中乙", "中冠", "足协", "中国足球", "武磊",
            "亚洲杯", "上海海港", "上海申花", "山东泰山", "北京国安", "成都蓉城", "天津津门虎",
            "青岛海牛", "长春亚泰", "浙江队", "梅州客家", "深圳新鹏城", "留洋", "国青", "国少"
    };

    private static final String[] GENERAL_FOOTBALL = {
            "足球", "世界杯", "世俱杯", "美洲杯", "亚冠", "转会", "梅西", "c罗", "利雅得",
            "迈阿密国际", "沙特联", "美职联", "金球奖", "足坛", "射手榜", "门将", "点球",
            "任意球", "乌龙球", "德比", "欧预赛", "男足", "女足"
    };

    private static final String[] BASKETBALL = {
            "篮球", "nba", "cba", "wcba", "湖人", "勇士", "詹姆斯", "库里", "杜兰特", "火箭",
            "篮网", "快船", "凯尔特人", "掘金", "雄鹿", "太阳队", "独行侠", "雷霆", "森林狼",
            "尼克斯", "热火", "公牛", "季后赛", "全明星", "扣篮", "三分球", "篮板", "男篮",
            "女篮", "姚明", "易建联", "杨瀚森", "崔永熙", "曾凡博", "常规赛mvp"
    };

    private static final String[] OLYMPIC = {
            "奥运", "冬奥", "残奥", "亚运", "亚冬", "全运", "大运", "世锦赛", "金牌", "奖牌", "火炬"
    };

    private static final String[] RACING = {
            "f1", "赛车", "方程式", "维斯塔潘", "汉密尔顿", "法拉利", "迈凯伦", "梅赛德斯",
            "红牛车队", "勒克莱尔", "诺里斯", "皮亚斯特里", "拉力赛", "motogp", "摩托gp",
            "纳斯卡", "印第赛车", "卡丁车", "赛车场"
    };

    private static final String[] TENNIS = {
            "网球", "温网", "美网", "法网", "澳网", "atp", "wta", "德约", "纳达尔", "费德勒",
            "阿尔卡拉斯", "辛纳", "兹维列夫", "梅德韦杰夫", "郑钦文", "大满贯", "破发", "抢七", "红土"
    };

    private static final String[] MARATHON = {"马拉松", "半马", "全马"};

    public static int sportsPriority(String text) {
        String s = text == null ? "" : text.toLowerCase(Locale.ROOT);
        if (containsAny(s, EURO_FOOTBALL)) {
            return 0;
        }
        if (containsAny(s, CHINA_FOOTBALL)) {
            return 1;
        }
        if (containsAny(s, BASKETBALL)) {
            return 3;
        }
        if (containsAny(s, OLYMPIC)) {
            return 4;
        }
        if (containsAny(s, RACING)) {
            return 5;
        }
        if (containsAny(s, TENNIS)) {
            return 6;
        }
        if (containsAny(s, GENERAL_FOOTBALL)) {
            return 2;
        }
        return 7;
    }

    public static boolean isMarathon(String text) {
        String s = text == null ? "" : text.toLowerCase(Locale.ROOT);
        return containsAny(s, MARATHON);
    }

    // ---------------- 汽车 ----------------
    private static final String[] HARMONY_AUTO = {"鸿蒙智行", "问界", "智界", "享界", "尊界", "尚界"};

    public static boolean isHarmonyAuto(String text) {
        String s = text == null ? "" : text.toLowerCase(Locale.ROOT);
        return containsAny(s, HARMONY_AUTO);
    }

    // ---------------- 娱乐 ----------------
    private static final Pattern ENT_INCLUDE = Pattern.compile(
            "(电影|影片|新片|定档|上映|票房|导演|影评|首映|预告|银幕|院线|好莱坞|奥斯卡|戛纳|威尼斯|"
                    + "电影节|音乐|歌手|专辑|演唱会|歌曲|单曲|乐队|金曲|音乐节|演奏|钢琴|小提琴|交响|"
                    + "舞台剧|话剧|音乐剧|演出|作曲|作词|剧场|戏曲|民乐|巡演|唱|配乐)");
    private static final Pattern ENT_EXCLUDE = Pattern.compile(
            "(短剧|微短剧|偶像剧|电视剧|剧集|热播|综艺|真人秀|恋综|古装|仙侠|甜宠|霸总|网剧|新剧|追剧|"
                    + "春晚|节目|生图|恋[情爱]|孕肚|二胎|产子|生子|离婚|出轨|绯闻|塌房|开盒|被捕|拘留|"
                    + "离世|病逝|去世)");

    public static boolean isEntertainment(String title) {
        if (title == null) {
            return false;
        }
        String t = title.toLowerCase(Locale.ROOT);
        return ENT_INCLUDE.matcher(t).find() && !ENT_EXCLUDE.matcher(t).find();
    }

    // ---------------- 统一入口 ----------------
    public static List<RawArticle> apply(String category, List<RawArticle> list) {
        List<RawArticle> out = new ArrayList<>();
        if (list == null) {
            return out;
        }
        for (RawArticle a : list) {
            if (a == null) {
                continue;
            }
            String text = (a.title == null ? "" : a.title) + " " + (a.summary == null ? "" : a.summary)
                    + " " + (a.tags == null ? "" : a.tags);
            if ("体育".equals(category)) {
                if (isMarathon(text)) {
                    continue;
                }
                a.priority = sportsPriority(text);
            } else if ("汽车".equals(category)) {
                if (isHarmonyAuto(text)) {
                    continue;
                }
            } else if ("娱乐".equals(category)) {
                if (!isEntertainment(a.title)) {
                    continue;
                }
            }
            out.add(a);
        }
        return out;
    }

    private static boolean containsAny(String text, String[] tokens) {
        for (String t : tokens) {
            if (text.contains(t)) {
                return true;
            }
        }
        return false;
    }
}
