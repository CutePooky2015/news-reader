package com.newsreader.app.source;

import com.newsreader.app.util.HttpUtil;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 懂球帝（公开 Web 信息流接口）：体育板块图文来源。 */
public class DongqiudiSource extends BaseSource {

    @Override
    public String name() {
        return "懂球帝";
    }

    @Override
    public boolean supports(String category) {
        return "体育".equals(category);
    }

    @Override
    public List<RawArticle> fetch(String category) {
        List<RawArticle> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        try {
            String raw = HttpUtil.get("https://www.dongqiudi.com/api/app/tabs/web/1.json", HttpUtil.UA_PC);
            JSONObject root = new JSONObject(raw);
            JSONArray arr = root.optJSONArray("articles");
            if (arr == null) {
                return out;
            }
            for (int i = 0; i < arr.length() && out.size() < 30; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                String title = o.optString("title").trim();
                String id = o.optString("id").trim();
                if (title.length() < 6 || id.isEmpty()) {
                    continue;
                }
                RawArticle a = new RawArticle();
                a.title = title;
                a.url = "https://www.dongqiudi.com/articles/" + id;
                a.source = name();
                a.category = category;
                a.summary = o.optString("description").trim();
                a.tags = o.optString("category").trim();
                a.cover = o.optString("thumb").trim();
                long show = o.optLong("show_time", 0);
                a.publishTime = show > 0 ? show * 1000L : now - (long) out.size() * 15 * 60 * 1000L;
                out.add(a);
            }
        } catch (Exception ignored) {
        }
        return out;
    }
}
