package com.newsreader.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.newsreader.app.data.entity.ReadEvent;

import java.util.List;

@Dao
public interface ReadEventDao {
    @Insert
    void insert(ReadEvent event);

    @Query("SELECT * FROM read_events WHERE readAt >= :since ORDER BY readAt DESC")
    List<ReadEvent> since(long since);

    @Query("DELETE FROM read_events WHERE readAt < :before")
    void deleteOlder(long before);
}
