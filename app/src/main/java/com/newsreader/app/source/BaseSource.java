package com.newsreader.app.source;

import java.util.List;

/** 新闻源抓取接口。每个源独立实现、独立容错。 */
public abstract class BaseSource {
    public abstract String name();

    /** 抓取某个顶部分类下的新闻列表。 */
    public abstract List<RawArticle> fetch(String category) throws Exception;

    public boolean supports(String category) {
        return true;
    }

    protected static String absolutize(String href) {
        if (href == null) {
            return "";
        }
        String h = href.trim();
        if (h.startsWith("//")) {
            return "https:" + h;
        }
        return h;
    }
}
