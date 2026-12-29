package com.newsreader.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.newsreader.app.R;
import com.newsreader.app.repo.SettingsStore;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 首页：顶部可拖动排序的板块栏（长按板块名拖动） + ViewPager2 内容页。
 * 默认顺序：综合新闻、国际新闻、国内新闻、地方新闻、汽车新闻、体育新闻、科技新闻、财经新闻、自选股、我感兴趣的、视频。
 */
public class HomeFragment extends Fragment {
    private static final String KEY_STOCK = "自选股";
    private static final String KEY_INTEREST = "我感兴趣的";
    private static final String KEY_VIDEO = "视频";

    /** {板块标识, 展示名称} */
    private static final String[][] DEFAULT_TABS = {
            {"综合", "综合新闻"},
            {"国际", "国际新闻"},
            {"国内", "国内新闻"},
            {"地方", "地方新闻"},
            {"汽车", "汽车新闻"},
            {"体育", "体育新闻"},
            {"科技", "科技新闻"},
            {"财经", "财经新闻"},
            {KEY_STOCK, KEY_STOCK},
            {KEY_INTEREST, KEY_INTEREST},
            {KEY_VIDEO, "视频"}
    };

    private static final Map<String, String> LABELS = new LinkedHashMap<>();

    static {
        for (String[] tab : DEFAULT_TABS) {
            LABELS.put(tab[0], tab[1]);
        }
    }

    private RecyclerView tabBar;
    private ViewPager2 viewPager;
    private TabAdapter tabAdapter;
    private SettingsStore settings;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        settings = SettingsStore.get(requireContext());
        tabBar = view.findViewById(R.id.tabBar);
        viewPager = view.findViewById(R.id.viewPager);

        List<String> keys = loadTabOrder();
        tabAdapter = new TabAdapter(keys);
        tabBar.setLayoutManager(new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        tabBar.setAdapter(tabAdapter);
        attachDrag();

        viewPager.setAdapter(new HomePagerAdapter(this, new ArrayList<>(keys)));
        viewPager.setOffscreenPageLimit(1);
        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                if (tabAdapter != null && position >= 0 && position < tabAdapter.getItemCount()) {
                    tabAdapter.setSelected(position);
                    tabBar.smoothScrollToPosition(position);
                }
            }
        });
        viewPager.setCurrentItem(0, false);
        tabAdapter.setSelected(0);
        applyAccent();
    }

    @Override
    public void onResume() {
        super.onResume();
        applyAccent();
    }

    private void applyAccent() {
        if (tabAdapter == null || !isAdded()) {
            return;
        }
        tabAdapter.setAccent(SettingsStore.get(requireContext()).getAccentColor());
    }

    // ---------------- 板块顺序持久化 ----------------
    private List<String> loadTabOrder() {
        List<String> saved = new ArrayList<>();
        String raw = settings.getTabOrder();
        if (raw != null && !raw.isEmpty()) {
            for (String k : raw.split(",")) {
                String key = k.trim();
                if (!key.isEmpty()) {
                    saved.add(key);
                }
            }
        }
        boolean valid = saved.size() == DEFAULT_TABS.length;
        if (valid) {
            for (String[] tab : DEFAULT_TABS) {
                if (!saved.contains(tab[0])) {
                    valid = false;
                    break;
                }
            }
        }
        if (!valid) {
            saved = new ArrayList<>();
            for (String[] tab : DEFAULT_TABS) {
                saved.add(tab[0]);
            }
        }
        return saved;
    }

    private void saveTabOrder(List<String> keys) {
        StringBuilder sb = new StringBuilder();
        for (String k : keys) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(k);
        }
        settings.setTabOrder(sb.toString());
    }

    // ---------------- 长按拖动排序 ----------------
    private void attachDrag() {
        ItemTouchHelper.Callback callback = new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder,
                                  @NonNull RecyclerView.ViewHolder target) {
                int from = viewHolder.getAdapterPosition();
                int to = target.getAdapterPosition();
                if (from < 0 || to < 0) {
                    return false;
                }
                tabAdapter.moveItem(from, to);
                return true;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
            }

            @Override
            public boolean isLongPressDragEnabled() {
                return true;
            }

            @Override
            public void onSelectedChanged(@Nullable RecyclerView.ViewHolder viewHolder, int actionState) {
                super.onSelectedChanged(viewHolder, actionState);
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && viewHolder != null) {
                    viewHolder.itemView.setAlpha(0.55f);
                    viewHolder.itemView.setScaleX(1.08f);
                    viewHolder.itemView.setScaleY(1.08f);
                }
            }

            @Override
            public void clearView(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
                super.clearView(recyclerView, viewHolder);
                viewHolder.itemView.setAlpha(1f);
                viewHolder.itemView.setScaleX(1f);
                viewHolder.itemView.setScaleY(1f);
                onOrderChanged();
            }
        };
        new ItemTouchHelper(callback).attachToRecyclerView(tabBar);
    }

    /** 拖动结束后：保存新顺序并重建 ViewPager 适配器，保持当前选中板块不变。 */
    private void onOrderChanged() {
        List<String> keys = new ArrayList<>(tabAdapter.keys);
        String currentKey = keys.get(Math.max(0, Math.min(tabAdapter.selected, keys.size() - 1)));
        saveTabOrder(keys);
        viewPager.setAdapter(null);
        viewPager.setAdapter(new HomePagerAdapter(this, keys));
        int idx = keys.indexOf(currentKey);
        if (idx < 0) {
            idx = 0;
        }
        tabAdapter.setSelected(idx);
        viewPager.setCurrentItem(idx, false);
    }

    // ---------------- 标签适配器 ----------------
    private class TabAdapter extends RecyclerView.Adapter<TabAdapter.VH> {
        final List<String> keys;
        int selected;
        int accent;

        TabAdapter(List<String> keys) {
            this.keys = new ArrayList<>(keys);
            this.accent = settings.getAccentColor();
        }

        void setSelected(int position) {
            this.selected = position;
            notifyDataSetChanged();
        }

        void setAccent(int color) {
            this.accent = color;
            notifyDataSetChanged();
        }

        void moveItem(int from, int to) {
            String k = keys.remove(from);
            keys.add(to, k);
            if (selected == from) {
                selected = to;
            } else if (from < selected && to >= selected) {
                selected--;
            } else if (from > selected && to <= selected) {
                selected++;
            }
            notifyItemMoved(from, to);
        }

        class VH extends RecyclerView.ViewHolder {
            final TextView tvName;
            final View indicator;

            VH(@NonNull View itemView) {
                super(itemView);
                tvName = itemView.findViewById(R.id.tvTabName);
                indicator = itemView.findViewById(R.id.vTabIndicator);
            }
        }

        @NonNull
        @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_tab, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            String key = keys.get(position);
            String label = LABELS.containsKey(key) ? LABELS.get(key) : key;
            holder.tvName.setText(label);
            boolean active = position == selected;
            int secondary = ContextCompat.getColor(requireContext(), R.color.text_secondary);
            holder.tvName.setTextColor(active ? accent : secondary);
            holder.indicator.setBackgroundColor(accent);
            holder.indicator.setVisibility(active ? View.VISIBLE : View.INVISIBLE);
            holder.itemView.setOnClickListener(v -> {
                int pos = holder.getAdapterPosition();
                if (pos >= 0) {
                    viewPager.setCurrentItem(pos, true);
                }
            });
        }

        @Override
        public int getItemCount() {
            return keys.size();
        }
    }

    // ---------------- 内容页 ----------------
    private static class HomePagerAdapter extends FragmentStateAdapter {
        private final List<String> keys;

        HomePagerAdapter(@NonNull Fragment fragment, List<String> keys) {
            super(fragment);
            this.keys = keys;
        }

        @NonNull
        @Override
        public Fragment createFragment(int position) {
            String key = keys.get(position);
            if (KEY_STOCK.equals(key)) {
                return new StockFragment();
            }
            if (KEY_INTEREST.equals(key)) {
                return NewsListFragment.newInstance(NewsListFragment.MODE_INTEREST, KEY_INTEREST);
            }
            if (KEY_VIDEO.equals(key)) {
                return NewsListFragment.newInstance(NewsListFragment.MODE_CATEGORY, KEY_VIDEO);
            }
            return NewsListFragment.newInstance(NewsListFragment.MODE_CATEGORY, key);
        }

        @Override
        public int getItemCount() {
            return keys.size();
        }
    }

    @SuppressWarnings("unused")
    private static final List<String> ALL_KEYS = new ArrayList<>(Arrays.asList(
            "综合", "国际", "国内", "地方", "汽车", "体育", "科技", "财经", KEY_STOCK, KEY_INTEREST, KEY_VIDEO));
}
