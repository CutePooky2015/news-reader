package com.newsreader.app.source;

import com.newsreader.app.util.DateUtil;
import com.newsreader.app.util.HttpUtil;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 视频板块来源：央视视频（tv.cctv.com / v.cctv.com）、凤凰视频（v.ifeng.com）、网易视频（news/sports/tech.163.com 的视频链接）。
 * 西瓜视频页面为前端加密渲染并带反爬挑战，无法直接获取，故不纳入。
 */
public class VideoSource extends BaseSource {
    private static final Pattern CCTV_VIDEO = Pattern.compile(
            "^https?://(?:tv|v)\\.cctv\\.com/\\d{4}/\\d{2}/\\d{2}/VIDE[A-Za-z0-9]+\\.shtml$");
    private static final Pattern IFENG_VIDEO = Pattern.compile("^(https?:)?//v\\.ifeng\\.com/c/([A-Za-z0-9]+)$");
    private static final Pattern NETEASE_VIDEO = Pattern.compile("^(?:https?:)?//(?:www\\.)?163\\.com/video/(V[A-Za-z0-9]+)\\.html.*$");
    private static final Pattern NETEASE_REL = Pattern.compile("^/video/(V[A-Za-z0-9]+)\\.html.*$");
    private static final Pattern DATE_IN_URL = Pattern.compile("/(\\d{4})/(\\d{2})/(\\d{2})/");
    private static final Pattern AUTOHOME_VIDEO = Pattern.compile(
            "^https?://v\\.autohome\\.com\\.cn/v-\\d+\\.html.*$");

    @Override
    public String name() {
        return "视频";
    }

    @Override
    public boolean supports(String category) {
        return "视频".equals(category);
    }

    @Override
    public List<RawArticle> fetch(String category) {
        Map<String, RawArticle> map = new LinkedHashMap<>();
        fetchCctv(category, map);
        fetchIfeng(category, map);
        fetchNetEase(category, map);
        fetchAutohomeVideo(category, map);
        return new ArrayList<>(map.values());
    }

    /** 汽车之家视频（视频频道列表页中的 v-xxxx.html 视频条目）。 */
    private void fetchAutohomeVideo(String category, Map<String, RawArticle> map) {
        long now = System.currentTimeMillis();
        try {
            Document doc = Jsoup.parse(HttpUtil.get("https://www.autohome.com.cn/video/", HttpUtil.UA_PC));
            int count = 0;
            for (Element a : doc.select("a[href]")) {
                if (count >= 30) {
                    break;
                }
                String href = a.attr("href").trim();
                if (href.startsWith("//")) {
                    href = "https:" + href;
                }
                if (!AUTOHOME_VIDEO.matcher(href).matches()) {
                    continue;
                }
                String url = href.replaceAll("[?#].*$", "");
                if (map.containsKey(url)) {
                    continue;
                }
                String title = cleanTitle(a.text());
                if (title.length() < 6) {
                    title = cleanTitle(a.attr("title"));
                }
                if (title.length() < 6) {
                    continue;
                }
                RawArticle item = new RawArticle();
                item.title = title;
                item.url = url;
                item.source = "汽车之家";
                item.category = category;
                item.publishTime = now - (long) count * 19 * 60 * 1000L;
                item.cover = coverOf(a);
                map.put(url, item);
                count++;
            }
        } catch (Exception ignored) {
        }
    }

    private void fetchCctv(String category, Map<String, RawArticle> map) {
        String[] pages = {"https://tv.cctv.com/", "https://v.cctv.com/"};
        int count = 0;
        for (String pageUrl : pages) {
            if (count >= 120) {
                break;
            }
            try {
                Document doc = Jsoup.parse(HttpUtil.get(pageUrl));
                for (Element a : doc.select("a[href]")) {
                    if (count >= 120) {
                        break;
                    }
                    String href = a.attr("href").trim();
                    if (href.startsWith("//")) {
                        href = "https:" + href;
                    }
                    if (!CCTV_VIDEO.matcher(href).matches() || map.containsKey(href)) {
                        continue;
                    }
                    String title = cleanTitle(a.text());
                    if (title.length() < 6) {
                        title = cleanTitle(a.attr("title"));
                    }
                    if (title.length() < 6) {
                        continue;
                    }
                    RawArticle item = new RawArticle();
                    item.title = title;
                    item.url = href;
                    item.source = "央视视频";
                    item.category = category;
                    item.publishTime = dateFromUrl(href);
                    item.cover = coverOf(a);
                    map.put(href, item);
                    count++;
                }
            } catch (Exception ignored) {
            }
        }
    }

    private void fetchIfeng(String category, Map<String, RawArticle> map) {
        long now = System.currentTimeMillis();
        try {
            Document doc = Jsoup.parse(HttpUtil.get("https://v.ifeng.com/"));
            int count = 0;
            for (Element a : doc.select("a[href]")) {
                if (count >= 30) {
                    break;
                }
                String href = a.attr("href").trim();
                Matcher m = IFENG_VIDEO.matcher(href);
                if (!m.matches()) {
                    continue;
                }
                String full = href.startsWith("//") ? "https:" + href : href;
                String title = cleanTitle(a.text()).replaceAll("\\s*\\d{2}-\\d{2}\\s+\\d{2}:\\d{2}$", "").trim();
                if (title.length() < 8) {
                    title = cleanTitle(a.attr("title"));
                }
                if (title.length() < 8 || map.containsKey(full)) {
                    continue;
                }
                RawArticle item = new RawArticle();
                item.title = title;
                item.url = full;
                item.source = "凤凰视频";
                item.category = category;
                item.publishTime = now - (long) count * 21 * 60 * 1000L;
                item.cover = coverOf(a);
                map.put(full, item);
                count++;
            }
        } catch (Exception ignored) {
        }
    }

    private void fetchNetEase(String category, Map<String, RawArticle> map) {
        long now = System.currentTimeMillis();
        String[] pages = {"https://news.163.com/", "https://sports.163.com/", "https://tech.163.com/"};
        int count = 0;
        for (String pageUrl : pages) {
            if (count >= 50) {
                break;
            }
            try {
                Document doc = Jsoup.parse(HttpUtil.get(pageUrl));
                for (Element a : doc.select("a[href]")) {
                    if (count >= 50) {
                        break;
                    }
                    String href = a.attr("href").trim();
                    String full;
                    if (href.startsWith("/video/")) {
                        full = "https://www.163.com" + href.replaceAll("[?#].*$", "");
                    } else if (href.startsWith("//")) {
                        full = "https:" + href.replaceAll("[?#].*$", "");
                    } else {
                        full = href.replaceAll("[?#].*$", "");
                    }
                    boolean match = NETEASE_VIDEO.matcher(full).matches() || NETEASE_REL.matcher(href).matches()
                            || NETEASE_VIDEO.matcher(href).matches();
                    if (!match || map.containsKey(full)) {
                        continue;
                    }
                    if (!full.startsWith("http")) {
                        if (full.startsWith("//")) {
                            full = "https:" + full;
                        } else {
                            continue;
                        }
                    }
                    String title = cleanTitle(a.text());
                    if (title.length() < 8) {
                        title = cleanTitle(a.attr("title"));
                    }
                    if (title.length() < 8) {
                        continue;
                    }
                    RawArticle item = new RawArticle();
                    item.title = title;
                    item.url = full;
                    item.source = "网易视频";
                    item.category = category;
                    item.publishTime = now - (long) count * 17 * 60 * 1000L;
                    item.cover = coverOf(a);
                    map.put(full, item);
                    count++;
                }
            } catch (Exception ignored) {
            }
        }
    }

    private static String cleanTitle(String s) {
        if (s == null) {
            return "";
        }
        String t = s.replaceAll("\\s+", " ").trim();
        t = t.replaceAll("\\s*\\d+/\\d+$", "").trim();
        return t;
    }

    private static long dateFromUrl(String url) {
        Matcher m = DATE_IN_URL.matcher(url);
        if (m.find()) {
            long t = DateUtil.parse(m.group(1) + "-" + m.group(2) + "-" + m.group(3) + " 12:00");
            if (t > 0) {
                return t;
            }
        }
        return System.currentTimeMillis();
    }

    private static String coverOf(Element a) {
        Element img = a.selectFirst("img");
        if (img == null) {
            return "";
        }
        String src = img.attr("src").trim();
        if (src.isEmpty() || src.startsWith("data:")) {
            src = img.attr("data-src").trim();
        }
        if (src.startsWith("//")) {
            src = "https:" + src;
        }
        if (src.isEmpty() || src.startsWith("data:")) {
            return "";
        }
        // 常见懒加载属性里是真实图片地址，优先取含 jpg/png 的
        if (!src.matches(".*\\.(jpg|jpeg|png|webp).*") && !img.attr("data-src").isEmpty()) {
            String ds = img.attr("data-src").trim();
            if (ds.startsWith("//")) {
                ds = "https:" + ds;
            }
            if (!ds.isEmpty()) {
                src = ds;
            }
        }
        return src;
    }
}
