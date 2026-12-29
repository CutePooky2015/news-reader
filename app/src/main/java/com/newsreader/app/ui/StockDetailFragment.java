package com.newsreader.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.newsreader.app.MainActivity;
import com.newsreader.app.R;
import com.newsreader.app.data.entity.Stock;
import com.newsreader.app.repo.SettingsStore;
import com.newsreader.app.repo.StockRepository;
import com.newsreader.app.source.RawArticle;
import com.newsreader.app.ui.widget.KLineView;
import com.newsreader.app.ui.widget.TrendChartView;
import com.newsreader.app.util.DateUtil;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 个股详情：实时价格 + 分时/日K/周K/月K 图表 + 相关新闻与公告。 */
public class StockDetailFragment extends Fragment {
    private static final String ARG_CODE = "code";
    private static final String ARG_NAME = "name";

    private String code;
    private String name;
    private StockRepository repo;
    private SettingsStore settings;

    private TextView tvPrice;
    private TextView tvChange;
    private TextView tvNewsEmpty;
    private TextView tvAnnEmpty;
    private TextView btnMoreNews;
    private TextView btnMoreAnn;
    private TextView tabTrend;
    private TextView tabDay;
    private TextView tabWeek;
    private TextView tabMonth;
    private TrendChartView trendChart;
    private KLineView klineChart;
    private LinearLayout newsContainer;
    private LinearLayout annContainer;

    private int currentPeriod = 0; // 0=分时 101=日K 102=周K 103=月K
    private boolean trendLoaded;
    private final Map<Integer, List<StockRepository.Candle>> klineCache = new HashMap<>();

    public static StockDetailFragment newInstance(String code, String name) {
        StockDetailFragment f = new StockDetailFragment();
        Bundle b = new Bundle();
        b.putString(ARG_CODE, code);
        b.putString(ARG_NAME, name);
        f.setArguments(b);
        return f;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            code = getArguments().getString(ARG_CODE, "");
            name = getArguments().getString(ARG_NAME, "");
        }
        repo = StockRepository.get(requireContext());
        settings = SettingsStore.get(requireContext());
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_stock_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        TextView tvTitle = view.findViewById(R.id.tvStockTitle);
        tvPrice = view.findViewById(R.id.tvStockPrice);
        tvChange = view.findViewById(R.id.tvStockChange);
        tabTrend = view.findViewById(R.id.tabTrend);
        tabDay = view.findViewById(R.id.tabDay);
        tabWeek = view.findViewById(R.id.tabWeek);
        tabMonth = view.findViewById(R.id.tabMonth);
        trendChart = view.findViewById(R.id.trendChart);
        klineChart = view.findViewById(R.id.klineChart);
        newsContainer = view.findViewById(R.id.newsContainer);
        annContainer = view.findViewById(R.id.annContainer);
        tvNewsEmpty = view.findViewById(R.id.tvNewsEmpty);
        tvAnnEmpty = view.findViewById(R.id.tvAnnEmpty);
        btnMoreNews = view.findViewById(R.id.btnMoreNews);
        btnMoreAnn = view.findViewById(R.id.btnMoreAnn);

        String code6 = code.contains(".") ? code.substring(code.indexOf('.') + 1) : code;
        tvTitle.setText(name + "  " + code6);

        tabTrend.setOnClickListener(v -> selectPeriod(0));
        tabDay.setOnClickListener(v -> selectPeriod(101));
        tabWeek.setOnClickListener(v -> selectPeriod(102));
        tabMonth.setOnClickListener(v -> selectPeriod(103));

        btnMoreNews.setOnClickListener(v -> {
            if (isAdded()) {
                ((MainActivity) requireActivity()).openFragment(
                        StockNewsListFragment.newInstance(code, name, StockNewsListFragment.TYPE_NEWS),
                        "stock_news_" + code);
            }
        });
        btnMoreAnn.setOnClickListener(v -> {
            if (isAdded()) {
                ((MainActivity) requireActivity()).openFragment(
                        StockNewsListFragment.newInstance(code, name, StockNewsListFragment.TYPE_ANN),
                        "stock_ann_" + code);
            }
        });

        updateTabs();
        selectPeriod(0);
        loadQuote();
        loadNews();
    }

    @Override
    public void onResume() {
        super.onResume();
        updateTabs();
    }

    private void updateTabs() {
        if (tabTrend == null || !isAdded()) {
            return;
        }
        int accent = settings.getAccentColor();
        int secondary = ContextCompat.getColor(requireContext(), R.color.text_secondary);
        tabTrend.setTextColor(currentPeriod == 0 ? accent : secondary);
        tabDay.setTextColor(currentPeriod == 101 ? accent : secondary);
        tabWeek.setTextColor(currentPeriod == 102 ? accent : secondary);
        tabMonth.setTextColor(currentPeriod == 103 ? accent : secondary);
    }

    private void selectPeriod(int period) {
        currentPeriod = period;
        updateTabs();
        if (period == 0) {
            trendChart.setVisibility(View.VISIBLE);
            klineChart.setVisibility(View.GONE);
            if (!trendLoaded) {
                loadTrend();
            }
        } else {
            trendChart.setVisibility(View.GONE);
            klineChart.setVisibility(View.VISIBLE);
            if (klineCache.containsKey(period)) {
                klineChart.setData(klineCache.get(period));
            } else {
                loadKline(period);
            }
        }
    }

    private void loadQuote() {
        Stock stock = new Stock();
        stock.code = code;
        stock.name = name;
        stock.market = code.startsWith("1.") ? "sh" : "sz";
        List<Stock> list = new ArrayList<>();
        list.add(stock);
        repo.fetchQuotes(list, map -> {
            if (!isAdded()) {
                return;
            }
            StockRepository.Quote q = map.get(code);
            if (q == null || !q.ok) {
                return;
            }
            tvPrice.setText(String.format(Locale.CHINA, "%.2f", q.price));
            tvChange.setText(String.format(Locale.CHINA, "%+.2f   %+.2f%%", q.change, q.pct));
            int color;
            if (q.pct > 0) {
                color = ContextCompat.getColor(requireContext(), R.color.stock_up);
            } else if (q.pct < 0) {
                color = ContextCompat.getColor(requireContext(), R.color.stock_down);
            } else {
                color = ContextCompat.getColor(requireContext(), R.color.text_secondary);
            }
            tvPrice.setTextColor(color);
            tvChange.setTextColor(color);
        });
    }

    private void loadTrend() {
        repo.fetchTrend(code, new StockRepository.TrendCallback() {
            @Override
            public void onData(List<StockRepository.TrendPoint> points, float preClose) {
                if (!isAdded()) {
                    return;
                }
                trendLoaded = true;
                trendChart.setData(points, preClose);
            }

            @Override
            public void onError(String message) {
                if (isAdded()) {
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void loadKline(final int klt) {
        repo.fetchKline(code, klt, new StockRepository.KlineCallback() {
            @Override
            public void onData(List<StockRepository.Candle> candles) {
                if (!isAdded()) {
                    return;
                }
                klineCache.put(klt, candles);
                if (currentPeriod == klt) {
                    klineChart.setData(candles);
                }
            }

            @Override
            public void onError(String message) {
                if (isAdded()) {
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    /** 预取 6 条：默认展示前 5 条，超过 5 条时显示「更多」入口。 */
    private static final int PREVIEW_SIZE = 6;
    private static final int DEFAULT_SHOW = 5;

    private void loadNews() {
        repo.fetchStockNewsPage(name, 1, PREVIEW_SIZE, (items, hasMore) -> {
            if (!isAdded()) {
                return;
            }
            bindSection(newsContainer, tvNewsEmpty, btnMoreNews, items, hasMore);
        });
        repo.fetchStockAnnPage(code, 1, PREVIEW_SIZE, (items, hasMore) -> {
            if (!isAdded()) {
                return;
            }
            bindSection(annContainer, tvAnnEmpty, btnMoreAnn, items, hasMore);
        });
    }

    private void bindSection(LinearLayout container, TextView emptyView, TextView moreView,
                             List<StockRepository.NewsItem> items, boolean hasMore) {
        container.removeAllViews();
        if (items.isEmpty()) {
            emptyView.setVisibility(View.VISIBLE);
            moreView.setVisibility(View.GONE);
            return;
        }
        emptyView.setVisibility(View.GONE);
        int show = Math.min(DEFAULT_SHOW, items.size());
        for (int i = 0; i < show; i++) {
            addNewsItem(container, items.get(i));
        }
        moreView.setVisibility((hasMore || items.size() > DEFAULT_SHOW) ? View.VISIBLE : View.GONE);
    }

    private void addNewsItem(LinearLayout container, final StockRepository.NewsItem item) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.VERTICAL);
        int padH = dp(16);
        row.setPadding(padH, dp(10), padH, dp(10));
        row.setBackgroundResource(android.R.color.transparent);
        View.OnClickListener click = v -> {
            RawArticle a = new RawArticle();
            a.url = item.url;
            a.title = item.title;
            a.source = item.source;
            a.publishTime = DateUtil.parse(item.time);
            a.category = "自选股";
            ((MainActivity) requireActivity()).openDetail(a);
        };
        row.setOnClickListener(click);

        TextView title = new TextView(requireContext());
        title.setText(item.title);
        title.setTextSize(15 * settings.getFontScale());
        title.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_title));
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setOnClickListener(click);
        row.addView(title);

        TextView meta = new TextView(requireContext());
        String time = DateUtil.shortTime(DateUtil.parse(item.time));
        meta.setText(item.source + (time.isEmpty() ? "" : "  " + time));
        meta.setTextSize(12);
        meta.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_secondary));
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.topMargin = dp(5);
        row.addView(meta, mlp);
        meta.setOnClickListener(click);

        container.addView(row);

        View divider = new View(requireContext());
        divider.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.divider));
        container.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
