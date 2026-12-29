package com.newsreader.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.newsreader.app.MainActivity;
import com.newsreader.app.R;
import com.newsreader.app.data.entity.Favorite;
import com.newsreader.app.data.entity.HistoryItem;
import com.newsreader.app.data.entity.ReadingItem;
import com.newsreader.app.repo.ArticleRepository;
import com.newsreader.app.source.RawArticle;
import com.newsreader.app.util.DateUtil;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 浏览历史（按日期分组，7 天）/ 收藏（按日期分组，本地完整正文）/ 阅读列表（最早在上，3 天）。
 */
public class SimpleListFragment extends Fragment {
    public static final int TYPE_HISTORY = 0;
    public static final int TYPE_FAVORITE = 1;
    public static final int TYPE_READING = 2;

    private static final String ARG_TYPE = "type";

    private int type;
    private ArticleRepository repo;
    private SimpleAdapter adapter;
    private TextView tvEmpty;

    public static SimpleListFragment newInstance(int type) {
        SimpleListFragment f = new SimpleListFragment();
        Bundle b = new Bundle();
        b.putInt(ARG_TYPE, type);
        f.setArguments(b);
        return f;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            type = getArguments().getInt(ARG_TYPE, TYPE_HISTORY);
        }
        repo = ArticleRepository.get(requireContext());
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_simple_list, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        TextView tvTitle = view.findViewById(R.id.tvPageTitle);
        tvTitle.setText(titleOf(type));
        tvEmpty = view.findViewById(R.id.tvEmpty);
        RecyclerView recyclerView = view.findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new SimpleAdapter(new SimpleAdapter.Listener() {
            @Override
            public void onRowClick(SimpleAdapter.Row row) {
                openRow(row);
            }

            @Override
            public void onRowLongClick(View anchor, SimpleAdapter.Row row) {
                showRowMenu(anchor, row);
            }
        });
        recyclerView.setAdapter(adapter);
        recyclerView.setLongClickable(true);
        recyclerView.setOnLongClickListener(v -> {
            showRefreshMenu(v);
            return true;
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        load();
    }

    private static String titleOf(int type) {
        switch (type) {
            case TYPE_FAVORITE:
                return "收藏";
            case TYPE_READING:
                return "阅读列表";
            default:
                return "浏览历史";
        }
    }

    private void load() {
        if (type == TYPE_HISTORY) {
            repo.listHistory(list -> {
                if (!isAdded()) {
                    return;
                }
                List<SimpleAdapter.Row> rows = new ArrayList<>();
                String lastDay = "";
                for (HistoryItem h : list) {
                    String day = DateUtil.dayKey(h.visitedAt);
                    if (!day.equals(lastDay)) {
                        rows.add(SimpleAdapter.Row.header(DateUtil.dateHeader(h.visitedAt)));
                        lastDay = day;
                    }
                    rows.add(SimpleAdapter.Row.item(h.title,
                            h.source + "  " + DateUtil.clock(h.visitedAt), h));
                }
                render(rows, "暂无浏览历史（保留最近 7 天）");
            });
        } else if (type == TYPE_FAVORITE) {
            repo.listFavorites(list -> {
                if (!isAdded()) {
                    return;
                }
                List<SimpleAdapter.Row> rows = new ArrayList<>();
                String lastDay = "";
                for (Favorite f : list) {
                    String day = DateUtil.dayKey(f.savedAt);
                    if (!day.equals(lastDay)) {
                        rows.add(SimpleAdapter.Row.header(DateUtil.dateHeader(f.savedAt)));
                        lastDay = day;
                    }
                    rows.add(SimpleAdapter.Row.item(f.title,
                            f.source + "  收藏于 " + DateUtil.clock(f.savedAt) + " · 占用 "
                                    + formatSize(estimateBytes(f)), f));
                }
                render(rows, "暂无收藏");
            });
        } else {
            repo.listReading(list -> {
                if (!isAdded()) {
                    return;
                }
                List<SimpleAdapter.Row> rows = new ArrayList<>();
                for (ReadingItem it : list) {
                    rows.add(SimpleAdapter.Row.item(it.title,
                            it.source + "  " + DateUtil.dateHeader(it.addedAt) + " " + DateUtil.clock(it.addedAt), it));
                }
                render(rows, "暂无阅读列表（保留 3 天）");
            });
        }
    }

    /** 估算一条收藏在本地数据库占用的字节数（标题、正文、来源等文本字段的 UTF-8 字节数）。 */
    private static long estimateBytes(Favorite f) {
        String joined = f.title + f.url + f.source + f.category + f.tags + f.author + f.cover + f.contentHtml;
        return joined.getBytes(StandardCharsets.UTF_8).length;
    }

    private static String formatSize(long bytes) {
        double mb = bytes / 1024.0 / 1024.0;
        if (mb >= 1) {
            return String.format(Locale.US, "%.2f MB", mb);
        }
        return String.format(Locale.US, "%.3f MB", mb);
    }

    private void render(List<SimpleAdapter.Row> rows, String emptyText) {
        adapter.setRows(rows);
        tvEmpty.setText(emptyText);
        tvEmpty.setVisibility(rows.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void openRow(SimpleAdapter.Row row) {
        RawArticle a = new RawArticle();
        Object p = row.payload;
        if (p instanceof HistoryItem) {
            HistoryItem h = (HistoryItem) p;
            a.url = h.url;
            a.title = h.title;
            a.source = h.source;
        } else if (p instanceof Favorite) {
            Favorite f = (Favorite) p;
            a = RawArticle.fromFavorite(f);
        } else if (p instanceof ReadingItem) {
            ReadingItem it = (ReadingItem) p;
            a.url = it.url;
            a.title = it.title;
            a.source = it.source;
        } else {
            return;
        }
        ((MainActivity) requireActivity()).openDetail(a);
    }

    private void showRowMenu(View anchor, SimpleAdapter.Row row) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add("刷新");
        String deleteLabel = type == TYPE_HISTORY ? "删除记录" : (type == TYPE_FAVORITE ? "取消收藏" : "移除");
        menu.getMenu().add(deleteLabel);
        menu.setOnMenuItemClickListener(item -> {
            String t = item.getTitle().toString();
            if ("刷新".equals(t)) {
                load();
                toast("已刷新");
                return true;
            }
            if (deleteLabel.equals(t)) {
                Object p = row.payload;
                if (p instanceof HistoryItem) {
                    repo.deleteHistory(((HistoryItem) p).id);
                } else if (p instanceof Favorite) {
                    repo.removeFavorite(((Favorite) p).url, () -> {
                    });
                } else if (p instanceof ReadingItem) {
                    repo.removeReading(((ReadingItem) p).url, () -> {
                    });
                }
                load();
                return true;
            }
            return false;
        });
        menu.show();
    }

    private void showRefreshMenu(View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        menu.getMenu().add("刷新");
        menu.setOnMenuItemClickListener(item -> {
            load();
            toast("已刷新");
            return true;
        });
        menu.show();
    }

    private void toast(String msg) {
        if (isAdded()) {
            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show();
        }
    }
}
