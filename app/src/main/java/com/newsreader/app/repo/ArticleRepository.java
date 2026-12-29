package com.newsreader.app.repo;

import android.content.Context;

import com.newsreader.app.data.AppDatabase;
import com.newsreader.app.data.entity.Favorite;
import com.newsreader.app.data.entity.FeedArticle;
import com.newsreader.app.data.entity.HiddenRule;
import com.newsreader.app.data.entity.HistoryItem;
import com.newsreader.app.data.entity.InterestTag;
import com.newsreader.app.data.entity.ReadEvent;
import com.newsreader.app.data.entity.ReadingItem;
import com.newsreader.app.recommend.Recommender;
import com.newsreader.app.source.ArticleExtractor;
import com.newsreader.app.source.RawArticle;
import com.newsreader.app.util.AppExecutors;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** 文章内容、历史、收藏、阅读列表、隐藏规则、兴趣标签、阅读行为与推荐数据入口。 */
public class ArticleRepository {
    public interface SimpleCallback {
        void onDone();
    }

    public interface ContentCallback {
        void onContent(String contentHtml, boolean fromLocal);

        void onError(String message);
    }

    public interface BoolCallback {
        void onResult(boolean value);
    }

    public interface ListCallback<T> {
        void onList(List<T> list);
    }

    public interface TagsCallback {
        void onTags(List<String> tags);
    }

    public static final int MAX_TOTAL_TAGS = 20;
    public static final int MAX_TAGS_PER_DIALOG = 10;

    private static volatile ArticleRepository instance;
    private final AppDatabase db;
    private final NewsRepository newsRepository;
    private final Map<String, String> contentCache = new ConcurrentHashMap<>();

    private ArticleRepository(Context context) {
        db = AppDatabase.get(context.getApplicationContext());
        newsRepository = NewsRepository.get(context.getApplicationContext());
    }

    public static ArticleRepository get(Context context) {
        if (instance == null) {
            synchronized (ArticleRepository.class) {
                if (instance == null) {
                    instance = new ArticleRepository(context);
                }
            }
        }
        return instance;
    }

    // ---------------- 浏览历史 ----------------
    public void recordHistory(final String url, final String title, final String source) {
        AppExecutors.io(() -> {
            long now = System.currentTimeMillis();
            db.historyDao().deleteOlder(now - 7L * 24 * 3600 * 1000);
            // 同一篇文章保留最新一次访问
            db.historyDao().deleteByUrl(url);
            HistoryItem item = new HistoryItem();
            item.url = url;
            item.title = title == null ? "" : title;
            item.source = source == null ? "" : source;
            item.visitedAt = now;
            db.historyDao().insert(item);
        });
    }

    public void listHistory(final ListCallback<HistoryItem> cb) {
        AppExecutors.io(() -> {
            db.historyDao().deleteOlder(System.currentTimeMillis() - 7L * 24 * 3600 * 1000);
            final List<HistoryItem> list = db.historyDao().all();
            AppExecutors.main(() -> cb.onList(list));
        });
    }

    public void deleteHistory(final long id) {
        AppExecutors.io(() -> db.historyDao().deleteById(id));
    }

    // ---------------- 收藏 ----------------
    public void isFavorite(final String url, final BoolCallback cb) {
        AppExecutors.io(() -> {
            final boolean fav = db.favoriteDao().count(url) > 0;
            AppExecutors.main(() -> cb.onResult(fav));
        });
    }

    public void addFavorite(final RawArticle article, final String contentHtml, final SimpleCallback cb) {
        AppExecutors.io(() -> {
            Favorite f = new Favorite();
            f.url = article.url;
            f.title = article.title == null ? "" : article.title;
            f.source = article.source == null ? "" : article.source;
            f.category = article.category == null ? "" : article.category;
            f.tags = article.tags == null ? "" : article.tags;
            f.author = article.author == null ? "" : article.author;
            f.cover = article.cover == null ? "" : article.cover;
            f.publishTime = article.publishTime;
            f.contentHtml = contentHtml == null ? "" : contentHtml;
            f.savedAt = System.currentTimeMillis();
            db.favoriteDao().insert(f);
            AppExecutors.main(cb::onDone);
        });
    }

    public void removeFavorite(final String url, final SimpleCallback cb) {
        AppExecutors.io(() -> {
            db.favoriteDao().delete(url);
            AppExecutors.main(cb::onDone);
        });
    }

    public void getFavorite(final String url, final ListCallback<Favorite> cb) {
        AppExecutors.io(() -> {
            final Favorite f = db.favoriteDao().find(url);
            final List<Favorite> list = new ArrayList<>();
            if (f != null) {
                list.add(f);
            }
            AppExecutors.main(() -> cb.onList(list));
        });
    }

    public void listFavorites(final ListCallback<Favorite> cb) {
        AppExecutors.io(() -> {
            final List<Favorite> list = db.favoriteDao().all();
            AppExecutors.main(() -> cb.onList(list));
        });
    }

    // ---------------- 阅读列表 ----------------
    public void addReading(final RawArticle article, final SimpleCallback cb) {
        AppExecutors.io(() -> {
            ReadingItem item = new ReadingItem();
            item.url = article.url;
            item.title = article.title == null ? "" : article.title;
            item.source = article.source == null ? "" : article.source;
            item.addedAt = System.currentTimeMillis();
            db.readingDao().insert(item);
            AppExecutors.main(cb::onDone);
        });
    }

    public void removeReading(final String url, final SimpleCallback cb) {
        AppExecutors.io(() -> {
            db.readingDao().delete(url);
            AppExecutors.main(cb::onDone);
        });
    }

    public void listReading(final ListCallback<ReadingItem> cb) {
        AppExecutors.io(() -> {
            db.readingDao().deleteOlder(System.currentTimeMillis() - 3L * 24 * 3600 * 1000);
            final List<ReadingItem> list = db.readingDao().all();
            AppExecutors.main(() -> cb.onList(list));
        });
    }

    // ---------------- 不显示此类新闻 ----------------
    public void addHiddenRule(final String type, final String value) {
        AppExecutors.io(() -> {
            HiddenRule rule = new HiddenRule();
            rule.type = type;
            rule.value = value;
            rule.createdAt = System.currentTimeMillis();
            db.hiddenRuleDao().insert(rule);
            newsRepository.clearCache();
        });
    }

    // ---------------- 我感兴趣的标签 ----------------
    public void listInterestTags(final TagsCallback cb) {
        AppExecutors.io(() -> {
            List<InterestTag> tags = db.interestDao().all();
            final List<String> out = new ArrayList<>();
            for (InterestTag t : tags) {
                out.add(t.tag);
            }
            AppExecutors.main(() -> cb.onTags(out));
        });
    }

    public void addInterestTags(final List<String> tags, final TagsCallback cb) {
        AppExecutors.io(() -> {
            int current = db.interestDao().count();
            for (String tag : tags) {
                if (current >= MAX_TOTAL_TAGS) {
                    break;
                }
                String t = tag.trim();
                if (t.isEmpty()) {
                    continue;
                }
                boolean exists = false;
                for (InterestTag item : db.interestDao().all()) {
                    if (item.tag.equals(t)) {
                        exists = true;
                        break;
                    }
                }
                if (exists) {
                    continue;
                }
                InterestTag item = new InterestTag();
                item.tag = t;
                item.createdAt = System.currentTimeMillis();
                db.interestDao().insert(item);
                current++;
            }
            List<InterestTag> all = db.interestDao().all();
            final List<String> out = new ArrayList<>();
            for (InterestTag item : all) {
                out.add(item.tag);
            }
            AppExecutors.main(() -> cb.onTags(out));
        });
    }

    public void removeInterestTag(final String tag, final TagsCallback cb) {
        AppExecutors.io(() -> {
            db.interestDao().delete(tag);
            List<InterestTag> all = db.interestDao().all();
            final List<String> out = new ArrayList<>();
            for (InterestTag item : all) {
                out.add(item.tag);
            }
            AppExecutors.main(() -> cb.onTags(out));
        });
    }

    // ---------------- 正文加载 ----------------
    public void loadContent(final RawArticle article, final ContentCallback cb) {
        final String url = article.url;
        String mem = contentCache.get(url);
        if (mem != null && !mem.isEmpty()) {
            cb.onContent(mem, true);
            return;
        }
        AppExecutors.io(() -> {
            // 1. 收藏的完整正文优先（离线可读）
            final Favorite fav = db.favoriteDao().find(url);
            if (fav != null && fav.contentHtml != null && !fav.contentHtml.trim().isEmpty()) {
                contentCache.put(url, fav.contentHtml);
                AppExecutors.main(() -> cb.onContent(fav.contentHtml, true));
                return;
            }
            // 2. 新闻池里缓存的正文
            final FeedArticle cached = db.feedDao().find(url);
            if (cached != null && cached.contentHtml != null && !cached.contentHtml.trim().isEmpty()) {
                contentCache.put(url, cached.contentHtml);
                AppExecutors.main(() -> cb.onContent(cached.contentHtml, true));
                return;
            }
            // 3. 联网抓取并清洗
            try {
                ArticleExtractor.Result result = ArticleExtractor.extract(url);
                final String html = result.contentHtml;
                contentCache.put(url, html);
                if (cached != null) {
                    db.feedDao().updateContent(url, html);
                }
                AppExecutors.main(() -> cb.onContent(html, false));
            } catch (Exception e) {
                AppExecutors.main(() -> cb.onError(e.getMessage() == null ? "加载失败" : e.getMessage()));
            }
        });
    }

    public String getCachedContent(String url) {
        return contentCache.get(url);
    }

    /** 刷新正文：跳过缓存重新抓取，并同步更新已收藏/已缓存的内容。 */
    public void refreshContent(final RawArticle article, final ContentCallback cb) {
        AppExecutors.io(() -> {
            try {
                ArticleExtractor.Result result = ArticleExtractor.extract(article.url);
                final String html = result.contentHtml;
                contentCache.put(article.url, html);
                FeedArticle cached = db.feedDao().find(article.url);
                if (cached != null) {
                    db.feedDao().updateContent(article.url, html);
                }
                Favorite fav = db.favoriteDao().find(article.url);
                if (fav != null) {
                    fav.contentHtml = html;
                    fav.savedAt = System.currentTimeMillis();
                    db.favoriteDao().insert(fav);
                }
                AppExecutors.main(() -> cb.onContent(html, false));
            } catch (Exception e) {
                AppExecutors.main(() -> cb.onError(e.getMessage() == null ? "刷新失败" : e.getMessage()));
            }
        });
    }

    // ---------------- 阅读行为 ----------------
    public void recordRead(final ReadEvent event) {
        AppExecutors.io(() -> {
            db.readEventDao().insert(event);
            db.readEventDao().deleteOlder(System.currentTimeMillis() - 30L * 24 * 3600 * 1000);
        });
    }

    // ---------------- 推荐（底部左侧） ----------------
    public void loadRecommend(final boolean reshuffle, final NewsRepository.FeedCallback cb) {
        AppExecutors.io(() -> {
            long now = System.currentTimeMillis();
            List<FeedArticle> pool = newsRepository.filterHidden(newsRepository.recentPool());
            if (reshuffle) {
                Collections.shuffle(pool);
            }
            List<ReadEvent> events = db.readEventDao().since(now - 7L * 24 * 3600 * 1000);
            List<Favorite> favs = db.favoriteDao().recent();
            Set<String> readUrls = new HashSet<>();
            for (ReadEvent e : events) {
                readUrls.add(e.url);
            }
            for (Favorite f : favs) {
                readUrls.add(f.url);
            }
            final List<FeedArticle> result = Recommender.recommend(pool, events, favs, readUrls, now, 100);
            AppExecutors.main(() -> {
                if (result.isEmpty()) {
                    cb.onError("暂无推荐内容，请先刷新各分类新闻");
                } else {
                    cb.onData(result);
                }
            });
        });
    }

    // ---------------- 我感兴趣的 ----------------
    public void loadInterestFeed(final boolean reshuffle, final NewsRepository.FeedCallback cb) {
        AppExecutors.io(() -> {
            List<String> tags = new ArrayList<>();
            for (InterestTag t : db.interestDao().all()) {
                tags.add(t.tag);
            }
            if (tags.isEmpty()) {
                final List<FeedArticle> empty = new ArrayList<>();
                AppExecutors.main(() -> cb.onData(empty));
                return;
            }
            List<FeedArticle> pool = newsRepository.filterHidden(newsRepository.recentPool());
            if (reshuffle) {
                Collections.shuffle(pool);
            }
            final List<FeedArticle> result = matchInterests(pool, tags, 100);
            AppExecutors.main(() -> cb.onData(result));
        });
    }

    /** 按标签匹配：标题命中权重最高，其次标签/摘要。 */
    public static List<FeedArticle> matchInterests(List<FeedArticle> pool, List<String> tags, int limit) {
        List<FeedArticle> matched = new ArrayList<>();
        final Map<FeedArticle, Integer> scores = new java.util.IdentityHashMap<>();
        for (FeedArticle a : pool) {
            int score = 0;
            String title = a.title == null ? "" : a.title.toLowerCase();
            String aTags = (a.tags == null ? "" : a.tags).toLowerCase();
            String summary = a.summary == null ? "" : a.summary.toLowerCase();
            for (String raw : tags) {
                String t = raw.toLowerCase().trim();
                if (t.isEmpty()) {
                    continue;
                }
                if (title.contains(t)) {
                    score += 5;
                }
                if (aTags.contains(t)) {
                    score += 3;
                }
                if (summary.contains(t)) {
                    score += 1;
                }
            }
            if (score > 0) {
                matched.add(a);
                scores.put(a, score);
            }
        }
        Collections.sort(matched, (x, y) -> {
            int sx = scores.containsKey(x) ? scores.get(x) : 0;
            int sy = scores.containsKey(y) ? scores.get(y) : 0;
            if (sx != sy) {
                return Integer.compare(sy, sx);
            }
            return Long.compare(y.publishTime, x.publishTime);
        });
        if (matched.size() > limit) {
            return new ArrayList<>(matched.subList(0, limit));
        }
        return matched;
    }
}
