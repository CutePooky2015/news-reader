package com.newsreader.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.newsreader.app.data.entity.FeedArticle;

import java.util.List;

@Dao
public interface FeedArticleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertAll(List<FeedArticle> list);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(FeedArticle article);

    @Query("SELECT * FROM feed_articles WHERE category = :category ORDER BY isHot DESC, priority ASC, publishTime DESC LIMIT :limit")
    List<FeedArticle> byCategory(String category, int limit);

    @Query("SELECT * FROM feed_articles WHERE category = :category AND fetchedAt >= :since ORDER BY isHot DESC, priority ASC, publishTime DESC LIMIT :limit")
    List<FeedArticle> recentByCategory(String category, long since, int limit);

    @Query("SELECT * FROM feed_articles WHERE fetchedAt >= :since ORDER BY publishTime DESC")
    List<FeedArticle> recentAll(long since);

    @Query("SELECT * FROM feed_articles WHERE url = :url LIMIT 1")
    FeedArticle find(String url);

    @Query("UPDATE feed_articles SET contentHtml = :html WHERE url = :url")
    void updateContent(String url, String html);

    @Query("DELETE FROM feed_articles WHERE fetchedAt < :before")
    void deleteOlder(long before);

    @Query("DELETE FROM feed_articles")
    void clear();
}
