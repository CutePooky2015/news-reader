package com.newsreader.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** 新闻池缓存（保留 3 天）。contentHtml 仅在访问/收藏时写入。 */
@Entity(tableName = "feed_articles")
public class FeedArticle {
    @PrimaryKey
    @NonNull
    public String url = "";
    public String title = "";
    public String source = "";
    public String category = "";
    public String tags = "";
    public String author = "";
    public String summary = "";
    public String cover = "";
    public long publishTime;
    public boolean isHot;
    /** 排序优先级（越小越靠前），default 0 供旧库迁移使用。 */
    public int priority;
    public String contentHtml;
    public long fetchedAt;
}
