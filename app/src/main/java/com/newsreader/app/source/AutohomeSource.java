package com.newsreader.app.source;

import com.newsreader.app.util.HttpUtil;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** 汽车之家新闻：汽车板块来源。 */
public class AutohomeSource extends BaseSource {
    private static final Pattern LINK = Pattern.compile(
            "^(https?:)?//www\\.autohome\\.com\\.cn/news/\\d{6}/\\d+\\.html.*$|^/news/\\d{6}/\\d+\\.html.*$");

    @Override
    public String name() {
        return "汽车之家";
    }

    @Override
    public boolean supports(String category) {
        return "汽车".equals(category);
    }

    @Override
    public List<RawArticle> fetch(String category) {
        Map<String, RawArticle> map = new LinkedHashMap<>();
        long now = System.currentTimeMillis();
        int count = 0;
        try {
            Document doc = Jsoup.parse(HttpUtil.get("https://www.autohome.com.cn/news/", HttpUtil.UA_PC));
            for (Element a : doc.select("a[href]")) {
                if (count >= 45) {
                    break;
                }
                String href = a.attr("href").trim();
                if (!LINK.matcher(href).matches()) {
                    continue;
                }
                String url = href.replaceAll("[?#].*$", "");
                if (url.startsWith("//")) {
                    url = "https:" + url;
                } else if (url.startsWith("/")) {
                    url = "https://www.autohome.com.cn" + url;
                }
                if (map.containsKey(url)) {
                    continue;
                }
                String title = a.text().replaceAll("\\s+", " ").trim();
                String titleAttr = a.attr("title").replaceAll("\\s+", " ").trim();
                if (titleAttr.length() > title.length()) {
                    title = titleAttr;
                }
                if (title.length() < 8) {
                    continue;
                }
                if (title.length() < 8) {
                    continue;
                }
                RawArticle item = new RawArticle();
                item.title = title;
                item.url = url;
                item.source = name();
                item.category = category;
                item.publishTime = now - (long) count * 13 * 60 * 1000L;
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
                map.put(url, item);
                count++;
            }
        } catch (Exception ignored) {
        }
        return new ArrayList<>(map.values());
    }
}
