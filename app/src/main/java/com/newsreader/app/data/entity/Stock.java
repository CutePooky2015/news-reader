package com.newsreader.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** 自选股。code 为东方财富 secid，如 1.600519 / 0.000001。market 为 sh / sz。 */
@Entity(tableName = "stocks")
public class Stock {
    @PrimaryKey
    @NonNull
    public String code = "";
    public String name = "";
    public String market = "";
    public int sortOrder;
}
