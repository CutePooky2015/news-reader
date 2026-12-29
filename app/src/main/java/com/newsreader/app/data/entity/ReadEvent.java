package com.newsreader.app.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** 阅读行为，仅供本地推荐算法使用。 */
@Entity(tableName = "read_events")
public class ReadEvent {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public String url = "";
    public String title = "";
    public String category = "";
    public String tags = "";
    public String source = "";
    public long dwellMs;
    public float progress;
    public long readAt;
}
