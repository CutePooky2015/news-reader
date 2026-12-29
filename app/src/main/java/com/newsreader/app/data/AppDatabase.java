package com.newsreader.app.data;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.newsreader.app.data.dao.FavoriteDao;
import com.newsreader.app.data.dao.FeedArticleDao;
import com.newsreader.app.data.dao.HiddenRuleDao;
import com.newsreader.app.data.dao.HistoryDao;
import com.newsreader.app.data.dao.InterestDao;
import com.newsreader.app.data.dao.ReadEventDao;
import com.newsreader.app.data.dao.ReadingDao;
import com.newsreader.app.data.dao.StockDao;
import com.newsreader.app.data.entity.Favorite;
import com.newsreader.app.data.entity.FeedArticle;
import com.newsreader.app.data.entity.HiddenRule;
import com.newsreader.app.data.entity.HistoryItem;
import com.newsreader.app.data.entity.InterestTag;
import com.newsreader.app.data.entity.ReadEvent;
import com.newsreader.app.data.entity.ReadingItem;
import com.newsreader.app.data.entity.Stock;

@Database(entities = {
        FeedArticle.class, Favorite.class, HistoryItem.class, ReadingItem.class,
        HiddenRule.class, InterestTag.class, Stock.class, ReadEvent.class
}, version = 2, exportSchema = false)
public abstract class AppDatabase extends RoomDatabase {
    /** v1 -> v2：信息流增加 priority 排序权重字段（体育分档、综合轮转）。 */
    static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE feed_articles ADD COLUMN priority INTEGER NOT NULL DEFAULT 0");
        }
    };

    private static volatile AppDatabase INSTANCE;

    public abstract FeedArticleDao feedDao();

    public abstract FavoriteDao favoriteDao();

    public abstract HistoryDao historyDao();

    public abstract ReadingDao readingDao();

    public abstract HiddenRuleDao hiddenRuleDao();

    public abstract InterestDao interestDao();

    public abstract StockDao stockDao();

    public abstract ReadEventDao readEventDao();

    public static AppDatabase get(Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(context.getApplicationContext(), AppDatabase.class,
                                    "newsreader.db")
                            .addMigrations(MIGRATION_1_2)
                            .fallbackToDestructiveMigration()
                            .build();
                }
            }
        }
        return INSTANCE;
    }
}
