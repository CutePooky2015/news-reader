package com.newsreader.app.source;

import com.newsreader.app.util.HttpUtil;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.parser.Parser;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** IT之家（RSS）：科技板块来源。 */
public class IthomeSource extends BaseSource {

    @Override
    public String name() {
        return "IT之家";
    }

    @Override
    public boolean supports(String category) {
        return "科技".equals(category);
    }

    @Override
    public List<RawArticle> fetch(String category) {
        List<RawArticle> out = new ArrayList<>();
        long now = System.currentTimeMillis();
        SimpleDateFormat rfc = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US);
        try {
            String xml = HttpUtil.get("https://www.ithome.com/rss/", HttpUtil.UA_PC);
            Document doc = Jsoup.parse(xml, "", Parser.xmlParser());
            int count = 0;
            for (Element item : doc.select("item")) {
                if (count >= 40) {
                    break;
                }
                String title = item.selectFirst("title") == null ? "" : item.selectFirst("title").text().trim();
                String link = item.selectFirst("link") == null ? "" : item.selectFirst("link").text().trim();
                if (title.length() < 6 || !link.startsWith("http")) {
                    continue;
                }
                RawArticle a = new RawArticle();
                a.title = title;
                a.url = link;
                a.source = name();
                a.category = category;
                a.publishTime = now - (long) count * 10 * 60 * 1000L;
                Element pub = item.selectFirst("pubDate");
                if (pub != null) {
                    try {
                        Date d = rfc.parse(pub.text().trim());
                        if (d != null) {
                            a.publishTime = d.getTime();
                        }
                    } catch (Exception ignored) {
                    }
                }
                Element desc = item.selectFirst("description");
                if (desc != null) {
                    String text = Jsoup.parse(desc.text()).text().trim();
                    if (text.length() > 120) {
                        text = text.substring(0, 120);
                    }
                    a.summary = text;
                }
                out.add(a);
                count++;
            }
        } catch (Exception ignored) {
        }
        return out;
    }
}
