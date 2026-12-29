package com.newsreader.app.ui;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.newsreader.app.MainActivity;
import com.newsreader.app.R;
import com.newsreader.app.data.entity.FeedArticle;
import com.newsreader.app.data.entity.ReadEvent;
import com.newsreader.app.repo.ArticleRepository;
import com.newsreader.app.repo.SettingsStore;
import com.newsreader.app.source.RawArticle;
import com.newsreader.app.util.DateUtil;
import com.newsreader.app.util.HtmlUtil;

/** 新闻详情页：标题/来源/时间 + 清洗后的正文；底部星收藏；标题长按菜单。 */
public class DetailFragment extends Fragment implements MainActivity.StarHost {
    private static final String ARG_URL = "url";
    private static final String ARG_TITLE = "title";
    private static final String ARG_SOURCE = "source";
    private static final String ARG_CATEGORY = "category";
    private static final String ARG_TAGS = "tags";
    private static final String ARG_AUTHOR = "author";
    private static final String ARG_SUMMARY = "summary";
    private static final String ARG_COVER = "cover";
    private static final String ARG_PUBLISH = "publish";
    private static final String ARG_HOT = "hot";

    private RawArticle article;
    private ArticleRepository repo;
    private SettingsStore settings;
    private TextView tvTitle;
    private TextView tvSource;
    private TextView tvTime;
    private TextView tvAuthor;
    private TextView tvError;
    private WebView webView;
    private ProgressBar progressBar;

    private boolean favorite;
    private boolean starAttached;
    private boolean contentLoaded;
    private String contentHtml = "";
    private String renderedSignature;
    private long enterTime;

    public static DetailFragment newInstance(RawArticle a) {
        DetailFragment f = new DetailFragment();
        Bundle b = new Bundle();
        b.putString(ARG_URL, a.url);
        b.putString(ARG_TITLE, a.title);
        b.putString(ARG_SOURCE, a.source);
        b.putString(ARG_CATEGORY, a.category);
        b.putString(ARG_TAGS, a.tags);
        b.putString(ARG_AUTHOR, a.author);
        b.putString(ARG_SUMMARY, a.summary);
        b.putString(ARG_COVER, a.cover);
        b.putLong(ARG_PUBLISH, a.publishTime);
        b.putBoolean(ARG_HOT, a.isHot);
        f.setArguments(b);
        return f;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        article = new RawArticle();
        Bundle b = getArguments();
        if (b != null) {
            article.url = b.getString(ARG_URL, "");
            article.title = b.getString(ARG_TITLE, "");
            article.source = b.getString(ARG_SOURCE, "");
            article.category = b.getString(ARG_CATEGORY, "");
            article.tags = b.getString(ARG_TAGS, "");
            article.author = b.getString(ARG_AUTHOR, "");
            article.summary = b.getString(ARG_SUMMARY, "");
            article.cover = b.getString(ARG_COVER, "");
            article.publishTime = b.getLong(ARG_PUBLISH, 0);
            article.isHot = b.getBoolean(ARG_HOT, false);
        }
        repo = ArticleRepository.get(requireContext());
        settings = SettingsStore.get(requireContext());
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        tvTitle = view.findViewById(R.id.tvDetailTitle);
        tvSource = view.findViewById(R.id.tvDetailSource);
        tvTime = view.findViewById(R.id.tvDetailTime);
        tvAuthor = view.findViewById(R.id.tvDetailAuthor);
        tvError = view.findViewById(R.id.tvDetailError);
        webView = view.findViewById(R.id.webView);
        progressBar = view.findViewById(R.id.detailProgress);

        tvTitle.setText(article.title);
        tvTitle.setTextSize(22 * settings.getFontScale());
        tvSource.setText(article.source);
        tvTime.setText(DateUtil.shortTime(article.publishTime));
        if (article.author != null && !article.author.trim().isEmpty()) {
            tvAuthor.setText("作者：" + article.author.trim());
            tvAuthor.setVisibility(View.VISIBLE);
        } else {
            tvAuthor.setVisibility(View.GONE);
        }
        tvTitle.setOnLongClickListener(v -> {
            showTitleMenu(v);
            return true;
        });

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(false);
        ws.setDomStorageEnabled(false);
        ws.setSupportZoom(false);
        ws.setBuiltInZoomControls(false);
        ws.setLoadWithOverviewMode(true);
        ws.setUseWideViewPort(true);
        ws.setDefaultTextEncodingName("utf-8");
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return true;
            }
        });
        tvError.setOnClickListener(v -> loadContent(true));

        repo.recordHistory(article.url, article.title, article.source);
        repo.isFavorite(article.url, value -> {
            if (!isAdded()) {
                return;
            }
            favorite = value;
            if (starAttached) {
                refreshStar();
            }
        });
        loadContent(false);
        enterTime = SystemClock.elapsedRealtime();
    }

    @Override
    public void onResume() {
        super.onResume();
        enterTime = SystemClock.elapsedRealtime();
        MainActivity act = activity();
        if (act != null) {
            starAttached = true;
            act.attachStar(this);
        }
        if (contentLoaded) {
            renderHtml(contentHtml, false);
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        MainActivity act = activity();
        if (act != null) {
            act.detachStar(this);
        }
        starAttached = false;
        recordRead();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
    }

    // ---------------- 正文 ----------------
    private void loadContent(boolean forceRefresh) {
        progressBar.setVisibility(View.VISIBLE);
        tvError.setVisibility(View.GONE);
        ArticleRepository.ContentCallback cb = new ArticleRepository.ContentCallback() {
            @Override
            public void onContent(String html, boolean fromLocal) {
                if (!isAdded()) {
                    return;
                }
                contentLoaded = true;
                contentHtml = html;
                progressBar.setVisibility(View.GONE);
                renderHtml(html, true);
            }

            @Override
            public void onError(String message) {
                if (!isAdded()) {
                    return;
                }
                progressBar.setVisibility(View.GONE);
                if (article.url != null && article.url.contains("data.eastmoney.com/notices")) {
                    contentLoaded = true;
                    contentHtml = "<p>" + HtmlUtil.escape(article.title)
                            + "</p><p>该公告正文需在东方财富公告页查看，App 已保存标题与链接。</p>";
                    renderHtml(contentHtml, true);
                    return;
                }
                tvError.setVisibility(View.VISIBLE);
                tvError.setText("正文加载失败，点击重试\n" + (message == null ? "" : message));
            }
        };
        if (forceRefresh) {
            repo.refreshContent(article, cb);
        } else {
            repo.loadContent(article, cb);
        }
    }

    private void renderHtml(String html, boolean force) {
        if (webView == null || !isAdded()) {
            return;
        }
        boolean night = settings.isNightMode();
        float fontScale = settings.getFontScale();
        int accent = settings.getAccentColor();
        String sig = night + "|" + fontScale + "|" + accent + "|" + html.hashCode();
        if (!force && sig.equals(renderedSignature)) {
            return;
        }
        renderedSignature = sig;

        int fontSizePx = Math.round(17 * fontScale);
        String textColor = night ? "#E6E6E6" : "#222222";
        String bg = night ? "#1E1E1E" : "#FFFFFF";
        String accentHex = String.format("#%06X", 0xFFFFFF & accent);
        String css = "<style>"
                + "html,body{margin:0;padding:0;background:" + bg + ";}"
                + "body{padding:12px 16px 28px;font-size:" + fontSizePx + "px;line-height:1.8;color:" + textColor + ";word-wrap:break-word;}"
                + "img{max-width:100%;height:auto;display:block;margin:10px auto;}"
                + "p{margin:0 0 14px;}"
                + "a{color:" + accentHex + ";text-decoration:none;}"
                + "h1,h2,h3,h4{font-size:1.15em;}"
                + "figure{margin:0;}figcaption{font-size:12px;color:#888;text-align:center;}"
                + "table{max-width:100%;border-collapse:collapse;}td,th{border:1px solid #999;padding:4px;}"
                + "</style>";
        String doc = "<html><head><meta name='viewport' content='width=device-width, initial-scale=1.0'>"
                + css + "</head><body>" + html + "</body></html>";
        webView.setBackgroundColor(night ? Color.parseColor("#1E1E1E") : Color.WHITE);
        webView.loadDataWithBaseURL(null, doc, "text/html", "utf-8", null);
    }

    // ---------------- 菜单与收藏 ----------------
    private void showTitleMenu(View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add(favorite ? "取消收藏" : "加入收藏");
        menu.getMenu().add("加入阅读列表");
        menu.getMenu().add("不显示此类新闻");
        menu.getMenu().add("刷新");
        menu.setOnMenuItemClickListener(item -> {
            String t = item.getTitle().toString();
            switch (t) {
                case "加入收藏":
                case "取消收藏":
                    toggleFavorite();
                    return true;
                case "加入阅读列表":
                    repo.addReading(article, () -> toast("已加入阅读列表"));
                    return true;
                case "不显示此类新闻": {
                    String content = (contentHtml == null ? "" : contentHtml) + " "
                            + (article.summary == null ? "" : article.summary);
                    java.util.List<String> keywords = com.newsreader.app.recommend.KeywordExtractor.extract(
                            article.title, content, article.tags);
                    DialogHelper.showKeywordHideDialog(requireContext(), keywords, picked -> {
                        StringBuilder sb = new StringBuilder();
                        for (String kw : picked) {
                            repo.addHiddenRule("KEYWORD", kw);
                            if (sb.length() > 0) {
                                sb.append("、");
                            }
                            sb.append(kw);
                        }
                        toast("已屏蔽关键词：" + sb);
                    });
                    return true;
                }
                case "刷新":
                    loadContent(true);
                    toast("正在刷新…");
                    return true;
                default:
                    return false;
            }
        });
        menu.show();
    }

    private FeedArticle toFeedArticle() {
        FeedArticle fa = new FeedArticle();
        fa.url = article.url;
        fa.title = article.title;
        fa.source = article.source;
        fa.category = article.category;
        fa.tags = article.tags;
        fa.author = article.author;
        fa.summary = article.summary;
        fa.cover = article.cover;
        fa.publishTime = article.publishTime;
        return fa;
    }

    @Override
    public boolean isFavorited() {
        return favorite;
    }

    @Override
    public void onStarClick() {
        toggleFavorite();
    }

    private void toggleFavorite() {
        if (favorite) {
            repo.removeFavorite(article.url, () -> {
                if (!isAdded()) {
                    return;
                }
                favorite = false;
                refreshStar();
                toast("已取消收藏");
            });
        } else if (contentLoaded && contentHtml != null && !contentHtml.isEmpty()) {
            saveFavorite(contentHtml);
        } else {
            repo.loadContent(article, new ArticleRepository.ContentCallback() {
                @Override
                public void onContent(String html, boolean fromLocal) {
                    contentLoaded = true;
                    contentHtml = html;
                    saveFavorite(html);
                }

                @Override
                public void onError(String message) {
                    saveFavorite("");
                }
            });
        }
    }

    private void saveFavorite(String html) {
        repo.addFavorite(article, html, () -> {
            if (!isAdded()) {
                return;
            }
            favorite = true;
            refreshStar();
            toast("已加入收藏");
        });
    }

    private void refreshStar() {
        MainActivity act = activity();
        if (act != null && starAttached) {
            act.bindStar(favorite);
        }
    }

    // ---------------- 阅读行为 ----------------
    private void recordRead() {
        long dwell = SystemClock.elapsedRealtime() - enterTime;
        if (dwell < 500 || !contentLoaded || webView == null) {
            enterTime = SystemClock.elapsedRealtime();
            return;
        }
        float progress = 0f;
        try {
            double contentHeightPx = webView.getContentHeight() * webView.getScale();
            int maxScroll = (int) Math.max(1, contentHeightPx - webView.getHeight());
            progress = Math.max(0f, Math.min(1f, webView.getScrollY() / (float) maxScroll));
            if (contentHeightPx <= webView.getHeight()) {
                progress = 1f;
            }
        } catch (Exception ignored) {
        }
        ReadEvent e = new ReadEvent();
        e.url = article.url;
        e.title = article.title;
        e.category = article.category;
        e.tags = article.tags;
        e.source = article.source;
        e.dwellMs = dwell;
        e.progress = progress;
        e.readAt = System.currentTimeMillis();
        repo.recordRead(e);
        enterTime = SystemClock.elapsedRealtime();
    }

    private MainActivity activity() {
        return (getActivity() instanceof MainActivity) ? (MainActivity) getActivity() : null;
    }

    private void toast(String msg) {
        if (isAdded()) {
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
        }
    }
}
