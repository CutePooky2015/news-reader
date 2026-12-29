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

/** 中国新闻网滚动新闻：国内/国际补充来源（页面结构稳定、更新快）。 */
public class ChinanewsSource extends BaseSource {
    private static final String BASE = "https://www.chinanews.com.cn";
    private static final Pattern LINK = Pattern.compile("^/[a-z]{2}/\\d{4}/\\d{2}-\\d{2}/\\d+\\.shtml$");

    @Override
    public String name() {
        return "中国新闻网";
    }

    @Override
    public boolean supports(String category) {
        return "国内".equals(category) || "国际".equals(category);
    }

    @Override
    public List<RawArticle> fetch(String category) {
        Map<String, RawArticle> map = new LinkedHashMap<>();
        long now = System.currentTimeMillis();
        boolean intl = "国际".equals(category);
        int count = 0;
        for (int page = 1; page <= 4 && count < 60; page++) {
            try {
                Document doc = Jsoup.parse(HttpUtil.get(BASE + "/scroll-news/news" + page + ".html", HttpUtil.UA_PC));
                for (Element a : doc.select("a[href]")) {
                    if (count >= 60) {
                        break;
                    }
                    String href = a.attr("href").trim();
                    if (!LINK.matcher(href).matches()) {
                        continue;
                    }
                    if (intl && !href.startsWith("/gj/") && !href.startsWith("/gjzx/")) {
                        continue;
                    }
                    if (!intl && href.startsWith("/gj/")) {
                        continue;
                    }
                    String url = BASE + href;
                    if (map.containsKey(url)) {
                        continue;
                    }
                    String title = a.text().replaceAll("\\s+", " ").trim();
                    if (title.length() < 8) {
                        continue;
                    }
                    RawArticle item = new RawArticle();
                    item.title = title;
                    item.url = url;
                    item.source = name();
                    item.category = category;
                    item.publishTime = now - (long) count * 11 * 60 * 1000L;
                    map.put(url, item);
                    count++;
                }
            } catch (Exception ignored) {
            }
        }
        return new ArrayList<>(map.values());
    }
}
