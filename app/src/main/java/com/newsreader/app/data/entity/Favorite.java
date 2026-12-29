package com.newsreader.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** 收藏夹：保存清洗后的完整正文，离线可直接阅读。 */
@Entity(tableName = "favorites")
public class Favorite {
    @PrimaryKey
    @NonNull
    public String url = "";
    public String title = "";
    public String source = "";
    public String category = "";
    public String tags = "";
    public String author = "";
    public String cover = "";
    public long publishTime;
    public String contentHtml = "";
    public long savedAt;
}
