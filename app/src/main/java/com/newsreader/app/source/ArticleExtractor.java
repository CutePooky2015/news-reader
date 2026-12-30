package com.newsreader.app.source;

import com.newsreader.app.util.DateUtil;
import com.newsreader.app.util.HttpUtil;

import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.io.IOException;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 按来源提取正文并清洗，输出可直接展示的 HTML。 */
public final class ArticleExtractor {
    public static class Result {
        public String title = "";
        public String contentHtml = "";
        public long publishTime;
        public String author = "";
        public String tags = "";
        public String source = "";
    }

    private static final Pattern TIME_PATTERN = Pattern.compile("20\\d{2}[-/年]\\d{1,2}[-/月]\\d{1,2}日?\\s*\\d{1,2}?:?\\d{0,2}:?\\d{0,2}");

    private ArticleExtractor() {
    }

    public static Result extract(String url) throws IOException {
        String html = HttpUtil.get(url);
        return extractFromHtml(url, html);
    }

    public static Result extractFromHtml(String url, String html) throws IOException {
        String lower = url.toLowerCase();
        Result r = null;
        try {
            if (lower.contains("ifeng.com/c/")) {
                r = parseIfeng(html);
            } else if (lower.contains("163.com")) {
                r = parseNetEase(html);
            } else if (lower.contains("cctv.com")) {
                r = parseCctv(html);
            } else if (lower.contains("zaobao.com")) {
                r = parseZaobao(html);
            } else if (lower.contains("autohome.com.cn")) {
                r = parseAutohome(html);
            }
        } catch (Exception ignored) {
            r = null;
        }
        if (r == null || r.contentHtml == null || r.contentHtml.trim().isEmpty()) {
            Result g = parseGeneric(html);
            if (r != null) {
                if (r.title != null && !r.title.isEmpty()) {
                    g.title = r.title;
                }
                if (r.publishTime > 0) {
                    g.publishTime = r.publishTime;
                }
                if (r.author != null && !r.author.isEmpty()) {
                    g.author = r.author;
                }
                if (r.source != null && !r.source.isEmpty()) {
                    g.source = r.source;
                }
            }
            r = g;
        }
        if (r.title == null) {
            r.title = "";
        }
        if (r.contentHtml == null) {
            r.contentHtml = "";
        }
        if (r.contentHtml.trim().isEmpty()) {
            throw new IOException("未能提取正文：" + url);
        }
        return r;
    }

    // ---------------- 凤凰网 ----------------
    private static Result parseIfeng(String html) throws Exception {
        int idx = html.indexOf("var allData");
        if (idx < 0) {
            throw new IOException("no allData");
        }
        int brace = html.indexOf('{', idx);
        String json = extractJson(html, brace);
        JSONObject root = new JSONObject(json);
        JSONObject dd = root.optJSONObject("docData");
        if (dd == null) {
            throw new IOException("no docData");
        }
        Result r = new Result();
        r.title = dd.optString("title");
        r.author = dd.optString("author");
        r.source = dd.optString("source");
        r.publishTime = DateUtil.parse(dd.optString("newsTime"));
        StringBuilder sb = new StringBuilder();
        JSONObject cd = dd.optJSONObject("contentData");
        if (cd != null) {
            JSONArray list = cd.optJSONArray("contentList");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    JSONObject o = list.optJSONObject(i);
                    if (o != null) {
                        sb.append(o.optString("data"));
                    }
                }
            }
        }
        r.contentHtml = ArticleCleaner.cleanHtml(sb.toString());
        r.tags = joinTags(root.opt("keywords"));
        if (r.contentHtml.trim().isEmpty()) {
            throw new IOException("ifeng empty content");
        }
        return r;
    }

    private static String joinTags(Object keywords) {
        if (keywords == null) {
            return "";
        }
        if (keywords instanceof JSONArray) {
            JSONArray arr = (JSONArray) keywords;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < arr.length(); i++) {
                String t = arr.optString(i).trim();
                if (!t.isEmpty()) {
                    if (sb.length() > 0) {
                        sb.append(',');
                    }
                    sb.append(t);
                }
            }
            return sb.toString();
        }
        return String.valueOf(keywords).replace(' ', ',').replace('，', ',');
    }

    private static String extractJson(String s, int start) {
        int depth = 0;
        boolean inStr = false;
        boolean esc = false;
        for (int i = start; i < s.length(); i++) {
            char c = s.charAt(i);
            if (inStr) {
                if (esc) {
                    esc = false;
                } else if (c == '\\') {
                    esc = true;
                } else if (c == '"') {
                    inStr = false;
                }
            } else if (c == '"') {
                inStr = true;
            } else if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return s.substring(start, i + 1);
                }
            }
        }
        return "";
    }

    // ---------------- 网易 ----------------
    private static Result parseNetEase(String html) throws Exception {
        Document doc = Jsoup.parse(html);
        Element body = doc.selectFirst("div.post_body");
        if (body == null) {
            body = doc.selectFirst(".post_text");
        }
        if (body == null) {
            throw new IOException("no 163 body");
        }
        Result r = new Result();
        Element h1 = doc.selectFirst("h1.post_title");
        r.title = h1 != null ? h1.text() : meta(doc, "og:title");
        Element info = doc.selectFirst(".post_info");
        if (info != null) {
            String text = info.text();
            Matcher m = TIME_PATTERN.matcher(text);
            if (m.find()) {
                r.publishTime = DateUtil.parse(m.group().replace("年", "-").replace("月", "-").replace("日", " "));
            }
            Element src = info.selectFirst(".post_info_source");
            if (src != null) {
                r.source = src.text().replace("来源", "").replace("：", "").replace(":", "").trim();
            }
        }
        r.author = meta(doc, "author");
        r.tags = meta(doc, "keywords").replace(' ', ',');
        r.contentHtml = ArticleCleaner.clean(body);
        return r;
    }

    // ---------------- 汽车之家 ----------------
    private static Result parseAutohome(String html) throws Exception {
        int scriptStart = html.indexOf("<script id=\"__NEXT_DATA__\"");
        if (scriptStart < 0) {
            scriptStart = html.indexOf("__NEXT_DATA__");
        }
        if (scriptStart < 0) {
            throw new IOException("no next_data");
        }
        int gt = html.indexOf('>', scriptStart);
        int scriptEnd = gt < 0 ? -1 : html.indexOf("</script>", gt + 1);
        if (gt < 0 || scriptEnd < 0) {
            throw new IOException("bad next_data");
        }
        String json = html.substring(gt + 1, scriptEnd).trim();
        JSONObject root = new JSONObject(json);
        JSONObject props = root.optJSONObject("props");
        JSONObject pageProps = props == null ? null : props.optJSONObject("pageProps");
        JSONObject ac = pageProps == null ? null : pageProps.optJSONObject("articleContent");
        if (ac == null && pageProps != null) {
            JSONObject info = pageProps.optJSONObject("articleInfoInfo");
            if (info != null) {
                ac = info.optJSONObject("content");
            }
        }
        if (ac == null) {
            throw new IOException("no articleContent");
        }
        Result r = new Result();
        r.title = ac.optString("title");
        r.author = ac.optString("authorName");
        r.source = "汽车之家";
        r.publishTime = DateUtil.parse(ac.optString("publishDate"));
        r.tags = ac.optString("contentKeywords");
        String content = ac.optString("content");
        if (content == null || content.trim().isEmpty()) {
            throw new IOException("autohome empty content");
        }
        // 先去掉 class/id/style 等属性（避免因类名命中清洗噪声词而误删段落）
        Document doc = Jsoup.parseBodyFragment(content);
        for (Element el : doc.body().getAllElements()) {
            el.removeAttr("class");
            el.removeAttr("id");
            el.removeAttr("style");
        }
        r.contentHtml = ArticleCleaner.clean(doc.body());
        if (r.contentHtml.trim().isEmpty()) {
            throw new IOException("autohome cleaned empty");
        }
        return r;
    }

    // ---------------- 央视 ----------------
    private static Result parseCctv(String html) throws Exception {
        Document doc = Jsoup.parse(html);
        Result r = new Result();
        Element h1 = doc.selectFirst("h1");
        r.title = h1 != null ? h1.text() : meta(doc, "og:title");
        Element info = doc.selectFirst(".info, .info1, .title_area");
        if (info != null) {
            Matcher m = TIME_PATTERN.matcher(info.text());
            if (m.find()) {
                r.publishTime = DateUtil.parse(m.group().replace("年", "-").replace("月", "-").replace("日", " "));
            }
        }
        if (r.publishTime == 0) {
            r.publishTime = DateUtil.parse(meta(doc, "article:published_time"));
        }
        r.tags = meta(doc, "keywords").replace(' ', ',');
        r.source = "央视新闻";
        // 央视正文实际放在 var contentdate = '...' 脚本里（#content_area 由前端填充）
        String jsHtml = extractJsString(html, "var contentdate");
        if (!jsHtml.isEmpty()) {
            r.contentHtml = ArticleCleaner.cleanHtml(jsHtml);
        }
        if (r.contentHtml == null || r.contentHtml.trim().isEmpty()) {
            Element body = doc.selectFirst("#content_area");
            if (body == null) {
                body = doc.selectFirst(".content_area");
            }
            if (body == null) {
                body = doc.selectFirst(".text_area");
            }
            if (body == null) {
                throw new IOException("no cctv body");
            }
            r.contentHtml = ArticleCleaner.clean(body);
        }
        return r;
    }

    /** 从形如 var name = '...' 的 JS 赋值中取出单/双引号字符串并还原常见转义。 */
    private static String extractJsString(String html, String varDecl) {
        int idx = html.indexOf(varDecl);
        if (idx < 0) {
            return "";
        }
        int eq = html.indexOf('=', idx);
        if (eq < 0) {
            return "";
        }
        int i = eq + 1;
        while (i < html.length() && Character.isWhitespace(html.charAt(i))) {
            i++;
        }
        if (i >= html.length()) {
            return "";
        }
        char quote = html.charAt(i);
        if (quote != '\'' && quote != '"') {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        boolean esc = false;
        for (int k = i + 1; k < html.length(); k++) {
            char c = html.charAt(k);
            if (esc) {
                switch (c) {
                    case 'n':
                        sb.append('\n');
                        break;
                    case 'r':
                        sb.append('\r');
                        break;
                    case 't':
                        sb.append('\t');
                        break;
                    case 'u':
                        if (k + 4 < html.length()) {
                            try {
                                sb.append((char) Integer.parseInt(html.substring(k + 1, k + 5), 16));
                                k += 4;
                            } catch (Exception ignored) {
                                sb.append(c);
                            }
                        }
                        break;
                    default:
                        sb.append(c);
                        break;
                }
                esc = false;
            } else if (c == '\\') {
                esc = true;
            } else if (c == quote) {
                break;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    // ---------------- 联合早报 ----------------
    private static Result parseZaobao(String html) throws Exception {
        Document doc = Jsoup.parse(html);
        Result r = new Result();
        for (Element script : doc.select("script")) {
            if (!"application/ld+json".equalsIgnoreCase(script.attr("type"))) {
                continue;
            }
            try {
                JSONObject j = new JSONObject(script.data());
                if (j.has("headline")) {
                    r.title = j.optString("headline");
                }
                if (j.has("datePublished")) {
                    r.publishTime = DateUtil.parse(j.optString("datePublished"));
                }
                String ab = j.optString("articleBody");
                if (!ab.isEmpty()) {
                    r.contentHtml = wrapParagraphs(ab);
                }
                break;
            } catch (Exception ignored) {
            }
        }
        Element body = doc.selectFirst("div.article-body");
        if (body != null) {
            r.contentHtml = ArticleCleaner.clean(body);
        }
        if (r.title.isEmpty()) {
            r.title = meta(doc, "og:title");
        }
        if (r.tags.isEmpty()) {
            r.tags = meta(doc, "keywords").replace(' ', ',');
        }
        if (r.contentHtml == null) {
            r.contentHtml = "";
        }
        return r;
    }

    private static String wrapParagraphs(String plain) {
        StringBuilder sb = new StringBuilder();
        for (String line : plain.split("\\n+")) {
            String t = line.trim();
            if (!t.isEmpty()) {
                sb.append("<p>").append(t).append("</p>");
            }
        }
        return sb.toString();
    }

    // ---------------- 通用提取（地方站点等） ----------------
    private static Result parseGeneric(String html) {
        Document doc = Jsoup.parse(html);
        doc.select("script,style,nav,header,footer,aside,form,iframe,noscript,svg").remove();
        Result r = new Result();
        Element h1 = doc.selectFirst("h1");
        r.title = h1 != null ? h1.text() : meta(doc, "og:title");
        if (r.title.isEmpty()) {
            r.title = doc.title();
        }
        r.tags = meta(doc, "keywords").replace(' ', ',');
        r.author = meta(doc, "author");
        r.publishTime = DateUtil.parse(firstNonEmpty(
                meta(doc, "article:published_time"), meta(doc, "og:release_date"), meta(doc, "pubdate")));
        if (r.publishTime == 0) {
            Element time = doc.selectFirst("time");
            if (time != null) {
                r.publishTime = DateUtil.parse(firstNonEmpty(time.attr("datetime"), time.text()));
            }
        }
        Element main = findMainContent(doc);
        r.contentHtml = ArticleCleaner.clean(main);
        return r;
    }

    private static Element findMainContent(Document doc) {
        Map<Element, Double> scores = new IdentityHashMap<>();
        for (Element p : doc.select("p")) {
            String t = p.text().trim();
            if (t.length() < 12) {
                continue;
            }
            Element parent = p.parent();
            if (parent == null) {
                continue;
            }
            double len = Math.min(t.length(), 300);
            Double old = scores.get(parent);
            scores.put(parent, (old == null ? 0 : old) + len);
            Element gp = parent.parent();
            if (gp != null && !"body".equals(gp.tagName()) && !"html".equals(gp.tagName())) {
                Double old2 = scores.get(gp);
                scores.put(gp, (old2 == null ? 0 : old2) + len * 0.6);
            }
        }
        Element best = null;
        double bestScore = 0;
        for (Map.Entry<Element, Double> entry : scores.entrySet()) {
            Element el = entry.getKey();
            String tag = el.tagName();
            if ("p".equals(tag) || "a".equals(tag) || "span".equals(tag) || "body".equals(tag) || "html".equals(tag)) {
                continue;
            }
            if (entry.getValue() > bestScore) {
                bestScore = entry.getValue();
                best = el;
            }
        }
        return (best != null && bestScore >= 80) ? best : doc.body();
    }

    private static String meta(Document doc, String key) {
        for (Element e : doc.select("meta")) {
            String prop = e.attr("property");
            String name = e.attr("name");
            if (key.equalsIgnoreCase(prop) || key.equalsIgnoreCase(name)) {
                return e.attr("content").trim();
            }
        }
        return "";
    }

    private static String firstNonEmpty(String... values) {
        for (String v : values) {
            if (v != null && !v.trim().isEmpty()) {
                return v.trim();
            }
        }
        return "";
    }
}
