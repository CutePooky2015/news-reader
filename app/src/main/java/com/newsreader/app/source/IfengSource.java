package com.newsreader.app.source;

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

/** 凤凰网：列表页解析 /c/xxx 文章链接，正文用 allData JSON 提取。 */
public class IfengSource extends BaseSource {
    private static final Pattern LINK = Pattern.compile("^(https?:)?//[a-z0-9.]*ifeng\\.com/c/([A-Za-z0-9]+).*$");

    @Override
    public String name() {
        return "凤凰网";
    }

    @Override
    public boolean supports(String category) {
        return "国际".equals(category) || "国内".equals(category) || "科技".equals(category)
                || "财经".equals(category) || "体育".equals(category);
    }

    private String[] channels(String category) {
        switch (category) {
            case "国际":
                return new String[]{"https://i.ifeng.com/"};
            case "国内":
                return new String[]{"https://news.ifeng.com/"};
            case "科技":
                return new String[]{"https://tech.ifeng.com/"};
            case "财经":
                return new String[]{"https://finance.ifeng.com/"};
            case "体育":
                return new String[]{"https://sports.ifeng.com/"};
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
                    Matcher m = LINK.matcher(href);
                    if (!m.matches()) {
                        continue;
                    }
                    String full = href.startsWith("//") ? "https:" + href : href;
                    full = full.replaceAll("[?#].*$", "");
                    String title = a.text().trim();
                    String titleAttr = a.attr("title").trim();
                    if (titleAttr.length() > title.length()) {
                        title = titleAttr;
                    }
                    if (title.length() < 8 || map.containsKey(full)) {
                        continue;
                    }
                    String host = full.substring(0, full.indexOf("/c/"));
                    if (host.contains("v.ifeng.com") || host.contains("fashion") || host.contains("auto")) {
                        continue;
                    }
                    RawArticle item = new RawArticle();
                    item.title = title;
                    item.url = full;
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
                    if (count >= 40) {
                        break;
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return new ArrayList<>(map.values());
    }
}
