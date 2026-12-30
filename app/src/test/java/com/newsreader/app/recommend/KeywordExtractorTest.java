package com.newsreader.app.recommend;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.List;

public class KeywordExtractorTest {

    @Test
    public void sanitizeKeepsOnlyHanDigitsLettersAndRomanNumerals() {
        assertEquals("C罗3Ⅰ", KeywordExtractor.sanitizeKeyword(" C罗-3 Ⅰ！"));
        assertEquals("第Ⅱ季", KeywordExtractor.sanitizeKeyword("“第Ⅱ季”"));
        assertEquals("AC米兰", KeywordExtractor.sanitizeKeyword("AC米兰（）"));
        assertEquals("", KeywordExtractor.sanitizeKeyword("《》—— ."));
    }

    @Test
    public void extractedKeywordsContainNoSymbolsOrSpaces() {
        String title = "《流浪地球3》票房破50亿：导演郭帆谈“数字生命”与AI，第Ⅱ季启动";
        String content = "电影《流浪地球3》票房突破50亿，导演郭帆表示数字生命与AI是核心主题，第Ⅱ季已启动。";
        List<String> kws = KeywordExtractor.extract(title, content, "电影,票房,AI");
        assertTrue(kws.size() >= 2 && kws.size() <= 4);
        for (String kw : kws) {
            assertTrue("关键词含非法字符：" + kw,
                    kw.matches("^[\\u4e00-\\u9fa5A-Za-z0-9\\u2160-\\u216B\\u2170-\\u217B]+$"));
        }
    }

    @Test
    public void extractsStarAndEventFromSportsNews() {
        String title = "C罗哭了：金球奖颁奖典礼上动情落泪，坦言这是最后一届";
        String content = "在今晚举行的金球奖颁奖典礼上，C罗再次成为焦点。C罗表示，金球奖对自己意义重大，"
                + "这可能是他最后一次参加金球奖颁奖典礼。现场球迷高呼C罗的名字。";
        List<String> kws = KeywordExtractor.extract(title, content, "C罗,金球奖");
        assertTrue("应包含主角 C罗，实际：" + kws, kws.contains("C罗"));
        assertTrue("应包含场合 金球奖，实际：" + kws, kws.contains("金球奖"));
        assertTrue(kws.size() >= 2 && kws.size() <= 4);
    }

    @Test
    public void extractsCompanyAndTopicFromTechNews() {
        String title = "DeepSeek发布新模型 推理能力对标OpenAI";
        String content = "DeepSeek今日发布新一代推理模型，公司称新模型在多项基准上接近OpenAI。"
                + "这是DeepSeek年内第三次大模型更新。";
        List<String> kws = KeywordExtractor.extract(title, content, "DeepSeek,OpenAI");
        assertTrue("实际：" + kws, kws.contains("DeepSeek"));
        assertTrue("应包含 OpenAI 或 大模型，实际：" + kws, kws.contains("OpenAI") || kws.contains("大模型"));
        assertTrue(kws.size() >= 2 && kws.size() <= 4);
    }

    @Test
    public void keepsResultBetweenTwoAndFour() {
        String title = "英超第19轮：利物浦主场3-1击败阿森纳，萨拉赫梅开二度";
        String content = "利物浦在英超联赛中主场迎战阿森纳，萨拉赫上下半场各入一球，帮助利物浦取胜。";
        List<String> kws = KeywordExtractor.extract(title, content, "英超,利物浦");
        assertTrue(kws.size() >= 2 && kws.size() <= 4);
        assertTrue("实际：" + kws, kws.contains("利物浦") || kws.contains("英超"));
    }
}
