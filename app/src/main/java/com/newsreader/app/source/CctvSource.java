package com.newsreader.app.source;

import com.newsreader.app.util.DateUtil;
import com.newsreader.app.util.HttpUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 央视新闻：公开 JSONP 列表接口，字段稳定。 */
public class CctvSource extends BaseSource {
    private static final String URL = "https://news.cctv.com/2019/07/gaiban/cmsdatainterface/page/%s_%d.jsonp?cb=news";

    @Override
    public String name() {
        return "央视新闻";
    }

    @Override
    public boolean supports(String category) {
        return "国际".equals(category) || "国内".equals(category)
                || "科技".equals(category) || "地方".equals(category);
    }

    private String[] channels(String category) {
        switch (category) {
            case "国际":
                return new String[]{"world"};
            case "国内":
                return new String[]{"news", "china"};
            case "科技":
                return new String[]{"tech"};
            case "地方":
                return new String[]{"society"};
            default:
                return new String[0];
        }
    }

    @Override
    public List<RawArticle> fetch(String category) {
        List<RawArticle> out = new ArrayList<>();
        String[] channels = channels(category);
        int index = 0;
        for (String channel : channels) {
            for (int page = 1; page <= 2; page++) {
                try {
                    String raw = HttpUtil.get(String.format(URL, channel, page));
                    int left = raw.indexOf('(');
                    int right = raw.lastIndexOf(')');
                    if (left < 0 || right <= left) {
                        continue;
                    }
                    JSONObject root = new JSONObject(raw.substring(left + 1, right));
                    JSONObject data = root.optJSONObject("data");
                    JSONArray list = data != null ? data.optJSONArray("list") : null;
                    if (list == null) {
                        continue;
                    }
                    for (int i = 0; i < list.length(); i++) {
                        JSONObject item = list.optJSONObject(i);
                        if (item == null) {
                            continue;
                        }
                        RawArticle a = new RawArticle();
                        a.title = item.optString("title").trim();
                        a.url = item.optString("url").trim();
                        a.summary = item.optString("brief").trim();
                        a.cover = item.optString("image").trim();
                        a.tags = item.optString("keywords").replace(' ', ',').replace('，', ',').trim();
                        a.publishTime = DateUtil.parse(item.optString("focus_date"));
                        a.source = name();
                        a.category = category;
                        a.isHot = index < 5;
                        index++;
                        if (!a.title.isEmpty() && a.url.startsWith("http")) {
                            out.add(a);
                        }
                    }
                } catch (Exception ignored) {
                    // 单个频道失败不影响其它频道
                }
            }
        }
        return out;
    }
}
