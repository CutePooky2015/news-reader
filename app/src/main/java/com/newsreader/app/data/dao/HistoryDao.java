package com.newsreader.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.newsreader.app.data.entity.HistoryItem;

import java.util.List;

@Dao
public interface HistoryDao {
    @Insert
    long insert(HistoryItem item);

    @Query("SELECT * FROM history ORDER BY visitedAt DESC")
    List<HistoryItem> all();

    @Query("SELECT * FROM history WHERE url = :url ORDER BY visitedAt DESC LIMIT 1")
    HistoryItem latest(String url);

    @Query("DELETE FROM history WHERE id = :id")
    void deleteById(long id);

    @Query("DELETE FROM history WHERE url = :url")
    void deleteByUrl(String url);

    @Query("DELETE FROM history WHERE visitedAt < :before")
    void deleteOlder(long before);
}
