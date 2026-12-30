package com.newsreader.app.source;

import com.newsreader.app.util.DateUtil;
import com.newsreader.app.util.HttpUtil;

import org.json.JSONArray;
import org.json.JSONObject;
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
 * 娱乐内容（只用于「综合新闻」少量补充）：以电影、电影解读、音乐为主，
 * 过滤短剧、偶像剧、电视剧等内容。来源：央视娱乐频道、网易娱乐、凤凰娱乐。
 */
public class EntertainmentSource extends BaseSource {
    private static final String CCTV_URL = "https://news.cctv.com/2019/07/gaiban/cmsdatainterface/page/ent_%d.jsonp?cb=news";
    private static final Pattern NE_ARTICLE = Pattern.compile("^https?://www\\.163\\.com/(dy|ent|news)/article/([A-Za-z0-9]+)\\.html.*$");
    private static final Pattern IFENG_LINK = Pattern.compile("^(https?:)?//[a-z0-9.]*ifeng\\.com/c/([A-Za-z0-9]+)$");

    @Override
    public String name() {
        return "娱乐";
    }

    @Override
    public List<RawArticle> fetch(String category) {
        Map<String, RawArticle> map = new LinkedHashMap<>();
        fetchCctv(category, map);
        fetchNetEase(map);
        fetchIfeng(map);
        return new ArrayList<>(map.values());
    }

    private void fetchCctv(String category, Map<String, RawArticle> map) {
        for (int page = 1; page <= 2; page++) {
            try {
                String raw = HttpUtil.get(String.format(CCTV_URL, page));
                int left = raw.indexOf('(');
                int right = raw.lastIndexOf(')');
                if (left < 0 || right <= left) {
                    continue;
                }
                JSONObject root = new JSONObject(raw.substring(left + 1, right));
                JSONObject data = root.optJSONObject("data");
                JSONArray list = data != null ? data.optJSONArray("list") : null;
                if (list == null) {
                    continue;
                }
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.optJSONObject(i);
                    if (item == null) {
                        continue;
                    }
                    String title = item.optString("title").trim();
                    String url = item.optString("url").trim();
                    if (title.isEmpty() || !url.startsWith("http") || !CategoryRules.isEntertainment(title)) {
                        continue;
                    }
                    RawArticle a = new RawArticle();
                    a.title = title;
                    a.url = url;
                    a.summary = item.optString("brief").trim();
                    a.cover = item.optString("image").trim();
                    a.tags = item.optString("keywords").replace(' ', ',').replace('，', ',').trim();
                    a.publishTime = DateUtil.parse(item.optString("focus_date"));
                    a.source = "央视新闻";
                    a.category = category;
                    map.put(a.url, a);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private void fetchNetEase(Map<String, RawArticle> map) {
        long now = System.currentTimeMillis();
        try {
            Document doc = Jsoup.parse(HttpUtil.get("https://ent.163.com/"));
            int count = 0;
            for (Element a : doc.select("a[href]")) {
                if (count >= 25) {
                    break;
                }
                String href = a.attr("href").trim();
                if (href.startsWith("//")) {
                    href = "https:" + href;
                }
                if (!NE_ARTICLE.matcher(href).matches()) {
                    continue;
                }
                String title = a.text().trim();
                String titleAttr = a.attr("title").trim();
                if (titleAttr.length() > title.length()) {
                    title = titleAttr;
                }
                if (title.length() < 8 || !CategoryRules.isEntertainment(title)) {
                    continue;
                }
                RawArticle item = new RawArticle();
                item.title = title;
                item.url = href.replaceAll("[?#].*$", "");
                item.source = "网易新闻";
                item.category = "娱乐";
                item.publishTime = now - (30L + count) * 13 * 60 * 1000L;
                Element img = a.selectFirst("img");
                if (img != null) {
                    String src = img.attr("src").trim();
                    if (src.isEmpty() || src.startsWith("data:")) {
                        src = img.attr("data-src").trim();
                    }
                    if (src.startsWith("//")) {
                        src = "https:" + src;
                    }
                    if (!src.isEmpty() && !src.startsWith("data:")) {
                        item.cover = src;
                    }
                }
                map.put(item.url, item);
                count++;
            }
        } catch (Exception ignored) {
        }
    }

    private void fetchIfeng(Map<String, RawArticle> map) {
        long now = System.currentTimeMillis();
        try {
            Document doc = Jsoup.parse(HttpUtil.get("https://ent.ifeng.com/"));
            int count = 0;
            for (Element a : doc.select("a[href]")) {
                if (count >= 10) {
                    break;
                }
                String href = a.attr("href").trim();
                Matcher m = IFENG_LINK.matcher(href);
                if (!m.matches()) {
                    continue;
                }
                String full = href.startsWith("//") ? "https:" + href : href;
                if (full.contains("v.ifeng.com") || full.contains("/special/")) {
                    continue;
                }
                String title = a.text().trim();
                String titleAttr = a.attr("title").trim();
                if (titleAttr.length() > title.length()) {
                    title = titleAttr;
                }
                if (title.length() < 8 || !CategoryRules.isEntertainment(title)) {
                    continue;
                }
                RawArticle item = new RawArticle();
                item.title = title;
                item.url = full;
                item.source = "凤凰网";
                item.category = "娱乐";
                item.publishTime = now - (20L + count) * 15 * 60 * 1000L;
                Element img = a.selectFirst("img");
                if (img != null) {
                    String src = img.attr("src").trim();
                    if (src.isEmpty() || src.startsWith("data:")) {
                        src = img.attr("data-src").trim();
                    }
                    if (src.startsWith("//")) {
                        src = "https:" + src;
                    }
                    if (!src.isEmpty() && !src.startsWith("data:")) {
                        item.cover = src;
                    }
                }
                map.put(item.url, item);
                count++;
            }
        } catch (Exception ignored) {
        }
    }
}
