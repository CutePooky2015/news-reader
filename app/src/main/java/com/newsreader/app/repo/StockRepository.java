package com.newsreader.app.repo;

import android.content.Context;

import com.newsreader.app.data.AppDatabase;
import com.newsreader.app.data.entity.Stock;
import com.newsreader.app.source.ArticleExtractor;
import com.newsreader.app.util.AppExecutors;
import com.newsreader.app.util.DateUtil;
import com.newsreader.app.util.HttpUtil;

import org.json.JSONArray;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;

import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 自选股：本地列表 + 东方财富行情/分时/K线/搜索/相关新闻公告。 */
public class StockRepository {
    public static class Quote {
        public String code = "";
        public String name = "";
        public double price;
        public double change;
        public double pct;
        public boolean ok;
    }

    public static class TrendPoint {
        public String time = "";
        public float price;
        public float avg;
        public long volume;
    }

    public static class Candle {
        public String date = "";
        public float open;
        public float close;
        public float high;
        public float low;
        public long volume;
    }

    public static class NewsItem {
        public String title = "";
        public String url = "";
        public String source = "";
        public String time = "";
    }

    public interface StocksCallback {
        void onStocks(List<Stock> list);
    }

    public interface QuoteCallback {
        void onQuotes(Map<String, Quote> map);
    }

    public interface SearchCallback {
        void onResults(List<Stock> list);
    }

    public interface TrendCallback {
        void onData(List<TrendPoint> points, float preClose);

        void onError(String message);
    }

    public interface KlineCallback {
        void onData(List<Candle> candles);

        void onError(String message);
    }

    public interface NewsPageCallback {
        /** hasMore 表示是否可能还有下一页。 */
        void onData(List<NewsItem> items, boolean hasMore);
    }

    public static final int NEWS_PAGE_SIZE = 100;
    public static final int NEWS_MAX_COUNT = 1000;
    public static final int ANN_PAGE_SIZE = 100;
    public static final int ANN_MAX_COUNT = 3000;

    private static volatile StockRepository instance;
    private final AppDatabase db;

    private StockRepository(Context context) {
        db = AppDatabase.get(context.getApplicationContext());
    }

    public static StockRepository get(Context context) {
        if (instance == null) {
            synchronized (StockRepository.class) {
                if (instance == null) {
                    instance = new StockRepository(context);
                }
            }
        }
        return instance;
    }

    // ---------------- 本地自选股 ----------------
    public void listStocks(final StocksCallback cb) {
        AppExecutors.io(() -> {
            final List<Stock> list = db.stockDao().all();
            AppExecutors.main(() -> cb.onStocks(list));
        });
    }

    public void addStock(final Stock stock, final StocksCallback cb) {
        AppExecutors.io(() -> {
            if (db.stockDao().count(stock.code) == 0) {
                stock.sortOrder = db.stockDao().maxOrder() + 1;
                db.stockDao().insert(stock);
            }
            final List<Stock> list = db.stockDao().all();
            AppExecutors.main(() -> cb.onStocks(list));
        });
    }

    public void removeStock(final String code, final StocksCallback cb) {
        AppExecutors.io(() -> {
            db.stockDao().delete(code);
            final List<Stock> list = db.stockDao().all();
            AppExecutors.main(() -> cb.onStocks(list));
        });
    }

    public void saveOrder(final List<Stock> ordered) {
        AppExecutors.io(() -> {
            for (int i = 0; i < ordered.size(); i++) {
                db.stockDao().updateOrder(ordered.get(i).code, i);
            }
        });
    }

    // ---------------- 实时行情 ----------------
    public void fetchQuotes(final List<Stock> stocks, final QuoteCallback cb) {
        if (stocks == null || stocks.isEmpty()) {
            AppExecutors.main(() -> cb.onQuotes(new HashMap<>()));
            return;
        }
        AppExecutors.io(() -> {
            Map<String, Quote> map = new HashMap<>();
            try {
                StringBuilder secids = new StringBuilder();
                for (Stock s : stocks) {
                    if (secids.length() > 0) {
                        secids.append(',');
                    }
                    secids.append(s.code);
                }
                String url = "https://push2.eastmoney.com/api/qt/ulist.np/get?fltt=2&secids=" + secids
                        + "&fields=f2,f3,f4,f12,f13,f14";
                String raw = HttpUtil.get(url, HttpUtil.UA_PC);
                JSONObject root = new JSONObject(raw);
                JSONObject data = root.optJSONObject("data");
                JSONArray diff = data != null ? data.optJSONArray("diff") : null;
                if (diff != null) {
                    for (int i = 0; i < diff.length(); i++) {
                        JSONObject o = diff.optJSONObject(i);
                        if (o == null) {
                            continue;
                        }
                        Quote q = new Quote();
                        q.code = o.optInt("f13", 0) + "." + o.optString("f12");
                        q.name = o.optString("f14");
                        q.price = o.optDouble("f2", 0);
                        q.pct = o.optDouble("f3", 0);
                        q.change = o.optDouble("f4", 0);
                        q.ok = !Double.isNaN(q.price);
                        map.put(q.code, q);
                    }
                }
            } catch (Exception ignored) {
            }
            if (map.isEmpty()) {
                map.putAll(fetchQuotesTencent(stocks));
            }
            final Map<String, Quote> result = map;
            AppExecutors.main(() -> cb.onQuotes(result));
        });
    }

    private Map<String, Quote> fetchQuotesTencent(List<Stock> stocks) {
        Map<String, Quote> map = new HashMap<>();
        try {
            StringBuilder codes = new StringBuilder();
            for (Stock s : stocks) {
                if (codes.length() > 0) {
                    codes.append(',');
                }
                codes.append(s.market).append(s.code.contains(".") ? s.code.substring(s.code.indexOf('.') + 1) : s.code);
            }
            String raw = HttpUtil.get("https://qt.gtimg.cn/q=" + codes, HttpUtil.UA_PC);
            for (String line : raw.split(";")) {
                int eq = line.indexOf("=\"");
                if (eq < 0) {
                    continue;
                }
                String prefix = line.substring(0, eq).trim();
                String body = line.substring(eq + 2).replace("\"", "");
                String[] f = body.split("~");
                if (f.length < 33) {
                    continue;
                }
                Quote q = new Quote();
                String market = prefix.contains("sz") ? "0" : "1";
                q.code = market + "." + f[2];
                q.name = f[1];
                q.price = parseDouble(f[3]);
                q.change = parseDouble(f[31]);
                q.pct = parseDouble(f[32]);
                q.ok = q.price > 0;
                map.put(q.code, q);
            }
        } catch (Exception ignored) {
        }
        return map;
    }

    // ---------------- 搜索股票 ----------------
    public void searchStocks(final String keyword, final SearchCallback cb) {
        AppExecutors.io(() -> {
            final List<Stock> out = new ArrayList<>();
            try {
                String enc = URLEncoder.encode(keyword, "UTF-8");
                String url = "https://searchapi.eastmoney.com/api/suggest/get?input=" + enc
                        + "&type=14&token=D43BF722C8E33BDC906FB84D85E326E8&count=10";
                String raw = HttpUtil.get(url, HttpUtil.UA_PC);
                JSONObject root = new JSONObject(raw);
                JSONObject table = root.optJSONObject("QuotationCodeTable");
                JSONArray data = table != null ? table.optJSONArray("Data") : null;
                if (data != null) {
                    for (int i = 0; i < data.length(); i++) {
                        JSONObject o = data.optJSONObject(i);
                        if (o == null) {
                            continue;
                        }
                        String quoteId = o.optString("QuoteID");
                        if (quoteId.isEmpty() || !quoteId.contains(".")) {
                            continue;
                        }
                        Stock s = new Stock();
                        s.code = quoteId;
                        s.name = o.optString("Name");
                        s.market = "1".equals(o.optString("MktNum")) ? "sh" : "sz";
                        out.add(s);
                    }
                }
            } catch (Exception ignored) {
            }
            AppExecutors.main(() -> cb.onResults(out));
        });
    }

    // ---------------- 分时 ----------------
    public void fetchTrend(final String secid, final TrendCallback cb) {
        AppExecutors.io(() -> {
            try {
                String url = "https://push2.eastmoney.com/api/qt/stock/trends2/get?secid=" + secid
                        + "&fields1=f1,f2,f3,f4,f5,f6,f7,f8&fields2=f51,f52,f53,f54,f55,f56,f57,f58&ndays=1&iscr=0";
                String raw = HttpUtil.get(url, HttpUtil.UA_PC);
                JSONObject root = new JSONObject(raw);
                JSONObject data = root.optJSONObject("data");
                final List<TrendPoint> points = new ArrayList<>();
                float preClose = 0;
                if (data != null) {
                    preClose = (float) data.optDouble("preClose", 0);
                    JSONArray trends = data.optJSONArray("trends");
                    if (trends != null) {
                        for (int i = 0; i < trends.length(); i++) {
                            String line = trends.optString(i);
                            String[] f = line.split(",");
                            if (f.length < 8) {
                                continue;
                            }
                            TrendPoint p = new TrendPoint();
                            p.time = f[0].length() > 11 ? f[0].substring(11) : f[0];
                            p.price = (float) parseDouble(f[2]);
                            p.volume = (long) parseDouble(f[5]);
                            p.avg = (float) parseDouble(f[7]);
                            points.add(p);
                        }
                    }
                }
                final float pre = preClose;
                AppExecutors.main(() -> cb.onData(points, pre));
            } catch (Exception e) {
                AppExecutors.main(() -> cb.onError(e.getMessage() == null ? "分时数据加载失败" : e.getMessage()));
            }
        });
    }

    // ---------------- K线 ----------------
    public void fetchKline(final String secid, final int klt, final KlineCallback cb) {
        AppExecutors.io(() -> {
            try {
                String url = "https://push2his.eastmoney.com/api/qt/stock/kline/get?secid=" + secid
                        + "&fields1=f1,f2,f3&fields2=f51,f52,f53,f54,f55,f56,f57&klt=" + klt
                        + "&fqt=1&end=20500101&lmt=60";
                String raw = HttpUtil.get(url, HttpUtil.UA_PC);
                JSONObject root = new JSONObject(raw);
                JSONObject data = root.optJSONObject("data");
                final List<Candle> candles = new ArrayList<>();
                if (data != null) {
                    JSONArray klines = data.optJSONArray("klines");
                    if (klines != null) {
                        for (int i = 0; i < klines.length(); i++) {
                            String line = klines.optString(i);
                            String[] f = line.split(",");
                            if (f.length < 6) {
                                continue;
                            }
                            Candle c = new Candle();
                            c.date = f[0];
                            c.open = (float) parseDouble(f[1]);
                            c.close = (float) parseDouble(f[2]);
                            c.high = (float) parseDouble(f[3]);
                            c.low = (float) parseDouble(f[4]);
                            c.volume = (long) parseDouble(f[5]);
                            candles.add(c);
                        }
                    }
                }
                AppExecutors.main(() -> cb.onData(candles));
            } catch (Exception e) {
                AppExecutors.main(() -> cb.onError(e.getMessage() == null ? "K线数据加载失败" : e.getMessage()));
            }
        });
    }

    // ---------------- 相关新闻（分页） ----------------
    /** 分页抓取个股新闻：按关键词搜索，每页 pageSize 条（支持 100）。 */
    public void fetchStockNewsPage(final String keyword, final int pageIndex, final int pageSize,
                                   final NewsPageCallback cb) {
        AppExecutors.io(() -> {
            final List<NewsItem> items = new ArrayList<>();
            boolean hasMore = false;
            try {
                String param = "{\"uid\":\"\",\"keyword\":\"" + keyword + "\",\"type\":[\"cmsArticleWebOld\"],"
                        + "\"client\":\"web\",\"clientType\":\"web\",\"clientVersion\":\"curr\","
                        + "\"param\":{\"cmsArticleWebOld\":{\"searchScope\":\"default\",\"sort\":\"default\","
                        + "\"pageIndex\":" + pageIndex + ",\"pageSize\":" + pageSize + ",\"preTag\":\"\",\"postTag\":\"\"}}}";
                String url = "https://search-api-web.eastmoney.com/search/jsonp?cb=x&param="
                        + URLEncoder.encode(param, "UTF-8");
                String raw = HttpUtil.get(url, HttpUtil.UA_PC);
                int l = raw.indexOf('(');
                int r = raw.lastIndexOf(')');
                if (l >= 0 && r > l) {
                    JSONObject root = new JSONObject(raw.substring(l + 1, r));
                    JSONObject result = root.optJSONObject("result");
                    JSONArray arr = result != null ? result.optJSONArray("cmsArticleWebOld") : null;
                    if (arr != null) {
                        for (int i = 0; i < arr.length(); i++) {
                            JSONObject o = arr.optJSONObject(i);
                            if (o == null) {
                                continue;
                            }
                            NewsItem item = new NewsItem();
                            item.title = o.optString("title").replaceAll("<[^>]+>", "");
                            item.url = o.optString("url");
                            item.source = o.optString("mediaName");
                            item.time = o.optString("date");
                            if (!item.title.isEmpty() && item.url.startsWith("http")) {
                                items.add(item);
                            }
                        }
                    }
                    hasMore = items.size() >= pageSize;
                }
            } catch (Exception ignored) {
            }
            final boolean more = hasMore;
            AppExecutors.main(() -> cb.onData(items, more));
        });
    }

    // ---------------- 公告（分页） ----------------
    /** 分页抓取个股公告：每页 pageSize 条（支持 100），依据 total_hits 判断是否还有更多。 */
    public void fetchStockAnnPage(final String secid, final int pageIndex, final int pageSize,
                                  final NewsPageCallback cb) {
        AppExecutors.io(() -> {
            final List<NewsItem> items = new ArrayList<>();
            boolean hasMore = false;
            try {
                String code6 = secid.contains(".") ? secid.substring(secid.indexOf('.') + 1) : secid;
                String url = "https://np-anotice-stock.eastmoney.com/api/security/ann?sr=-1&page_size=" + pageSize
                        + "&page_index=" + pageIndex + "&ann_type=A&client_source=web&stock_list=" + code6;
                String raw = HttpUtil.get(url, HttpUtil.UA_PC);
                JSONObject root = new JSONObject(raw);
                JSONObject data = root.optJSONObject("data");
                JSONArray list = data != null ? data.optJSONArray("list") : null;
                long totalHits = data != null ? data.optLong("total_hits", 0) : 0;
                if (list != null) {
                    for (int i = 0; i < list.length(); i++) {
                        JSONObject o = list.optJSONObject(i);
                        if (o == null) {
                            continue;
                        }
                        NewsItem item = new NewsItem();
                        item.title = o.optString("title");
                        item.time = o.optString("display_time");
                        item.source = "公告";
                        String artCode = o.optString("art_code");
                        item.url = "https://data.eastmoney.com/notices/detail/" + code6 + "/" + artCode + ".html";
                        JSONArray cols = o.optJSONArray("columns");
                        if (cols != null && cols.length() > 0) {
                            JSONObject col = cols.optJSONObject(0);
                            if (col != null && !col.optString("column_name").isEmpty()) {
                                item.source = "公告·" + col.optString("column_name");
                            }
                        }
                        if (!item.title.isEmpty()) {
                            items.add(item);
                        }
                    }
                }
                if (totalHits > 0) {
                    hasMore = (long) pageIndex * pageSize < totalHits && items.size() >= pageSize;
                } else {
                    hasMore = items.size() >= pageSize;
                }
            } catch (Exception ignored) {
            }
            final boolean more = hasMore && items.size() >= pageSize;
            AppExecutors.main(() -> cb.onData(items, more));
        });
    }

    /** 东方财富公告详情页是 JS 渲染，直接返回标题与时间即可在详情页展示，正文抓取失败时提示。 */
    public static ArticleExtractor.Result announcementResult(NewsItem item) {
        ArticleExtractor.Result r = new ArticleExtractor.Result();
        r.title = item.title;
        r.publishTime = DateUtil.parse(item.time);
        r.contentHtml = "<p>" + item.title + "</p><p>（公告详情请查看东方财富公告页）</p>";
        r.source = item.source;
        return r;
    }

    private static double parseDouble(String s) {
        try {
            return Double.parseDouble(s.trim());
        } catch (Exception e) {
            return 0;
        }
    }

    /** 备用：用 Jsoup 解析标题（保留给后续扩展）。 */
    @SuppressWarnings("unused")
    private static String pageTitle(String html) {
        Document doc = Jsoup.parse(html);
        Element e = doc.selectFirst("title");
        return e == null ? "" : e.text();
    }
}
