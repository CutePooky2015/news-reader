package com.newsreader.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.newsreader.app.data.entity.InterestTag;

import java.util.List;

@Dao
public interface InterestDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insert(InterestTag tag);

    @Query("SELECT * FROM interests ORDER BY createdAt ASC")
    List<InterestTag> all();

    @Query("DELETE FROM interests WHERE tag = :tag")
    void delete(String tag);

    @Query("SELECT COUNT(*) FROM interests")
    int count();
}
