package com.newsreader.app.repo;

import android.content.Context;

import com.newsreader.app.data.AppDatabase;
import com.newsreader.app.data.entity.FeedArticle;
import com.newsreader.app.data.entity.HiddenRule;
import com.newsreader.app.source.BaseSource;
import com.newsreader.app.source.CategoryRules;
import com.newsreader.app.source.RawArticle;
import com.newsreader.app.source.SourceRegistry;
import com.newsreader.app.util.AppExecutors;
import com.newsreader.app.util.HtmlUtil;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** 信息流聚合、缓存与刷新逻辑。 */
public class NewsRepository {
    public interface FeedCallback {
        void onData(List<FeedArticle> list);

        void onError(String message);
    }

    private static final long POOL_TTL = 3L * 24 * 3600 * 1000;
    private static final int FEED_SIZE = 100;
    private static final int MAX_HOT = 4;
    /** 综合新闻由各板块配额混合：16+18+16+14+14+14+8 = 100。 */
    private static final String[] MIX_CATEGORIES = {"国际", "国内", "地方", "科技", "财经", "体育", "娱乐"};
    private static final int[] MIX_QUOTA = {16, 18, 16, 14, 14, 14, 8};

    private static volatile NewsRepository instance;
    private final Context appContext;
    private final AppDatabase db;
    private final SettingsStore settings;
    private final Map<String, List<FeedArticle>> cache = new ConcurrentHashMap<>();

    private NewsRepository(Context context) {
        appContext = context.getApplicationContext();
        db = AppDatabase.get(appContext);
        settings = SettingsStore.get(appContext);
    }

    public static NewsRepository get(Context context) {
        if (instance == null) {
            synchronized (NewsRepository.class) {
                if (instance == null) {
                    instance = new NewsRepository(context);
                }
            }
        }
        return instance;
    }

    public SettingsStore settings() {
        return settings;
    }

    /** 地方新闻的缓存 key 带上省份/城市，切换地区后自动重新加载。 */
    public String keyFor(String category) {
        if ("地方".equals(category)) {
            return "地方@" + settings.getProvince() + ":" + settings.getCity();
        }
        return category;
    }

    public List<FeedArticle> getCached(String key) {
        return cache.get(key);
    }

    public void loadFeed(final String category, final String key, boolean force, final FeedCallback cb) {
        if (!force && cache.containsKey(key)) {
            final List<FeedArticle> cached = new ArrayList<>(cache.get(key));
            AppExecutors.main(() -> cb.onData(cached));
            return;
        }
        AppExecutors.io(() -> {
            List<FeedArticle> result;
            String error = null;
            try {
                result = fetchAndStore(category);
            } catch (Exception e) {
                result = new ArrayList<>();
                error = e.getMessage();
            }
            if (result.isEmpty()) {
                long since = System.currentTimeMillis() - POOL_TTL;
                List<FeedArticle> fallback = filterHidden(db.feedDao().recentByCategory(category, since, FEED_SIZE));
                if (!fallback.isEmpty()) {
                    result = fallback;
                    error = null;
                }
            }
            if (result.isEmpty() && error != null) {
                final String msg = error;
                AppExecutors.main(() -> cb.onError(msg));
                return;
            }
            cache.put(key, result);
            final List<FeedArticle> out = new ArrayList<>(result);
            AppExecutors.main(() -> cb.onData(out));
        });
    }

    /** 刷新：优先插入新新闻；若无更新，则从最近 3 天缓存池随机更换一批。 */
    public void refreshFeed(final String category, final String key, final List<String> currentUrls, final FeedCallback cb) {
        AppExecutors.io(() -> {
            List<FeedArticle> fresh = new ArrayList<>();
            try {
                fresh = fetchAndStore(category);
            } catch (Exception ignored) {
            }
            List<FeedArticle> current = cache.get(key);
            if (current == null) {
                current = new ArrayList<>();
            }
            Set<String> seen = new HashSet<>();
            if (currentUrls != null) {
                seen.addAll(currentUrls);
            }
            for (FeedArticle a : current) {
                seen.add(a.url);
            }
            List<FeedArticle> newer = new ArrayList<>();
            for (FeedArticle a : fresh) {
                if (!seen.contains(a.url)) {
                    newer.add(a);
                }
            }
            List<FeedArticle> next = new ArrayList<>();
            if (!newer.isEmpty()) {
                next.addAll(newer);
                Set<String> added = new HashSet<>();
                for (FeedArticle a : next) {
                    added.add(a.url);
                }
                for (FeedArticle a : current) {
                    if (added.add(a.url)) {
                        next.add(a);
                    }
                }
                if (next.size() > FEED_SIZE) {
                    next = new ArrayList<>(next.subList(0, FEED_SIZE));
                }
            } else {
                long since = System.currentTimeMillis() - POOL_TTL;
                List<FeedArticle> pool = filterHidden(db.feedDao().recentByCategory(category, since, 600));
                List<FeedArticle> shuffled = new ArrayList<>(pool);
                Collections.shuffle(shuffled);
                List<FeedArticle> pick = new ArrayList<>();
                Set<String> picked = new HashSet<>();
                for (FeedArticle a : shuffled) {
                    if (pick.size() >= FEED_SIZE) {
                        break;
                    }
                    if (seen.contains(a.url)) {
                        continue;
                    }
                    if (picked.add(a.url)) {
                        pick.add(a);
                    }
                }
                for (FeedArticle a : shuffled) {
                    if (pick.size() >= FEED_SIZE) {
                        break;
                    }
                    if (picked.add(a.url)) {
                        pick.add(a);
                    }
                }
                if (!pick.isEmpty()) {
                    next = pick;
                } else if (!fresh.isEmpty()) {
                    next = fresh;
                } else {
                    next = current;
                }
            }
            sortFeed(next);
            cache.put(key, next);
            final List<FeedArticle> out = new ArrayList<>(next);
            AppExecutors.main(() -> cb.onData(out));
        });
    }

    private List<FeedArticle> fetchAndStore(String category) {
        long now = System.currentTimeMillis();
        List<FeedArticle> list;
        if ("综合".equals(category)) {
            list = buildComposite(category, now);
        } else {
            list = buildCategory(category, now);
        }
        if (!list.isEmpty()) {
            db.feedDao().insertAll(list);
            db.feedDao().deleteOlder(now - POOL_TTL);
        }
        List<FeedArticle> visible = filterHidden(list);
        if (visible.size() > FEED_SIZE) {
            visible = new ArrayList<>(visible.subList(0, FEED_SIZE));
        }
        return visible;
    }

    /** 普通分类：抓取 -> 规则过滤 -> 去重 -> 热点与排序。 */
    private List<FeedArticle> buildCategory(String category, long now) {
        List<RawArticle> raw = CategoryRules.apply(category, collectRaw(category));
        List<FeedArticle> list = dedupe(category, raw, now);
        if ("体育".equals(category)) {
            // 体育：按 欧洲足球-中国足球-其他足球-篮球-奥运/亚运-赛车-网球-其他体育 分档
            Collections.sort(list, (a, b) -> {
                if (a.priority != b.priority) {
                    return Integer.compare(a.priority, b.priority);
                }
                return Long.compare(b.publishTime, a.publishTime);
            });
        } else {
            Collections.sort(list, (a, b) -> Long.compare(b.publishTime, a.publishTime));
        }
        markTopHot(list, MAX_HOT);
        sortFeed(list);
        return list;
    }

    /** 综合：把国际/国内/地方/科技/财经/体育与少量娱乐内容按配额轮转混合。 */
    private List<FeedArticle> buildComposite(String category, long now) {
        Map<String, List<RawArticle>> rawBy = collectRawMulti(MIX_CATEGORIES);
        Map<String, List<FeedArticle>> chosen = new LinkedHashMap<>();
        Set<String> usedTitles = new HashSet<>();
        for (int i = 0; i < MIX_CATEGORIES.length; i++) {
            String sub = MIX_CATEGORIES[i];
            List<RawArticle> raw = CategoryRules.apply(sub, rawBy.get(sub));
            List<FeedArticle> items = dedupe(sub, raw, now);
            if ("体育".equals(sub)) {
                Collections.sort(items, (a, b) -> {
                    if (a.priority != b.priority) {
                        return Integer.compare(a.priority, b.priority);
                    }
                    return Long.compare(b.publishTime, a.publishTime);
                });
            } else {
                Collections.sort(items, (a, b) -> Long.compare(b.publishTime, a.publishTime));
            }
            List<FeedArticle> pick = new ArrayList<>();
            for (FeedArticle a : items) {
                if (pick.size() >= MIX_QUOTA[i]) {
                    break;
                }
                String k = HtmlUtil.normalizeTitle(a.title);
                if (k.isEmpty() || !usedTitles.add(k)) {
                    continue;
                }
                pick.add(a);
            }
            chosen.put(sub, pick);
        }
        List<FeedArticle> mixed = new ArrayList<>();
        int max = 0;
        for (List<FeedArticle> l : chosen.values()) {
            max = Math.max(max, l.size());
        }
        for (int i = 0; i < max; i++) {
            for (String sub : MIX_CATEGORIES) {
                List<FeedArticle> pick = chosen.get(sub);
                if (i < pick.size()) {
                    mixed.add(pick.get(i));
                }
            }
        }
        int idx = 0;
        for (FeedArticle a : mixed) {
            a.category = category;
            a.isHot = idx < MAX_HOT;
            a.priority = idx;
            idx++;
        }
        sortFeed(mixed);
        return mixed;
    }

    private List<FeedArticle> dedupe(String category, List<RawArticle> all, long now) {
        Map<String, FeedArticle> byTitle = new LinkedHashMap<>();
        List<String> keywords = settings.getFilterKeywords();
        for (RawArticle raw : all) {
            if (raw.title == null || raw.title.trim().isEmpty() || raw.url == null || raw.url.trim().isEmpty()) {
                continue;
            }
            if (matchesKeywords(raw.title + " " + raw.summary + " " + raw.tags, keywords)) {
                continue;
            }
            String key = HtmlUtil.normalizeTitle(raw.title);
            if (key.isEmpty()) {
                continue;
            }
            FeedArticle existing = byTitle.get(key);
            FeedArticle a = raw.toFeed(now);
            a.category = category;
            if (existing == null) {
                byTitle.put(key, a);
            } else if (a.publishTime > existing.publishTime) {
                byTitle.put(key, a);
            }
        }
        return new ArrayList<>(byTitle.values());
    }

    private static void markTopHot(List<FeedArticle> list, int hotCount) {
        for (int i = 0; i < list.size(); i++) {
            list.get(i).isHot = i < hotCount;
        }
    }

    private List<RawArticle> collectRaw(String category) {
        Map<String, List<RawArticle>> one = collectRawMulti(new String[]{category});
        List<RawArticle> list = one.get(category);
        return list != null ? list : new ArrayList<>();
    }

    /** 并发抓取若干分类的源，返回 分类 -> 原始条目；单源失败不影响整体。 */
    private Map<String, List<RawArticle>> collectRawMulti(String[] categories) {
        Map<String, List<RawArticle>> out = new LinkedHashMap<>();
        List<String> taskCats = new ArrayList<>();
        List<BaseSource> taskSources = new ArrayList<>();
        for (String cat : categories) {
            out.put(cat, new ArrayList<>());
            for (BaseSource source : SourceRegistry.sourcesFor(cat, settings.getProvince(), settings.getCity())) {
                taskCats.add(cat);
                taskSources.add(source);
            }
        }
        if (taskSources.isEmpty()) {
            return out;
        }
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(8, taskSources.size()));
        List<Future<List<RawArticle>>> futures = new ArrayList<>();
        for (int i = 0; i < taskSources.size(); i++) {
            final String cat = taskCats.get(i);
            final BaseSource source = taskSources.get(i);
            futures.add(pool.submit(() -> {
                try {
                    return source.fetch(cat);
                } catch (Exception e) {
                    return new ArrayList<RawArticle>();
                }
            }));
        }
        long deadline = System.currentTimeMillis() + 28000;
        for (int i = 0; i < futures.size(); i++) {
            try {
                long remain = Math.max(1, deadline - System.currentTimeMillis());
                List<RawArticle> part = futures.get(i).get(remain, TimeUnit.MILLISECONDS);
                if (part != null) {
                    out.get(taskCats.get(i)).addAll(part);
                }
            } catch (Exception ignored) {
            }
        }
        pool.shutdownNow();
        return out;
    }

    private static void sortFeed(List<FeedArticle> list) {
        Collections.sort(list, (a, b) -> {
            if (a.isHot != b.isHot) {
                return a.isHot ? -1 : 1;
            }
            if (a.priority != b.priority) {
                return Integer.compare(a.priority, b.priority);
            }
            return Long.compare(b.publishTime, a.publishTime);
        });
    }

    public List<HiddenRule> getHiddenRules() {
        return db.hiddenRuleDao().all();
    }

    public void addHiddenRule(String type, String value) {
        HiddenRule rule = new HiddenRule();
        rule.type = type;
        rule.value = value;
        rule.createdAt = System.currentTimeMillis();
        db.hiddenRuleDao().insert(rule);
        // 清空内存缓存，让信息流下次按新规则重新过滤
        cache.clear();
    }

    /** 过滤关键词变化后清空内存缓存，下次加载重新抓取。 */
    public void clearMemoryCache() {
        cache.clear();
    }

    /** 移除一条"不显示此类新闻"屏蔽关键词。 */
    public void removeHiddenRule(String type, String value) {
        db.hiddenRuleDao().deleteByTypeValue(type, value);
        cache.clear();
    }

    public List<FeedArticle> filterHidden(List<FeedArticle> list) {
        List<HiddenRule> rules = db.hiddenRuleDao().all();
        List<String> keywords = settings.getFilterKeywords();
        if (rules.isEmpty() && keywords.isEmpty()) {
            return new ArrayList<>(list);
        }
        List<FeedArticle> out = new ArrayList<>();
        for (FeedArticle a : list) {
            if (isHidden(a, rules) || matchesKeywords(a.title + " " + a.summary + " " + a.tags, keywords)) {
                continue;
            }
            out.add(a);
        }
        return out;
    }

    /** 文本中是否包含任一过滤关键词（忽略大小写）。 */
    public static boolean matchesKeywords(String text, List<String> keywords) {
        if (text == null || keywords == null || keywords.isEmpty()) {
            return false;
        }
        String lower = text.toLowerCase();
        for (String k : keywords) {
            if (k == null) {
                continue;
            }
            String kw = k.trim().toLowerCase();
            if (!kw.isEmpty() && lower.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isHidden(FeedArticle a, List<HiddenRule> rules) {
        if (rules == null) {
            return false;
        }
        for (HiddenRule r : rules) {
            if (r.value == null || r.value.trim().isEmpty()) {
                continue;
            }
            String v = r.value.trim();
            switch (r.type == null ? "" : r.type) {
                case "AUTHOR":
                    if (containsIgnoreCase(a.author, v)) {
                        return true;
                    }
                    break;
                case "SOURCE":
                    if (containsIgnoreCase(a.source, v)) {
                        return true;
                    }
                    break;
                case "CATEGORY":
                    if (containsIgnoreCase(a.category, v)) {
                        return true;
                    }
                    break;
                case "KEYWORD":
                    if (containsIgnoreCase(a.title, v) || containsIgnoreCase(a.summary, v)
                            || containsIgnoreCase(a.tags, v)) {
                        return true;
                    }
                    break;
                case "TAG":
                default:
                    if (containsIgnoreCase(a.tags, v) || containsIgnoreCase(a.title, v)) {
                        return true;
                    }
                    break;
            }
        }
        return false;
    }

    private static boolean containsIgnoreCase(String text, String value) {
        if (text == null || value == null) {
            return false;
        }
        return text.toLowerCase().contains(value.toLowerCase());
    }

    /** 最近 3 天的全部分类新闻池，供推荐/兴趣/随机刷新使用（已应用关键词过滤与屏蔽规则）。 */
    public List<FeedArticle> recentPool() {
        long since = System.currentTimeMillis() - POOL_TTL;
        return filterHidden(db.feedDao().recentAll(since));
    }

    public void clearCache() {
        cache.clear();
    }

    public void clearAllData() {
        cache.clear();
        AppExecutors.io(() -> db.feedDao().clear());
    }
}
