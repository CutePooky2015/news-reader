package com.newsreader.app.recommend;

import com.newsreader.app.data.entity.Favorite;
import com.newsreader.app.data.entity.FeedArticle;
import com.newsreader.app.data.entity.ReadEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 纯本地轻量推荐算法（不依赖任何模型）：
 * 阅读行为画像（分类/标签/来源/标题二元词，按时间衰减、停留与进度加权）
 * 与候选新闻做加权匹配，叠加新鲜度与热点，最后做来源多样性控制。
 */
public final class Recommender {
    public static class Profile {
        public final Map<String, Double> categories = new HashMap<>();
        public final Map<String, Double> tags = new HashMap<>();
        public final Map<String, Double> sources = new HashMap<>();
        public final Map<String, Double> keywords = new HashMap<>();
        public double totalWeight;

        public boolean isEmpty() {
            return totalWeight <= 0;
        }
    }

    private Recommender() {
    }

    public static Profile buildProfile(List<ReadEvent> events, List<Favorite> favorites, long now) {
        Profile p = new Profile();
        if (events != null) {
            for (ReadEvent e : events) {
                double days = Math.max(0, (now - e.readAt) / 86400000.0);
                double dwell = 0.5 + Math.min(e.dwellMs / 60000.0, 2.0);
                double progress = 0.5 + Math.max(0, Math.min(e.progress, 1.0));
                double w = Math.pow(0.9, days) * dwell * progress;
                add(p, e.category, e.tags, e.source, e.title, w);
            }
        }
        if (favorites != null) {
            for (Favorite f : favorites) {
                double days = Math.max(0, (now - f.savedAt) / 86400000.0);
                double w = Math.pow(0.9, days) * 1.2;
                add(p, f.category, f.tags, f.source, f.title, w);
            }
        }
        return p;
    }

    private static void add(Profile p, String category, String tags, String source, String title, double w) {
        if (w <= 0) {
            return;
        }
        p.totalWeight += w;
        if (category != null && !category.isEmpty()) {
            inc(p.categories, category, w);
        }
        if (source != null && !source.isEmpty()) {
            inc(p.sources, source, w * 0.6);
        }
        for (String t : splitTags(tags)) {
            inc(p.tags, t, w * 1.2);
        }
        for (String k : bigrams(title)) {
            inc(p.keywords, k, w * 0.25);
        }
    }

    private static void inc(Map<String, Double> map, String key, double w) {
        Double old = map.get(key);
        map.put(key, (old == null ? 0 : old) + w);
    }

    public static List<String> splitTags(String tags) {
        List<String> list = new ArrayList<>();
        if (tags == null) {
            return list;
        }
        for (String t : tags.split("[,，、\\s]+")) {
            String s = t.trim();
            if (!s.isEmpty() && !list.contains(s)) {
                list.add(s);
            }
        }
        return list;
    }

    public static List<String> bigrams(String text) {
        List<String> list = new ArrayList<>();
        if (text == null) {
            return list;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isLetterOrDigit(c)) {
                sb.append(Character.toLowerCase(c));
            }
        }
        String s = sb.toString();
        for (int i = 0; i + 1 < s.length(); i++) {
            String gram = s.substring(i, i + 2);
            if (!list.contains(gram)) {
                list.add(gram);
            }
        }
        return list;
    }

    /** 对候选池排序并返回推荐列表。 */
    public static List<FeedArticle> recommend(List<FeedArticle> pool, List<ReadEvent> events, List<Favorite> favorites,
                                              Set<String> readUrls, long now, int limit) {
        Profile p = buildProfile(events, favorites, now);
        List<FeedArticle> candidates = new ArrayList<>();
        for (FeedArticle a : pool) {
            if (readUrls != null && readUrls.contains(a.url)) {
                continue;
            }
            candidates.add(a);
        }
        if (candidates.isEmpty()) {
            candidates.addAll(pool);
        }
        final Map<FeedArticle, Double> scores = new IdentityHashMap<>();
        for (FeedArticle a : candidates) {
            scores.put(a, p.isEmpty() ? coldScore(a, now) : score(a, p, now));
        }
        candidates.sort((a, b) -> Double.compare(scores.get(b), scores.get(a)));

        List<FeedArticle> out = new ArrayList<>();
        Map<String, Integer> sourceCount = new HashMap<>();
        Set<String> picked = new HashSet<>();
        for (FeedArticle a : candidates) {
            if (out.size() >= limit) {
                break;
            }
            String src = a.source == null ? "" : a.source;
            int c = sourceCount.containsKey(src) ? sourceCount.get(src) : 0;
            if (c >= 5) {
                continue;
            }
            sourceCount.put(src, c + 1);
            if (picked.add(a.url)) {
                out.add(a);
            }
        }
        for (FeedArticle a : candidates) {
            if (out.size() >= limit) {
                break;
            }
            if (picked.add(a.url)) {
                out.add(a);
            }
        }
        return out;
    }

    public static double coldScore(FeedArticle a, long now) {
        double freshness = freshness(a.publishTime, now);
        return 0.6 * freshness + (a.isHot ? 0.4 : 0.0);
    }

    public static double score(FeedArticle a, Profile p, long now) {
        if (p == null || p.isEmpty()) {
            return coldScore(a, now);
        }
        double total = p.totalWeight;
        double sum = 0;
        double hit = 0;

        // 分类
        sum += 3.0;
        hit += 3.0 * norm(weight(p.categories, a.category), total);
        // 标签
        for (String t : splitTags(a.tags)) {
            sum += 2.0;
            hit += 2.0 * norm(weight(p.tags, t), total * 1.2);
        }
        // 标题关键词
        for (String k : bigrams(a.title)) {
            sum += 0.4;
            hit += 0.4 * norm(weight(p.keywords, k), total * 0.25);
        }
        // 来源
        sum += 0.6;
        hit += 0.6 * norm(weight(p.sources, a.source), total * 0.6);

        double sim = sum > 0 ? hit / sum : 0;
        double fresh = freshness(a.publishTime, now);
        double hot = a.isHot ? 1.0 : 0.0;
        double sourceAffinity = norm(weight(p.sources, a.source), total * 0.6);
        return 0.55 * sim + 0.25 * fresh + 0.15 * hot + 0.05 * sourceAffinity;
    }

    private static double weight(Map<String, Double> map, String key) {
        if (key == null) {
            return 0;
        }
        Double v = map.get(key);
        return v == null ? 0 : v;
    }

    private static double norm(double value, double scale) {
        if (scale <= 0 || value <= 0) {
            return 0;
        }
        return Math.min(1.0, value / scale);
    }

    private static double freshness(long publishTime, long now) {
        if (publishTime <= 0) {
            return 0.3;
        }
        double hours = Math.max(0, (now - publishTime) / 3600000.0);
        return Math.exp(-hours / 24.0);
    }
}
