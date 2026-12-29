package com.newsreader.app.source;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Attribute;
import org.jsoup.nodes.Attributes;
import org.jsoup.nodes.Element;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 正文清洗：去广告/脚本/推荐位，只保留段落、图片、链接等正文结构。 */
public final class ArticleCleaner {
    private static final Set<String> NOISE_TOKENS = new HashSet<>(Arrays.asList(
            "ad", "ads", "advert", "adverts", "advertisement", "guanggao", "sponsor", "sponsored",
            "promo", "share", "comment", "comments", "related", "recommend", "recommended",
            "footer", "header", "sidebar", "breadcrumb", "qrcode", "toolbar", "download",
            "banner", "subscribe", "login", "popup", "disclaimer", "print", "copyright",
            "nav", "navbar", "menu", "pagination", "pages", "editor", "statement"
    ));

    private static final Set<String> KEEP_TAGS = new HashSet<>(Arrays.asList(
            "p", "br", "img", "h1", "h2", "h3", "h4", "strong", "b", "em", "i", "u", "a",
            "ul", "ol", "li", "table", "tbody", "tr", "td", "th", "blockquote", "figure",
            "figcaption", "div", "span", "section", "article", "pre", "code"
    ));

    private ArticleCleaner() {
    }

    public static String clean(Element content) {
        Element root = content.clone();
        root.select("script,style,iframe,noscript,form,button,input,select,textarea,svg,canvas,video,audio,link,meta,object,embed,nav,footer,aside").remove();

        for (Element el : new ArrayList<>(root.getAllElements())) {
            if (el == root) {
                continue;
            }
            if (isNoise(el)) {
                el.remove();
            }
        }

        for (Element img : new ArrayList<>(root.select("img"))) {
            String src = "";
            for (String candidate : new String[]{img.attr("src"), img.attr("data-src"),
                    img.attr("data-original"), img.attr("data-lazy-src")}) {
                String c = candidate == null ? "" : candidate.trim();
                if (!c.isEmpty() && !c.startsWith("data:")) {
                    src = c;
                    break;
                }
            }
            if (src.isEmpty()) {
                img.remove();
                continue;
            }
            if (src.startsWith("//")) {
                src = "https:" + src;
            }
            img.attr("src", src);
        }

        for (Element el : new ArrayList<>(root.getAllElements())) {
            if (el == root) {
                continue;
            }
            String tag = el.tagName();
            if (!KEEP_TAGS.contains(tag)) {
                el.unwrap();
                continue;
            }
            Attributes attrs = el.attributes();
            List<String> removeKeys = new ArrayList<>();
            for (Attribute attr : attrs) {
                String key = attr.getKey().toLowerCase(Locale.ROOT);
                boolean keep = ("img".equals(tag) && ("src".equals(key) || "alt".equals(key)))
                        || ("a".equals(tag) && "href".equals(key));
                if ("a".equals(tag) && "href".equals(key)) {
                    String href = attr.getValue().trim().toLowerCase(Locale.ROOT);
                    if (href.startsWith("javascript:")) {
                        keep = false;
                    }
                }
                if (!keep) {
                    removeKeys.add(attr.getKey());
                }
            }
            for (String key : removeKeys) {
                el.removeAttr(key);
            }
        }

        for (Element el : new ArrayList<>(root.select("p,div,span,section,article,h1,h2,h3,h4,li"))) {
            if (el.text().trim().isEmpty() && el.select("img").isEmpty() && el.select("br").isEmpty()) {
                el.remove();
            }
        }
        return root.html();
    }

    public static String cleanHtml(String html) {
        if (html == null) {
            return "";
        }
        return clean(Jsoup.parseBodyFragment(html).body());
    }

    private static boolean isNoise(Element el) {
        String cls = (el.className() + " " + el.id()).toLowerCase(Locale.ROOT);
        if (cls.trim().isEmpty()) {
            return false;
        }
        for (String token : cls.split("[^a-z0-9]+")) {
            if (token.isEmpty()) {
                continue;
            }
            if (NOISE_TOKENS.contains(token) || token.startsWith("advert")) {
                return true;
            }
        }
        return false;
    }

}
