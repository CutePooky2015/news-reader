package com.newsreader.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** 我感兴趣的标签，累计最多 20 个。 */
@Entity(tableName = "interests")
public class InterestTag {
    @PrimaryKey
    @NonNull
    public String tag = "";
    public long createdAt;
}
