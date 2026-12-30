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

/** 联合早报：列表页提取 /news/{section}/storyYYYYMMDD-xxxxxxx 链接。 */
public class ZaobaoSource extends BaseSource {
    private static final Pattern STORY = Pattern.compile("^/news/[a-z-]+/story(\\d{8})-\\d+.*$");

    @Override
    public String name() {
        return "联合早报";
    }

    @Override
    public boolean supports(String category) {
        return "国际".equals(category) || "国内".equals(category) || "财经".equals(category);
    }

    private String section(String category) {
        switch (category) {
            case "国际":
                return "world";
            case "国内":
                return "china";
            case "财经":
                return "finance";
            default:
                return "";
        }
    }

    @Override
    public List<RawArticle> fetch(String category) {
        Map<String, RawArticle> map = new LinkedHashMap<>();
        String sec = section(category);
        if (sec.isEmpty()) {
            return new ArrayList<>();
        }
        try {
            String html = HttpUtil.get("https://www.zaobao.com/realtime/" + sec);
            Document doc = Jsoup.parse(html);
            int index = 0;
            for (Element a : doc.select("a[href]")) {
                String href = a.attr("href").trim();
                if (href.startsWith("//")) {
                    href = "https:" + href;
                }
                if (href.startsWith("https://www.zaobao.com")) {
                    href = href.substring("https://www.zaobao.com".length());
                }
                href = href.replaceAll("[?#].*$", "");
                Matcher m = STORY.matcher(href);
                if (!m.matches()) {
                    continue;
                }
                String title = a.text().trim();
                String titleAttr = a.attr("title").trim();
                if (titleAttr.length() > title.length()) {
                    title = titleAttr;
                }
                if (title.length() < 6) {
                    continue;
                }
                String full = "https://www.zaobao.com" + href;
                if (map.containsKey(full)) {
                    continue;
                }
                RawArticle item = new RawArticle();
                item.title = title;
                item.url = full;
                item.source = name();
                item.category = category;
                item.publishTime = DateUtil.parse(m.group(1));
                item.isHot = index < 5;
                map.put(full, item);
                index++;
                if (index >= 40) {
                    break;
                }
            }
        } catch (Exception ignored) {
        }
        return new ArrayList<>(map.values());
    }
}
