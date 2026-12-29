package com.newsreader.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.newsreader.app.data.entity.ReadingItem;

import java.util.List;

@Dao
public interface ReadingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(ReadingItem item);

    @Query("SELECT * FROM reading_list ORDER BY addedAt ASC")
    List<ReadingItem> all();

    @Query("DELETE FROM reading_list WHERE url = :url")
    void delete(String url);

    @Query("DELETE FROM reading_list WHERE addedAt < :before")
    void deleteOlder(long before);
}
