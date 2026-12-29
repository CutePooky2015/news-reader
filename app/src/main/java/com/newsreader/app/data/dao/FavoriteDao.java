package com.newsreader.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.newsreader.app.data.entity.Favorite;

import java.util.List;

@Dao
public interface FavoriteDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(Favorite favorite);

    @Query("DELETE FROM favorites WHERE url = :url")
    void delete(String url);

    @Query("SELECT * FROM favorites WHERE url = :url LIMIT 1")
    Favorite find(String url);

    @Query("SELECT * FROM favorites ORDER BY savedAt DESC")
    List<Favorite> all();

    @Query("SELECT * FROM favorites ORDER BY savedAt DESC LIMIT 40")
    List<Favorite> recent();

    @Query("SELECT COUNT(*) FROM favorites WHERE url = :url")
    int count(String url);
}
