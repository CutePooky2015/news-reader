package com.newsreader.app.source;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ArticleCleanerTest {
    @Test
    public void removesScriptsAdsAndKeepsContent() {
        String html = "<div class=\"content\"><p>第一段正文内容。</p>"
                + "<script>alert('x')</script>"
                + "<div class=\"ad-banner\">这是广告内容</div>"
                + "<p class=\"share-box\">分享到微博</p>"
                + "<img data-src=\"//img.example.com/a.jpg\" src=\"data:image/gif;base64,xxx\"/>"
                + "<p>第二段正文内容。</p></div>";
        String cleaned = ArticleCleaner.cleanHtml(html);
        assertTrue(cleaned.contains("第一段正文内容"));
        assertTrue(cleaned.contains("第二段正文内容"));
        assertFalse(cleaned.contains("alert"));
        assertFalse(cleaned.contains("这是广告内容"));
        assertFalse(cleaned.contains("分享到微博"));
        assertTrue(cleaned.contains("src=\"https://img.example.com/a.jpg\""));
        assertFalse(cleaned.contains("data-src"));
        assertFalse(cleaned.contains("data:image"));
    }

    @Test
    public void stripsEventAttributes() {
        String html = "<p onclick=\"evil()\" style=\"color:red\" class=\"x\">正文段落内容足够长。</p>";
        String cleaned = ArticleCleaner.cleanHtml(html);
        assertTrue(cleaned.contains("<p>正文段落内容足够长。</p>"));
        assertFalse(cleaned.contains("onclick"));
        assertFalse(cleaned.contains("style"));
    }
}
