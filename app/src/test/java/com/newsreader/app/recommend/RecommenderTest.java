package com.newsreader.app.recommend;

import com.newsreader.app.data.entity.FeedArticle;
import com.newsreader.app.data.entity.ReadEvent;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class RecommenderTest {
    private static FeedArticle article(String url, String title, String category, String tags, String source,
                                       boolean hot, long publishTime) {
        FeedArticle a = new FeedArticle();
        a.url = url;
        a.title = title;
        a.category = category;
        a.tags = tags;
        a.source = source;
        a.isHot = hot;
        a.publishTime = publishTime;
        return a;
    }

    @Test
    public void learnedProfileRanksMatchingCategoryHigher() {
        long now = System.currentTimeMillis();
        ReadEvent e = new ReadEvent();
        e.url = "u-read";
        e.title = "人工智能芯片取得新突破";
        e.category = "科技";
        e.tags = "人工智能,芯片";
        e.source = "央视新闻";
        e.dwellMs = 60000;
        e.progress = 1f;
        e.readAt = now - 3600_000L;
        List<ReadEvent> events = new ArrayList<>();
        events.add(e);

        Recommender.Profile profile = Recommender.buildProfile(events, null, now);
        assertTrue(!profile.isEmpty());

        FeedArticle ai = article("u1", "人工智能芯片产业观察", "科技", "人工智能,芯片", "央视新闻", false, now - 7200_000L);
        FeedArticle sports = article("u2", "足球联赛最新战报", "体育", "足球,联赛", "网易新闻", true, now - 7200_000L);
        double aiScore = Recommender.score(ai, profile, now);
        double sportsScore = Recommender.score(sports, profile, now);
        assertTrue("兴趣匹配的新闻得分应更高", aiScore > sportsScore);
    }

    @Test
    public void recommendExcludesReadUrlsAndLimitsPerSource() {
        long now = System.currentTimeMillis();
        List<FeedArticle> pool = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            pool.add(article("a" + i, "科技新闻标题" + i, "科技", "科技", "央视新闻", false, now - i * 60000L));
        }
        for (int i = 0; i < 8; i++) {
            pool.add(article("b" + i, "体育新闻标题" + i, "体育", "体育", "网易新闻", false, now - i * 60000L));
        }
        pool.add(article("read", "已读新闻", "科技", "科技", "央视新闻", false, now));
        List<FeedArticle> result = Recommender.recommend(pool, null, null, new HashSet<>(Collections.singletonList("read")), now, 10);
        for (FeedArticle a : result) {
            assertTrue(!"read".equals(a.url));
        }
        // 多样性控制：同一来源最多 5 条
        int cctv = 0;
        for (FeedArticle a : result) {
            if ("央视新闻".equals(a.source)) {
                cctv++;
            }
        }
        assertEquals(10, result.size());
        assertEquals(5, cctv);
    }

    @Test
    public void coldStartPrefersHotAndFresh() {
        long now = System.currentTimeMillis();
        FeedArticle hot = article("hot", "热点新闻", "国内", "", "央视新闻", true, now - 60000L);
        FeedArticle old = article("old", "旧新闻", "国内", "", "央视新闻", false, now - 5L * 24 * 3600 * 1000);
        List<FeedArticle> pool = Arrays.asList(old, hot);
        List<FeedArticle> result = Recommender.recommend(pool, null, null, null, now, 10);
        assertEquals("hot", result.get(0).url);
    }

    @Test
    public void splitTagsAndBigramsWork() {
        assertEquals(Arrays.asList("人工智能", "芯片"), Recommender.splitTags("人工智能，芯片"));
        assertTrue(Recommender.bigrams("AI芯片").contains("ai"));
        assertTrue(Recommender.bigrams("AI芯片").contains("芯片"));
    }
}
