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

/** 网易新闻：解析各频道页中的文章链接。 */
public class NetEaseSource extends BaseSource {
    private static final Pattern ARTICLE = Pattern.compile("^https?://www\\.163\\.com/(dy|news|auto)/article/([A-Za-z0-9]+)\\.html.*$");

    @Override
    public String name() {
        return "网易新闻";
    }

    @Override
    public boolean supports(String category) {
        return "国际".equals(category) || "国内".equals(category) || "科技".equals(category)
                || "财经".equals(category) || "体育".equals(category) || "汽车".equals(category);
    }

    private String[] channels(String category) {
        switch (category) {
            case "国际":
                return new String[]{"https://news.163.com/world/"};
            case "国内":
                return new String[]{"https://news.163.com/", "https://news.163.com/domestic/"};
            case "科技":
                return new String[]{"https://tech.163.com/"};
            case "财经":
                return new String[]{"https://money.163.com/"};
            case "体育":
                return new String[]{"https://sports.163.com/"};
            case "汽车":
                return new String[]{"https://auto.163.com/", "https://auto.163.com/news/"};
            default:
                return new String[0];
        }
    }

    @Override
    public List<RawArticle> fetch(String category) {
        Map<String, RawArticle> map = new LinkedHashMap<>();
        long now = System.currentTimeMillis();
        int hotCount = 0;
        for (String url : channels(category)) {
            try {
                String html = HttpUtil.get(url);
                Document doc = Jsoup.parse(html);
                int count = 0;
                for (Element a : doc.select("a[href]")) {
                    String href = a.attr("href").trim();
                    if (href.startsWith("//")) {
                        href = "https:" + href;
                    }
                    if (!ARTICLE.matcher(href).matches()) {
                        continue;
                    }
                    String title = a.text().trim();
                    String titleAttr = a.attr("title").trim();
                    if (titleAttr.length() > title.length()) {
                        title = titleAttr;
                    }
                    if (title.length() < 8 || map.containsKey(href)) {
                        continue;
                    }
                    RawArticle item = new RawArticle();
                    item.title = title;
                    item.url = href.replaceAll("[?#].*$", "");
                    item.source = name();
                    item.category = category;
                    item.publishTime = now - (long) count * 7 * 60 * 1000L;
                    item.isHot = hotCount < 5;
                    Element img = a.selectFirst("img");
                    if (img != null) {
                        String src = img.attr("src").trim();
                        if (src.isEmpty() || src.startsWith("data:")) {
                            src = img.attr("data-src").trim();
                        }
                        if (src.startsWith("//")) {
                            src = "https:" + src;
                        }
                        item.cover = src;
                    }
                    map.put(item.url, item);
                    if (hotCount < 5) {
                        hotCount++;
                    }
                    count++;
                    if (count >= 70) {
                        break;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return new ArrayList<>(map.values());
    }

}
