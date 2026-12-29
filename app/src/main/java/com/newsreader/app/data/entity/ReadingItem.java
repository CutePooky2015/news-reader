package com.newsreader.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** 阅读列表：只存网址与标题，保留 3 天。 */
@Entity(tableName = "reading_list")
public class ReadingItem {
    @PrimaryKey
    @NonNull
    public String url = "";
    public String title = "";
    public String source = "";
    public long addedAt;
}
