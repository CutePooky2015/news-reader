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

/** 新浪新闻/体育/科技/财经：多频道聚合来源。 */
public class SinaSource extends BaseSource {
    private static final Pattern LINK = Pattern.compile(
            "^https?://[a-z0-9.]*sina\\.com\\.cn/.*(doc-[a-z0-9]+|\\d{4}-\\d{2}-\\d{2})/.*\\.shtml.*$");
    private static final Pattern LOTTERY = Pattern.compile("(彩票|双色球|大乐透|足彩|竞彩|荐彩|红单|方案|开奖|排列三|福彩|体彩|七乐彩|胜负彩)");

    @Override
    public String name() {
        return "新浪";
    }

    @Override
    public boolean supports(String category) {
        return "国际".equals(category) || "国内".equals(category) || "科技".equals(category)
                || "财经".equals(category) || "体育".equals(category);
    }

    @Override
    public List<RawArticle> fetch(String category) {
        Map<String, RawArticle> map = new LinkedHashMap<>();
        String page;
        String source;
        switch (category) {
            case "国际":
            case "国内":
                page = "https://news.sina.com.cn/";
                source = "新浪新闻";
                break;
            case "科技":
                page = "https://tech.sina.com.cn/";
                source = "新浪科技";
                break;
            case "财经":
                page = "https://finance.sina.com.cn/";
                source = "新浪财经";
                break;
            case "体育":
                page = "https://sports.sina.com.cn/";
                source = "新浪体育";
                break;
            default:
                return new ArrayList<>();
        }
        long now = System.currentTimeMillis();
        int count = 0;
        try {
            Document doc = Jsoup.parse(HttpUtil.get(page, HttpUtil.UA_PC));
            for (Element a : doc.select("a[href]")) {
                if (count >= 70) {
                    break;
                }
                String href = a.attr("href").trim();
                if (href.startsWith("//")) {
                    href = "https:" + href;
                }
                if (!LINK.matcher(href).matches()) {
                    continue;
                }
                String clean = href.replaceAll("[?#].*$", "");
                if (clean.contains("/l/") || clean.contains("lottery/")) {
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
                if ("国际".equals(category) || "国内".equals(category)) {
                    boolean world = clean.contains("/w/") || clean.contains("/world/");
                    if ("国际".equals(category) && !world) {
                        continue;
                    }
                    if ("国内".equals(category) && world) {
                        continue;
                    }
                }
                if ("体育".equals(category) && LOTTERY.matcher(title).find()) {
                    continue;
                }
                if (map.containsKey(clean)) {
                    continue;
                }
                RawArticle item = new RawArticle();
                item.title = title;
                item.url = clean;
                item.source = source;
                item.category = category;
                item.publishTime = now - (long) count * 12 * 60 * 1000L;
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
                map.put(clean, item);
                count++;
            }
        } catch (Exception ignored) {
        }
        return new ArrayList<>(map.values());
    }
}
