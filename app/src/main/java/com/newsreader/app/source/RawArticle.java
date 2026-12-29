package com.newsreader.app.source;

import com.newsreader.app.data.entity.FeedArticle;
import com.newsreader.app.data.entity.Favorite;

/** 抓取层的原始新闻条目。 */
public class RawArticle {
    public String title = "";
    public String url = "";
    public String source = "";
    public String category = "";
    public String tags = "";
    public String author = "";
    public String summary = "";
    public String cover = "";
    public long publishTime;
    public boolean isHot;
    /** 排序优先级（越小越靠前）：体育按内容分档，综合按轮转顺序，其余为 0。 */
    public int priority;

    public FeedArticle toFeed(long now) {
        FeedArticle a = new FeedArticle();
        a.url = url;
        a.title = title;
        a.source = source;
        a.category = category;
        a.tags = tags;
        a.author = author;
        a.summary = summary;
        a.cover = cover;
        a.publishTime = publishTime;
        a.isHot = isHot;
        a.priority = priority;
        a.fetchedAt = now;
        return a;
    }

    public static RawArticle fromFeed(FeedArticle a) {
        RawArticle r = new RawArticle();
        r.title = a.title;
        r.url = a.url;
        r.source = a.source;
        r.category = a.category;
        r.tags = a.tags;
        r.author = a.author;
        r.summary = a.summary;
        r.cover = a.cover;
        r.publishTime = a.publishTime;
        r.isHot = a.isHot;
        r.priority = a.priority;
        return r;
    }

    public static RawArticle fromFavorite(Favorite f) {
        RawArticle r = new RawArticle();
        r.title = f.title;
        r.url = f.url;
        r.source = f.source;
        r.category = f.category;
        r.tags = f.tags;
        r.author = f.author;
        r.cover = f.cover;
        r.publishTime = f.publishTime;
        return r;
    }
}
