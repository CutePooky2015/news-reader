package com.newsreader.app.source;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ArticleExtractorTest {
    @Test
    public void parsesIfengAllData() throws Exception {
        String html = "<html><body><script>var allData = {\"docData\":{\"title\":\"凤凰测试标题\",\"source\":\"凤凰网\","
                + "\"author\":\"张三\",\"newsTime\":\"2026-12-29 09:20:34\",\"contentData\":{\"contentList\":"
                + "[{\"data\":\"<p>第一段正文内容。</p>\"},{\"data\":\"<p>第二段正文内容。</p>\"}]}},\"keywords\":[\"科技\",\"测试\"]};</script></body></html>";
        ArticleExtractor.Result r = ArticleExtractor.extractFromHtml("https://news.ifeng.com/c/8zFGVwPjHoA", html);
        assertEquals("凤凰测试标题", r.title);
        assertEquals("张三", r.author);
        assertTrue(r.contentHtml.contains("第一段正文内容"));
        assertTrue(r.contentHtml.contains("第二段正文内容"));
        assertFalse(r.contentHtml.contains("script"));
        assertEquals("科技,测试", r.tags);
        assertTrue(r.publishTime > 0);
    }

    @Test
    public void parsesCctvContentArea() throws Exception {
        String html = "<html><head><meta name=\"keywords\" content=\"测试 新闻\"></head><body>"
                + "<h1>央视测试标题</h1><div class=\"info\">2026-12-29 11:23:30 来源：央视网</div>"
                + "<div id=\"content_area\"><p>央视第一段正文内容。</p><script>alert(1)</script>"
                + "<div class=\"ad\">广告推广内容</div><p>央视第二段正文内容。</p></div></body></html>";
        ArticleExtractor.Result r = ArticleExtractor.extractFromHtml("https://news.cctv.com/2026/12/29/ARTI1.shtml", html);
        assertEquals("央视测试标题", r.title);
        assertTrue(r.contentHtml.contains("央视第一段正文内容"));
        assertTrue(r.contentHtml.contains("央视第二段正文内容"));
        assertFalse(r.contentHtml.contains("广告推广内容"));
        assertFalse(r.contentHtml.contains("alert"));
        assertTrue(r.publishTime > 0);
    }

    @Test
    public void parsesCctvContentDateScript() throws Exception {
        String html = "<html><head><title>央视脚本标题</title></head><body><script type=\"text/javascript\">"
                + "var contentdate  = '<p>脚本正文第一段内容。</p><p>脚本正文第二段内容。</p>'</script>"
                + "<div id=\"content_area\"></div><div class=\"fir\">点击收起全文</div></body></html>";
        ArticleExtractor.Result r = ArticleExtractor.extractFromHtml("https://news.cctv.com/2026/12/29/ARTI2.shtml", html);
        assertTrue(r.contentHtml.contains("脚本正文第一段内容"));
        assertTrue(r.contentHtml.contains("脚本正文第二段内容"));
        assertFalse(r.contentHtml.contains("点击收起全文"));
    }

    @Test
    public void parsesNetEasePostBody() throws Exception {
        String html = "<html><body><h1 class=\"post_title\">网易测试标题</h1>"
                + "<div class=\"post_info\">2026-12-29 10:00:00 来源：网易新闻</div>"
                + "<div class=\"post_body\"><p>网易正文第一段内容。</p><p>网易正文第二段内容。</p></div></body></html>";
        ArticleExtractor.Result r = ArticleExtractor.extractFromHtml("https://www.163.com/dy/article/LF8NDK7R053469LG.html", html);
        assertEquals("网易测试标题", r.title);
        assertTrue(r.contentHtml.contains("网易正文第一段内容"));
        assertFalse(r.contentHtml.contains("post_info"));
    }

    @Test
    public void parsesZaobaoJsonLd() throws Exception {
        String html = "<html><head><script type=\"application/ld+json\">"
                + "{\"@type\":\"NewsArticle\",\"headline\":\"早报测试标题\",\"datePublished\":\"2026-12-29T11:18:09+08:00\","
                + "\"articleBody\":\"早报第一段正文内容。\\n早报第二段正文内容。\"}</script></head><body></body></html>";
        ArticleExtractor.Result r = ArticleExtractor.extractFromHtml("https://www.zaobao.com/news/china/story20261229-10217937", html);
        assertEquals("早报测试标题", r.title);
        assertTrue(r.contentHtml.contains("早报第一段正文内容"));
        assertTrue(r.contentHtml.contains("早报第二段正文内容"));
        assertTrue(r.publishTime > 0);
    }

    @Test
    public void genericExtractorPicksMainParagraphContainer() throws Exception {
        String html = "<html><head><title>地方测试标题</title></head><body>"
                + "<div class=\"nav\"><a href=\"/\">首页</a></div>"
                + "<div class=\"article-body\"><p>地方新闻第一段正文内容，这里是详细描述文字。</p>"
                + "<p>地方新闻第二段正文内容，这里也是详细描述文字。</p>"
                + "<p>地方新闻第三段正文内容，继续补充描述文字。</p></div>"
                + "<div class=\"footer\">版权声明</div></body></html>";
        ArticleExtractor.Result r = ArticleExtractor.extractFromHtml("https://example.local/news/20261229/1.html", html);
        assertTrue(r.contentHtml.contains("地方新闻第一段正文内容"));
        assertTrue(r.contentHtml.contains("地方新闻第三段正文内容"));
        assertFalse(r.contentHtml.contains("版权声明"));
    }

    @Test
    public void parsesAutohomeNextDataArticle() throws Exception {
        String json = "{\"props\":{\"pageProps\":{\"articleContent\":{"
                + "\"title\":\"汽车测试标题\",\"authorName\":\"之家原创车闻\","
                + "\"publishDate\":\"2026-07-23 06:00:00\",\"contentKeywords\":\"新车,销量\","
                + "\"content\":\"<p class=\\\"editor-paragraph\\\" style=\\\"text-indent:2em\\\"><span>汽车正文第一段内容。</span></p>"
                + "<p class=\\\"editor-paragraph\\\"><span>汽车正文第二段内容。</span></p>\"}}}}";
        String html = "<html><head><title>【图】汽车测试标题_汽车之家</title></head><body>"
                + "<script id=\"__NEXT_DATA__\" type=\"application/json\">" + json + "</script>"
                + "<div id=\"app\"></div></body></html>";
        ArticleExtractor.Result r = ArticleExtractor.extractFromHtml(
                "https://www.autohome.com.cn/news/202607/1315940.html", html);
        assertEquals("汽车测试标题", r.title);
        assertEquals("汽车之家", r.source);
        assertEquals("之家原创车闻", r.author);
        assertTrue(r.contentHtml.contains("汽车正文第一段内容"));
        assertTrue(r.contentHtml.contains("汽车正文第二段内容"));
        assertTrue(r.publishTime > 0);
    }
}
