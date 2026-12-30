package com.newsreader.app.source;

import com.newsreader.app.util.HttpUtil;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** 地方新闻：按设置中的省份/城市聚合对应地方媒体的新闻列表。 */
public class LocalSource extends BaseSource {
    private static final Pattern DATE_IN_URL = Pattern.compile(".*(20\\d{2}[/_-]?\\d{2,4}|/content/|newsDetail_forward_|/c/\\d+|/content_).*");

    private static final Map<String, String[]> SITES = new HashMap<>();

    static {
        // 省名 -> { 省源名称, 省源首页, 市源名称, 市源首页, 主域名 }
        SITES.put("广东", new String[]{"南方+", "https://www.nfnews.com/", "大洋网", "https://www.dayoo.com/", "nfnews.com,dayoo.com"});
        SITES.put("浙江", new String[]{"浙江在线", "https://zjnews.zjol.com.cn/", "杭州网", "https://www.hangzhou.com.cn/", "zjol.com.cn,hangzhou.com.cn"});
        SITES.put("上海", new String[]{"澎湃新闻", "https://www.thepaper.cn/|https://www.thepaper.cn/channel_25950|https://www.thepaper.cn/channel_36079", "澎湃新闻", "https://www.thepaper.cn/|https://www.thepaper.cn/channel_25950|https://www.thepaper.cn/channel_36079", "thepaper.cn"});
        SITES.put("北京", new String[]{"千龙网", "https://www.qianlong.com/", "千龙网", "https://www.qianlong.com/", "qianlong.com"});
        SITES.put("江苏", new String[]{"中国江苏网", "https://www.jschina.com.cn/", "龙虎网", "http://www.longhoo.net/", "jschina.com.cn,longhoo.net"});
        SITES.put("四川", new String[]{"四川在线", "https://www.scol.com.cn/", "四川新闻网", "https://www.newssc.org/", "scol.com.cn,newssc.org"});
        SITES.put("重庆", new String[]{"重庆日报", "https://www.cqnews.net/", "重庆日报", "https://www.cqnews.net/", "cqnews.net"});
        SITES.put("湖北", new String[]{"长江网", "http://www.cjn.cn/", "长江网", "http://www.cjn.cn/", "cjn.cn"});
    }

    private final String province;
    private final String city;

    public LocalSource(String province, String city) {
        this.province = province;
        this.city = city;
    }

    @Override
    public String name() {
        return "地方新闻";
    }

    @Override
    public boolean supports(String category) {
        return "地方".equals(category);
    }

    @Override
    public List<RawArticle> fetch(String category) {
        Map<String, RawArticle> map = new LinkedHashMap<>();
        String[] cfg = SITES.get(province);
        if (cfg == null) {
            cfg = SITES.get("广东");
        }
        if (cfg == null) {
            return new ArrayList<>();
        }
        long now = System.currentTimeMillis();
        String[] names = {cfg[0], cfg[2]};
        String[] urls = {cfg[1], cfg[3]};
        String[] roots = cfg[4].split(",");
        int hotCount = 0;
        for (int s = 0; s < urls.length; s++) {
            String[] portalList = urls[s].split("\\|");
            String portalHost = hostOf(portalList[0]);
            String root = portalHost;
            for (String r : roots) {
                if (portalHost.equals(r) || portalHost.endsWith("." + r)) {
                    root = r;
                    break;
                }
            }
            int count = 0;
            for (String portal : portalList) {
                try {
                    String html = HttpUtil.get(portal);
                    Document doc = Jsoup.parse(html);
                    for (Element a : doc.select("a[href]")) {
                        String href = resolve(portal, a.attr("href").trim());
                        if (href.isEmpty()) {
                            continue;
                        }
                        String host = hostOf(href);
                        if (!(host.equals(root) || host.endsWith("." + root))) {
                            continue;
                        }
                        String path = pathOf(href);
                        if (path.isEmpty() || path.equals("/") || !DATE_IN_URL.matcher(href).matches()) {
                            continue;
                        }
                        String title = a.text().trim();
                        String titleAttr = a.attr("title").trim();
                        if (titleAttr.length() > title.length()) {
                            title = titleAttr;
                        }
                        if (title.length() < 10 || map.containsKey(href)) {
                            continue;
                        }
                        if (title.contains("专题") || title.contains("举报") || title.contains("客户端") || title.contains("下载")) {
                            continue;
                        }
                        RawArticle item = new RawArticle();
                        item.title = title;
                        item.url = href;
                        item.source = names[s] + "·" + province;
                        item.category = category;
                        item.tags = province + "," + city;
                        item.publishTime = now - (long) count * 8 * 60 * 1000L;
                        item.isHot = hotCount < 4;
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
                        map.put(href, item);
                        if (hotCount < 4) {
                            hotCount++;
                        }
                        count++;
                        if (count >= 80) {
                            break;
                        }
                    }
                } catch (Exception ignored) {
                }
                if (count >= 80) {
                    break;
                }
            }
        }
        return new ArrayList<>(map.values());
    }

    private static String resolve(String base, String href) {
        if (href.isEmpty() || href.startsWith("javascript:") || href.startsWith("mailto:") || href.startsWith("#")) {
            return "";
        }
        try {
            String h = href;
            if (h.startsWith("//")) {
                h = "https:" + h;
            }
            return java.net.URI.create(base).resolve(h).toString().replaceAll("[?#].*$", "");
        } catch (Exception e) {
            return "";
        }
    }

    private static String hostOf(String url) {
        try {
            String host = java.net.URI.create(url).getHost();
            return host == null ? "" : host.toLowerCase(Locale.ROOT);
        } catch (Exception e) {
            return "";
        }
    }

    private static String pathOf(String url) {
        try {
            String path = java.net.URI.create(url).getPath();
            return path == null ? "" : path;
        } catch (Exception e) {
            return "";
        }
    }
}
