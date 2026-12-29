package com.newsreader.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.newsreader.app.MainActivity;
import com.newsreader.app.R;
import com.newsreader.app.repo.SettingsStore;
import com.newsreader.app.repo.StockRepository;
import com.newsreader.app.source.RawArticle;
import com.newsreader.app.util.DateUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * 个股「更多」列表页：新闻（上限 1000 条）或公告（上限 3000 条），每次加载 100 条，
 * 还有更多时底部提示「更多」，点击后在本页继续追加后 100 条。
 */
public class StockNewsListFragment extends Fragment {
    public static final int TYPE_NEWS = 0;
    public static final int TYPE_ANN = 1;

    private static final String ARG_CODE = "code";
    private static final String ARG_NAME = "name";
    private static final String ARG_TYPE = "type";

    private String code;
    private String name;
    private int type;
    private StockRepository repo;
    private SettingsStore settings;

    private RecyclerView recyclerView;
    private View progress;
    private TextView tvEmpty;
    private TextView tvMore;
    private Adapter adapter;

    private final List<StockRepository.NewsItem> items = new ArrayList<>();
    private int nextPage = 1;
    private boolean loading;
    private boolean hasMore = true;

    public static StockNewsListFragment newInstance(String code, String name, int type) {
        StockNewsListFragment f = new StockNewsListFragment();
        Bundle b = new Bundle();
        b.putString(ARG_CODE, code);
        b.putString(ARG_NAME, name);
        b.putInt(ARG_TYPE, type);
        f.setArguments(b);
        return f;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            code = getArguments().getString(ARG_CODE, "");
            name = getArguments().getString(ARG_NAME, "");
            type = getArguments().getInt(ARG_TYPE, TYPE_NEWS);
        }
        repo = StockRepository.get(requireContext());
        settings = SettingsStore.get(requireContext());
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_stock_news_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        String code6 = code.contains(".") ? code.substring(code.indexOf('.') + 1) : code;
        TextView tvTitle = view.findViewById(R.id.tvPageTitle);
        tvTitle.setText(name + " · " + (type == TYPE_NEWS ? "新闻" : "公告") + "（" + code6 + "）");
        view.findViewById(R.id.tvBack).setOnClickListener(v ->
                requireActivity().getOnBackPressedDispatcher().onBackPressed());

        recyclerView = view.findViewById(R.id.recyclerView);
        progress = view.findViewById(R.id.progress);
        tvEmpty = view.findViewById(R.id.tvEmpty);
        tvMore = view.findViewById(R.id.tvMore);
        adapter = new Adapter();
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerView.setAdapter(adapter);
        tvMore.setOnClickListener(v -> {
            if (!loading && hasMore && items.size() < cap()) {
                loadNext();
            }
        });
        loadNext();
    }

    private int cap() {
        return type == TYPE_NEWS ? StockRepository.NEWS_MAX_COUNT : StockRepository.ANN_MAX_COUNT;
    }

    private void loadNext() {
        if (loading || !hasMore || items.size() >= cap()) {
            updateFooter();
            return;
        }
        loading = true;
        if (items.isEmpty()) {
            progress.setVisibility(View.VISIBLE);
        }
        tvMore.setText("加载中…");
        StockRepository.NewsPageCallback cb = (list, more) -> {
            if (!isAdded()) {
                return;
            }
            loading = false;
            progress.setVisibility(View.GONE);
            if (list != null) {
                items.addAll(list);
            }
            boolean moreAvailable = more && list != null && !list.isEmpty();
            if (items.size() >= cap()) {
                moreAvailable = false;
            }
            hasMore = moreAvailable;
            nextPage++;
            adapter.notifyDataSetChanged();
            tvEmpty.setVisibility(items.isEmpty() && !hasMore ? View.VISIBLE : View.GONE);
            updateFooter();
        };
        if (type == TYPE_NEWS) {
            repo.fetchStockNewsPage(name, nextPage, StockRepository.NEWS_PAGE_SIZE, cb);
        } else {
            repo.fetchStockAnnPage(code, nextPage, StockRepository.ANN_PAGE_SIZE, cb);
        }
    }

    private void updateFooter() {
        if (tvMore == null) {
            return;
        }
        if (loading) {
            tvMore.setVisibility(View.VISIBLE);
            tvMore.setClickable(false);
            tvMore.setTextColor(requireContext().getColor(R.color.text_secondary));
            return;
        }
        int accent = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.primary);
        int secondary = androidx.core.content.ContextCompat.getColor(requireContext(), R.color.text_secondary);
        if (hasMore && items.size() < cap()) {
            tvMore.setVisibility(View.VISIBLE);
            tvMore.setClickable(true);
            tvMore.setTextColor(accent);
            tvMore.setText("更多");
        } else if (!items.isEmpty() && items.size() >= cap()) {
            tvMore.setVisibility(View.VISIBLE);
            tvMore.setClickable(false);
            tvMore.setTextColor(secondary);
            tvMore.setText("已展示全部 " + cap() + " 条");
        } else if (!items.isEmpty()) {
            tvMore.setVisibility(View.VISIBLE);
            tvMore.setClickable(false);
            tvMore.setTextColor(secondary);
            tvMore.setText("已全部展示（共 " + items.size() + " 条）");
        } else {
            tvMore.setVisibility(View.GONE);
        }
    }

    private class Adapter extends RecyclerView.Adapter<VH> {
        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_stock_news, parent, false);
            return new VH(v);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            final StockRepository.NewsItem item = items.get(position);
            holder.title.setText(item.title);
            holder.title.setTextSize(15 * settings.getFontScale());
            String time = DateUtil.shortTime(DateUtil.parse(item.time));
            holder.meta.setText(item.source + (time.isEmpty() ? "" : "  " + time));
            holder.itemView.setOnClickListener(v -> {
                if (!isAdded()) {
                    return;
                }
                RawArticle a = new RawArticle();
                a.url = item.url;
                a.title = item.title;
                a.source = item.source;
                a.publishTime = DateUtil.parse(item.time);
                a.category = "自选股";
                ((MainActivity) requireActivity()).openDetail(a);
            });
        }

        @Override
        public int getItemCount() {
            return items.size();
        }
    }

    private static class VH extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView meta;

        VH(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.tvRowTitle);
            meta = itemView.findViewById(R.id.tvRowMeta);
        }
    }
}
