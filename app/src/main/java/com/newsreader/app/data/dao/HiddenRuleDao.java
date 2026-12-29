package com.newsreader.app.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.newsreader.app.data.entity.HiddenRule;

import java.util.List;

@Dao
public interface HiddenRuleDao {
    @Insert
    void insert(HiddenRule rule);

    @Query("SELECT * FROM hidden_rules")
    List<HiddenRule> all();

    @Query("DELETE FROM hidden_rules WHERE id = :id")
    void delete(long id);

    @Query("DELETE FROM hidden_rules WHERE type = :type AND value = :value")
    void deleteByTypeValue(String type, String value);

    @Query("DELETE FROM hidden_rules")
    void clear();
}
