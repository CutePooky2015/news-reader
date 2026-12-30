package com.newsreader.app;

import android.app.Application;

import com.newsreader.app.data.AppDatabase;
import com.newsreader.app.data.entity.HiddenRule;
import com.newsreader.app.recommend.KeywordExtractor;
import com.newsreader.app.repo.SettingsStore;
import com.newsreader.app.util.AppExecutors;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 启动时按设置应用日/夜间模式，并清理历史版本遗留的不规范屏蔽关键词。 */
public class NewsReaderApp extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        SettingsStore.applyNightMode(SettingsStore.get(this).isNightMode());
        AppExecutors.io(this::cleanupHiddenKeywords);
    }

    /** 把历史遗留的屏蔽关键词清洗为仅含汉字、数字、字母（含罗马数字），去重并删除清洗后为空的项。 */
    private void cleanupHiddenKeywords() {
        try {
            AppDatabase db = AppDatabase.get(this);
            List<HiddenRule> all = db.hiddenRuleDao().all();
            if (all == null || all.isEmpty()) {
                return;
            }
            Set<String> seen = new HashSet<>();
            for (HiddenRule r : all) {
                if (r == null || !"KEYWORD".equals(r.type)) {
                    continue;
                }
                String raw = r.value == null ? "" : r.value;
                String cleaned = KeywordExtractor.sanitizeKeyword(raw);
                if (cleaned.length() < 2) {
                    db.hiddenRuleDao().delete(r.id);
                    continue;
                }
                if (cleaned.equals(raw)) {
                    if (!seen.add(cleaned)) {
                        db.hiddenRuleDao().delete(r.id);
                    }
                    continue;
                }
                // 旧关键词含符号/空格：替换为清洗后的关键词（已存在则删除旧项）
                db.hiddenRuleDao().delete(r.id);
                if (seen.add(cleaned)) {
                    HiddenRule n = new HiddenRule();
                    n.type = "KEYWORD";
                    n.value = cleaned;
                    n.createdAt = r.createdAt;
                    db.hiddenRuleDao().insert(n);
                }
            }
        } catch (Exception ignored) {
        }
    }
}
