package com.newsreader.app.data.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** "不显示此类新闻"规则。type: AUTHOR / TAG / SOURCE / CATEGORY */
@Entity(tableName = "hidden_rules")
public class HiddenRule {
    @PrimaryKey(autoGenerate = true)
    public long id;
    public String type = "";
    public String value = "";
    public long createdAt;
}
