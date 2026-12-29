package com.newsreader.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.newsreader.app.MainActivity;
import com.newsreader.app.R;
import com.newsreader.app.data.entity.FeedArticle;
import com.newsreader.app.recommend.KeywordExtractor;
import com.newsreader.app.repo.ArticleRepository;
import com.newsreader.app.repo.NewsRepository;
import com.newsreader.app.repo.SettingsStore;
import com.newsreader.app.source.RawArticle;
import com.newsreader.app.ui.widget.RefreshableRecyclerView;

import java.util.ArrayList;
import java.util.List;

/**
 * 信息流页面：分类新闻 / 推荐 / 我感兴趣的 三种模式共用。
 * 每个分类共 100 条，热点在前，其余普通新闻；底部提示"所有新闻均已展示，继续上划即将刷新"。
 */
public class NewsListFragment extends Fragment {
    public static final int MODE_CATEGORY = 0;
    public static final int MODE_RECOMMEND = 1;
    public static final int MODE_INTEREST = 2;

    private static final String ARG_MODE = "mode";
    private static final String ARG_CATEGORY = "category";

    private int mode;
    private String category;

    private NewsRepository newsRepo;
    private ArticleRepository articleRepo;
    private SettingsStore settings;

    private RefreshableRecyclerView recyclerView;
    private SwipeRefreshLayout swipe;
    private NewsAdapter adapter;
    private View progressBar;
    private View emptyView;
    private View errorView;
    private TextView tvError;
    private TextView btnRetry;
    private TextView tvEmptyHint;
    private TextView btnBigAdd;
    private LinearLayout interestHeader;
    private LinearLayout tagContainer;
    private TextView btnManageTags;

    private final List<String> interestTags = new ArrayList<>();
    private boolean loading;
    private String loadedRegionKey;

    public static NewsListFragment newInstance(int mode, String category) {
        NewsListFragment f = new NewsListFragment();
        Bundle args = new Bundle();
        args.putInt(ARG_MODE, mode);
        args.putString(ARG_CATEGORY, category);
        f.setArguments(args);
        return f;
    }

    private final NewsRepository.FeedCallback callback = new NewsRepository.FeedCallback() {
        @Override
        public void onData(List<FeedArticle> list) {
            if (!isAdded()) {
                return;
            }
            loading = false;
            swipe.setRefreshing(false);
            progressBar.setVisibility(View.GONE);
            adapter.setItems(list);
            if (list.isEmpty()) {
                if (mode == MODE_INTEREST && interestTags.isEmpty()) {
                    emptyView.setVisibility(View.VISIBLE);
                    errorView.setVisibility(View.GONE);
                } else {
                    showError(mode == MODE_INTEREST ? "没有找到与标签相关的新闻，可调整标签后重试" : "暂无新闻，请稍后重试", false);
                }
            } else {
                errorView.setVisibility(View.GONE);
            }
        }

        @Override
        public void onError(String message) {
            if (!isAdded()) {
                return;
            }
            loading = false;
            swipe.setRefreshing(false);
            progressBar.setVisibility(View.GONE);
            String msg = (message == null || message.isEmpty()) ? "加载失败，请检查网络" : message;
            if (adapter.getItemCount() == 0) {
                showError(msg, true);
            } else {
                Toast.makeText(requireContext(), "加载失败：" + msg, Toast.LENGTH_SHORT).show();
            }
        }
    };

    private final ArticleRepository.TagsCallback tagsCallback = new ArticleRepository.TagsCallback() {
        @Override
        public void onTags(List<String> tags) {
            if (!isAdded()) {
                return;
            }
            interestTags.clear();
            interestTags.addAll(tags);
            renderInterestHeader();
            if (tags.isEmpty()) {
                adapter.setItems(new ArrayList<>());
                emptyView.setVisibility(View.VISIBLE);
                tvEmptyHint.setText("点击 + 输入你感兴趣的标签");
                progressBar.setVisibility(View.GONE);
                errorView.setVisibility(View.GONE);
                swipe.setRefreshing(false);
                loading = false;
            }
        }
    };

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            mode = getArguments().getInt(ARG_MODE, MODE_CATEGORY);
            category = getArguments().getString(ARG_CATEGORY, "国际");
        }
        newsRepo = NewsRepository.get(requireContext());
        articleRepo = ArticleRepository.get(requireContext());
        settings = SettingsStore.get(requireContext());
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_feed, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        recyclerView = view.findViewById(R.id.recyclerView);
        swipe = view.findViewById(R.id.swipeRefresh);
        progressBar = view.findViewById(R.id.progressBar);
        emptyView = view.findViewById(R.id.emptyView);
        errorView = view.findViewById(R.id.errorView);
        tvError = view.findViewById(R.id.tvError);
        btnRetry = view.findViewById(R.id.btnRetry);
        tvEmptyHint = view.findViewById(R.id.tvEmptyHint);
        btnBigAdd = view.findViewById(R.id.btnBigAdd);
        interestHeader = view.findViewById(R.id.interestHeader);
        tagContainer = view.findViewById(R.id.tagContainer);
        btnManageTags = view.findViewById(R.id.btnManageTags);

        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new NewsAdapter(settings.getFontScale(), new NewsAdapter.Listener() {
            @Override
            public void onItemClick(FeedArticle article) {
                MainActivity act = (MainActivity) requireActivity();
                if ("视频".equals(article.category)) {
                    act.openFragment(VideoDetailFragment.newInstance(article), "video_" + System.currentTimeMillis());
                } else {
                    act.openDetail(RawArticle.fromFeed(article));
                }
            }

            @Override
            public void onItemLongClick(View anchor, FeedArticle article) {
                showArticleMenu(anchor, article);
            }
        });
        recyclerView.setAdapter(adapter);
        recyclerView.setLongClickable(true);
        recyclerView.setOnLongClickListener(v -> {
            showRefreshOnlyMenu(v);
            return true;
        });
        swipe.setColorSchemeColors(settings.getAccentColor());
        swipe.setOnRefreshListener(() -> refresh(false));
        recyclerView.setOnBottomPullListener(() -> refresh(true));
        btnRetry.setOnClickListener(v -> {
            if (mode == MODE_INTEREST) {
                loadTagsAndFeed();
            } else {
                load(true);
            }
        });
        btnBigAdd.setOnClickListener(v -> openTagDialog());
        btnManageTags.setOnClickListener(v -> openTagDialog());

        if (mode == MODE_RECOMMEND) {
            view.findViewById(R.id.recommendHeader).setVisibility(View.VISIBLE);
            view.findViewById(R.id.btnBackHome).setOnClickListener(v ->
                    ((MainActivity) requireActivity()).goHome());
        }

        if (mode == MODE_INTEREST) {
            interestHeader.setVisibility(View.VISIBLE);
            emptyView.setVisibility(View.GONE);
            loadTagsAndFeed();
        } else {
            load(false);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        if (adapter != null) {
            adapter.setFontScale(settings.getFontScale());
        }
        if (swipe != null) {
            swipe.setColorSchemeColors(settings.getAccentColor());
        }
        if (mode == MODE_CATEGORY) {
            String key = newsRepo.keyFor(category);
            if (loadedRegionKey != null && !loadedRegionKey.equals(key)) {
                load(true);
            } else if (adapter != null && adapter.getItemCount() == 0 && !loading) {
                load(false);
            }
        } else if (mode == MODE_INTEREST) {
            if (articleRepo != null) {
                articleRepo.listInterestTags(tags -> {
                    if (!isAdded()) {
                        return;
                    }
                    if (!tags.equals(interestTags)) {
                        loadTagsAndFeed();
                    }
                });
            }
        } else if (mode == MODE_RECOMMEND && adapter != null && adapter.getItemCount() == 0 && !loading) {
            load(false);
        }
    }

    // ---------------- 加载 / 刷新 ----------------
    private void load(boolean force) {
        if (loading) {
            return;
        }
        loading = true;
        if (adapter.getItemCount() == 0) {
            progressBar.setVisibility(View.VISIBLE);
        }
        errorView.setVisibility(View.GONE);
        if (mode == MODE_CATEGORY) {
            loadedRegionKey = newsRepo.keyFor(category);
            newsRepo.loadFeed(category, loadedRegionKey, force, callback);
        } else if (mode == MODE_RECOMMEND) {
            articleRepo.loadRecommend(false, callback);
        } else {
            loading = false;
            loadTagsAndFeed();
        }
    }

    private void loadTagsAndFeed() {
        loading = true;
        articleRepo.listInterestTags(tags -> {
            if (!isAdded()) {
                return;
            }
            interestTags.clear();
            interestTags.addAll(tags);
            renderInterestHeader();
            if (tags.isEmpty()) {
                loading = false;
                adapter.setItems(new ArrayList<>());
                emptyView.setVisibility(View.VISIBLE);
                tvEmptyHint.setText("点击 + 输入你感兴趣的标签");
                progressBar.setVisibility(View.GONE);
                errorView.setVisibility(View.GONE);
                swipe.setRefreshing(false);
            } else {
                emptyView.setVisibility(View.GONE);
                if (adapter.getItemCount() == 0) {
                    progressBar.setVisibility(View.VISIBLE);
                }
                articleRepo.loadInterestFeed(false, callback);
            }
        });
    }

    private void loadInterestFeed(boolean reshuffle) {
        if (loading && !reshuffle) {
            return;
        }
        loading = true;
        errorView.setVisibility(View.GONE);
        articleRepo.loadInterestFeed(reshuffle, callback);
    }

    private void refresh(final boolean fromBottom) {
        if (loading) {
            swipe.setRefreshing(false);
            return;
        }
        if (mode == MODE_INTEREST && interestTags.isEmpty()) {
            swipe.setRefreshing(false);
            return;
        }
        loading = true;
        if (fromBottom) {
            Toast.makeText(requireContext(), "正在刷新…", Toast.LENGTH_SHORT).show();
        }
        if (mode == MODE_CATEGORY) {
            newsRepo.refreshFeed(category, newsRepo.keyFor(category), adapter.getUrls(), callback);
        } else if (mode == MODE_RECOMMEND) {
            articleRepo.loadRecommend(true, callback);
        } else {
            articleRepo.loadInterestFeed(true, callback);
        }
    }

    private void showError(String msg, boolean showRetry) {
        if (!isAdded()) {
            return;
        }
        tvError.setText(msg);
        btnRetry.setVisibility(showRetry ? View.VISIBLE : View.GONE);
        errorView.setVisibility(View.VISIBLE);
    }

    // ---------------- 我感兴趣的标签 ----------------
    private void renderInterestHeader() {
        if (tagContainer == null || !isAdded()) {
            return;
        }
        tagContainer.removeAllViews();
        if (interestTags.isEmpty()) {
            interestHeader.setVisibility(View.GONE);
            return;
        }
        interestHeader.setVisibility(View.VISIBLE);
        int accent = settings.getAccentColor();
        for (final String tag : new ArrayList<>(interestTags)) {
            TextView chip = new TextView(requireContext());
            chip.setText("#" + tag + "  ×");
            chip.setTextSize(13);
            chip.setTextColor(accent);
            chip.setBackgroundResource(R.drawable.bg_chip);
            chip.setPadding(dp(10), dp(5), dp(10), dp(5));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(6);
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> articleRepo.removeInterestTag(tag, tags -> {
                if (!isAdded()) {
                    return;
                }
                interestTags.clear();
                interestTags.addAll(tags);
                renderInterestHeader();
                if (tags.isEmpty()) {
                    loadTagsAndFeed();
                } else {
                    loadInterestFeed(true);
                }
            }));
            tagContainer.addView(chip);
        }
    }

    private void openTagDialog() {
        DialogHelper.showInterestTagsDialog(requireContext(), interestTags.size(), tags ->
                articleRepo.addInterestTags(tags, result -> {
                    if (!isAdded()) {
                        return;
                    }
                    interestTags.clear();
                    interestTags.addAll(result);
                    renderInterestHeader();
                    emptyView.setVisibility(View.GONE);
                    loadInterestFeed(false);
                }));
    }

    // ---------------- 长按菜单 ----------------
    private void showArticleMenu(View anchor, final FeedArticle a) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add("加入收藏");
        menu.getMenu().add("加入阅读列表");
        menu.getMenu().add("不显示此类新闻");
        menu.getMenu().add("刷新");
        menu.setOnMenuItemClickListener(item -> {
            String title = item.getTitle().toString();
            switch (title) {
                case "刷新":
                    refresh(false);
                    return true;
                case "加入收藏": {
                    final RawArticle raw = RawArticle.fromFeed(a);
                    articleRepo.loadContent(raw, new ArticleRepository.ContentCallback() {
                        @Override
                        public void onContent(String contentHtml, boolean fromLocal) {
                            articleRepo.addFavorite(raw, contentHtml, () ->
                                    toast("已加入收藏"));
                        }

                        @Override
                        public void onError(String message) {
                            articleRepo.addFavorite(raw, "", () ->
                                    toast("已加入收藏（正文暂未获取到）"));
                        }
                    });
                    return true;
                }
                case "加入阅读列表":
                    articleRepo.addReading(RawArticle.fromFeed(a), () ->
                            toast("已加入阅读列表"));
                    return true;
                case "不显示此类新闻": {
                    List<String> keywords = KeywordExtractor.extract(a.title,
                            (a.summary == null ? "" : a.summary) + " " + (a.tags == null ? "" : a.tags), a.tags);
                    DialogHelper.showKeywordHideDialog(requireContext(), keywords, picked -> {
                        for (String kw : picked) {
                            newsRepo.addHiddenRule("KEYWORD", kw);
                        }
                        toast("已屏蔽关键词：" + joinStrings(picked));
                        List<FeedArticle> remain = new ArrayList<>();
                        for (FeedArticle x : adapter.getItems()) {
                            String text = x.title + " " + x.summary + " " + x.tags;
                            boolean hide = false;
                            for (String kw : picked) {
                                if (NewsRepository.matchesKeywords(text, java.util.Collections.singletonList(kw))) {
                                    hide = true;
                                    break;
                                }
                            }
                            if (!hide) {
                                remain.add(x);
                            }
                        }
                        adapter.setItems(remain);
                    });
                    return true;
                }
                default:
                    return false;
            }
        });
        menu.show();
    }

    private void showRefreshOnlyMenu(View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add("刷新");
        menu.setOnMenuItemClickListener(item -> {
            refresh(false);
            return true;
        });
        menu.show();
    }

    private void toast(String msg) {
        if (isAdded()) {
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
        }
    }

    private static String joinStrings(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (String s : list) {
            if (sb.length() > 0) {
                sb.append("、");
            }
            sb.append(s);
        }
        return sb.toString();
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
