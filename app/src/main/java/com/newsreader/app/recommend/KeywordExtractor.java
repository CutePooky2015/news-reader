package com.newsreader.app.recommend;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 从新闻标题/正文/标签中提取 2~4 个代表性关键词（主角 + 场合/事件），用于「不显示此类新闻」。
 * 纯规则算法：实体词典 + 书名号/引号短语 + 英文/缩写词 + 中文高频短语统计，不使用任何模型。
 */
public final class KeywordExtractor {
    private KeywordExtractor() {
    }

    // 常见实体词典（体育/科技/财经/时政/娱乐/国家地区）
    private static final String[] LEXICON = {
            // 体育-足球
            "英超", "西甲", "意甲", "德甲", "法甲", "欧冠", "欧联", "欧洲杯", "世界杯", "世俱杯", "金球奖",
            "皇马", "巴萨", "马竞", "利物浦", "曼联", "曼城", "阿森纳", "切尔西", "热刺", "拜仁", "多特",
            "尤文", "国米", "AC米兰", "大巴黎", "姆巴佩", "哈兰德", "萨拉赫", "C罗", "梅西", "凯恩",
            "贝林厄姆", "维尼修斯", "亚马尔", "国足", "中超", "足协", "亚洲杯", "亚冠", "武磊", "世预赛",
            // 体育-篮球/综合
            "湖人", "勇士", "NBA", "CBA", "詹姆斯", "库里", "杜兰特", "姚明", "杨瀚森", "奥运", "冬奥",
            "亚运", "全运", "世锦赛", "F1", "赛车", "维斯塔潘", "汉密尔顿", "法拉利", "网球", "温网",
            "美网", "法网", "澳网", "郑钦文", "德约", "纳达尔", "阿尔卡拉斯", "斯诺克", "丁俊晖", "乒乓球",
            "羽毛球", "樊振东", "孙颖莎", "全红婵", "跳水", "游泳", "潘展乐",
            // 科技
            "苹果", "华为", "小米", "三星", "特斯拉", "比亚迪", "蔚来", "小鹏", "理想", "问界", "鸿蒙智行",
            "英伟达", "高通", "联发科", "台积电", "OpenAI", "DeepSeek", "谷歌", "微软", "亚马逊", "马斯克",
            "库克", "雷军", "余承东", "5G", "6G", "AI", "大模型", "机器人", "芯片", "半导体", "光刻机",
            "鸿蒙", "iPhone", "安卓", "Android", "ChatGPT", "豆包",
            // 财经
            "美联储", "鲍威尔", "央行", "降息", "加息", "黄金", "原油", "美元", "人民币", "汇率", "A股",
            "港股", "美股", "上证指数", "创业板", "科创板", "茅台", "宁德时代", "比特币", "以太坊", "关税",
            "贸易战", "IMF", "世界银行", "国债", "房价", "楼市",
            // 时政/国际
            "特朗普", "拜登", "普京", "泽连斯基", "内塔尼亚胡", "以色列", "伊朗", "俄罗斯", "乌克兰",
            "古巴", "美国", "中国", "日本", "韩国", "朝鲜", "印度", "欧盟", "北约", "联合国", "台湾",
            "香港", "澳门", "加沙", "哈马斯", "叙利亚", "委内瑞拉", "巴西", "英国", "法国", "德国",
            "意大利", "加拿大", "澳大利亚", "白宫", "国会", "国务卿", "外交部", "国防部",
            // 娱乐
            "电影", "票房", "影评", "导演", "演员", "歌手", "专辑", "演唱会", "音乐节", "好莱坞", "奥斯卡",
            "戛纳", "春节档", "贺岁档", "暑期档", "金鸡奖", "金马奖", "金像奖", "周杰伦", "刘德华",
            "沈腾", "华晨宇", "周迅", "王菲", "五月天"
    };

    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            "the", "a", "an", "of", "in", "on", "to", "for", "and", "or", "at", "by", "is", "are", "was",
            "were", "be", "with", "from", "vs", "new", "top", "pro", "plus", "app", "http", "https",
            "com", "www", "html", "shtml", "mp4"
    ));

    private static final String STOP_CHARS = "的了是在和将等为与被对也都就不有这那我你他她它们个中上下大小多少很可能会要说看来到把让给从向但而及或并且却还又再更最才只已曾正刚均一没无之其此所因如若虽即则于以年月日元万亿余";

    private static final Pattern LATIN = Pattern.compile("[A-Za-z][A-Za-z0-9.+\\-]{1,15}");
    private static final Pattern CHINESE_RUN = Pattern.compile("[\\u4e00-\\u9fa5]{2,}");
    private static final Pattern QUOTED = Pattern.compile("[《「“\"]([^》」”\"]{2,12})[》」”\"]");

    /**
     * @param title   新闻标题
     * @param content 正文或摘要、标签等（可含 HTML，内部会去标签）
     * @param tags    标签字段（逗号分隔）
     * @return 2~4 个关键词（按重要程度排序，首个通常为新闻主角）
     */
    public static List<String> extract(String title, String content, String tags) {
        String t = title == null ? "" : title.trim();
        String c = content == null ? "" : content.replaceAll("<[^>]+>", " ");
        String g = tags == null ? "" : tags.trim();
        String tLower = t.toLowerCase(Locale.ROOT);
        String cLower = c.toLowerCase(Locale.ROOT);
        String gLower = g.toLowerCase(Locale.ROOT);

        Map<String, Double> scores = new LinkedHashMap<>();

        // 1) 词典实体：标题权重最高，其次标签，再次正文出现次数
        for (String w : LEXICON) {
            String wl = w.toLowerCase(Locale.ROOT);
            double s = 0;
            if (tLower.contains(wl)) {
                s += 6 + w.length() * 0.5;
            }
            if (gLower.contains(wl)) {
                s += 4;
            }
            int cnt = count(cLower, wl);
            if (cnt > 0) {
                s += 1 + Math.min(cnt, 5) * 0.6;
            }
            if (s > 0) {
                add(scores, w, s);
            }
        }

        // 2) 书名号/引号短语（电影名、作品名等）
        Matcher qm = QUOTED.matcher(t);
        while (qm.find()) {
            String w = qm.group(1).trim();
            if (validPhrase(w)) {
                add(scores, w, 4.5);
            }
        }

        // 3) 英文/缩写词
        Matcher lm = LATIN.matcher(t);
        while (lm.find()) {
            String w = lm.group();
            if (w.length() >= 2 && !STOP_WORDS.contains(w.toLowerCase(Locale.ROOT))) {
                double s = 3.0 + (count(cLower, w.toLowerCase(Locale.ROOT)) > 0 ? 0.8 : 0);
                add(scores, w, s);
            }
        }

        // 4) 标题中文 N-gram 统计（2~4 字短语，结合正文出现次数）
        Matcher rm = CHINESE_RUN.matcher(t);
        while (rm.find()) {
            String run = rm.group();
            for (int len = 4; len >= 2; len--) {
                for (int i = 0; i + len <= run.length(); i++) {
                    String ng = run.substring(i, i + len);
                    if (!validPhrase(ng)) {
                        continue;
                    }
                    int tc = count(t, ng);
                    int cc = count(cLower, ng);
                    if (tc >= 1 && (tc >= 2 || cc >= 2 || ng.length() >= 3)) {
                        double s = tc * 1.8 + Math.min(cc, 8) * 0.8 + ng.length() * 0.3;
                        add(scores, ng, s);
                    }
                }
            }
        }

        // 5) 排序 + 去重叠，取 2~4 个
        List<Map.Entry<String, Double>> list = new ArrayList<>(scores.entrySet());
        Collections.sort(list, (a, b) -> {
            int cmp = Double.compare(b.getValue(), a.getValue());
            if (cmp != 0) {
                return cmp;
            }
            return Integer.compare(b.getKey().length(), a.getKey().length());
        });
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Double> e : list) {
            if (out.size() >= 4) {
                break;
            }
            String w = e.getKey();
            if (e.getValue() < 2.2 && !out.isEmpty()) {
                continue;
            }
            boolean overlap = false;
            for (String s : out) {
                if (s.contains(w) || w.contains(s)) {
                    overlap = true;
                    break;
                }
            }
            if (overlap) {
                continue;
            }
            out.add(w);
        }
        if (out.size() < 2 && !g.isEmpty()) {
            for (String tag : g.split("[,，、\\s]+")) {
                String k = sanitizeKeyword(tag);
                if (k.length() >= 2 && !out.contains(k) && out.size() < 2) {
                    out.add(k);
                }
            }
        }
        return out;
    }

    /**
     * 关键词仅允许汉字、数字（阿拉伯数字与罗马数字 Ⅰ-Ⅻ / ⅰ-ⅻ）和字母，
     * 其余标点、符号、空白一律去除。
     */
    public static String sanitizeKeyword(String w) {
        if (w == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(w.length());
        for (int i = 0; i < w.length(); i++) {
            char ch = w.charAt(i);
            boolean keep = (ch >= '\u4e00' && ch <= '\u9fa5')
                    || (ch >= 'A' && ch <= 'Z')
                    || (ch >= 'a' && ch <= 'z')
                    || (ch >= '0' && ch <= '9')
                    || (ch >= '\u2160' && ch <= '\u216B')
                    || (ch >= '\u2170' && ch <= '\u217B');
            if (keep) {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    private static boolean validPhrase(String w) {
        if (w == null || w.length() < 2 || w.length() > 12) {
            return false;
        }
        for (int i = 0; i < w.length(); i++) {
            if (STOP_CHARS.indexOf(w.charAt(i)) >= 0) {
                return false;
            }
        }
        return true;
    }

    private static void add(Map<String, Double> scores, String key, double value) {
        String k = sanitizeKeyword(key);
        if (k.length() < 2) {
            return;
        }
        Double old = scores.get(k);
        if (old == null || value > old) {
            scores.put(k, value);
        }
    }

    private static int count(String text, String sub) {
        if (text == null || sub == null || sub.isEmpty()) {
            return 0;
        }
        int n = 0;
        int idx = 0;
        while ((idx = text.indexOf(sub, idx)) >= 0) {
            n++;
            idx += sub.length();
        }
        return n;
    }
}
