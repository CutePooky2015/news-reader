package com.newsreader.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.newsreader.app.data.entity.Stock;

import java.util.List;

@Dao
public interface StockDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(Stock stock);

    @Query("SELECT * FROM stocks ORDER BY sortOrder ASC")
    List<Stock> all();

    @Query("DELETE FROM stocks WHERE code = :code")
    void delete(String code);

    @Query("SELECT MAX(sortOrder) FROM stocks")
    int maxOrder();

    @Query("SELECT COUNT(*) FROM stocks WHERE code = :code")
    int count(String code);

    @Query("UPDATE stocks SET sortOrder = :order WHERE code = :code")
    void updateOrder(String code, int order);
}
