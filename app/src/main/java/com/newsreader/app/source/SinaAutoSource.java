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

/** 新浪汽车：补充汽车频道新闻供给。 */
public class SinaAutoSource extends BaseSource {
    private static final Pattern LINK = Pattern.compile(
            "^https?://auto\\.sina\\.com\\.cn/(news|newcar|review|tech)/\\d{4}-\\d{2}-\\d{2}/detail-[a-z0-9]+\\.shtml.*$");

    @Override
    public String name() {
        return "新浪汽车";
    }

    @Override
    public List<RawArticle> fetch(String category) {
        Map<String, RawArticle> map = new LinkedHashMap<>();
        long now = System.currentTimeMillis();
        try {
            Document doc = Jsoup.parse(HttpUtil.get("https://auto.sina.com.cn/"));
            int count = 0;
            for (Element a : doc.select("a[href]")) {
                if (count >= 60) {
                    break;
                }
                String href = a.attr("href").trim();
                if (href.startsWith("//")) {
                    href = "https:" + href;
                }
                if (!LINK.matcher(href).matches()) {
                    continue;
                }
                String title = a.text().trim();
                String titleAttr = a.attr("title").trim();
                if (titleAttr.length() > title.length()) {
                    title = titleAttr;
                }
                if (title.length() < 8) {
                    continue;
                }
                String cleanUrl = href.replaceAll("[?#].*$", "");
                if (map.containsKey(cleanUrl)) {
                    continue;
                }
                RawArticle item = new RawArticle();
                item.title = title;
                item.url = cleanUrl;
                item.source = name();
                item.category = category;
                item.publishTime = now - (long) count * 9 * 60 * 1000L;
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
                map.put(cleanUrl, item);
                count++;
            }
        } catch (Exception ignored) {
        }
        return new ArrayList<>(map.values());
    }
}
