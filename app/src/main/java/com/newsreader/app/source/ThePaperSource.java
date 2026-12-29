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

/** 澎湃新闻：国内/国际补充来源（首页 + 要闻频道）。 */
public class ThePaperSource extends BaseSource {
    private static final String[] PAGES = {
            "https://www.thepaper.cn/",
            "https://www.thepaper.cn/channel_25950",
            "https://www.thepaper.cn/channel_36079"
    };
    private static final Pattern LINK = Pattern.compile("^(https?://www\\.thepaper\\.cn)?/newsDetail_forward_\\d+.*$");

    @Override
    public String name() {
        return "澎湃新闻";
    }

    @Override
    public boolean supports(String category) {
        return "国内".equals(category) || "国际".equals(category);
    }

    @Override
    public List<RawArticle> fetch(String category) {
        Map<String, RawArticle> map = new LinkedHashMap<>();
        long now = System.currentTimeMillis();
        int count = 0;
        for (String page : PAGES) {
            if (count >= 45) {
                break;
            }
            try {
                Document doc = Jsoup.parse(HttpUtil.get(page, HttpUtil.UA_PC));
                for (Element a : doc.select("a[href]")) {
                    if (count >= 45) {
                        break;
                    }
                    String href = a.attr("href").trim();
                    if (!LINK.matcher(href).matches()) {
                        continue;
                    }
                    String url = href.startsWith("http") ? href : "https://www.thepaper.cn" + href;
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
                    item.publishTime = now - (long) count * 14 * 60 * 1000L;
                    map.put(url, item);
                    count++;
                }
            } catch (Exception ignored) {
            }
        }
        return new ArrayList<>(map.values());
    }
}
