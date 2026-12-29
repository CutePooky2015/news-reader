package com.newsreader.app.data.entity;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** 浏览历史：只存网址与标题，保留 7 天。 */
@Entity(tableName = "history", indices = {@Index(value = "url")})
public class HistoryItem {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public String url = "";
    public String title = "";
    public String source = "";
    public long visitedAt;
}
