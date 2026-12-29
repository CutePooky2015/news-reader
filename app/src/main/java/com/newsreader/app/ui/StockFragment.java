package com.newsreader.app.ui;

import android.graphics.Color;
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
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.newsreader.app.MainActivity;
import com.newsreader.app.R;
import com.newsreader.app.data.entity.Stock;
import com.newsreader.app.repo.SettingsStore;
import com.newsreader.app.repo.StockRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 自选股：列表行情、空态/底部 + 添加、长按拖动排序、单击进个股详情。 */
public class StockFragment extends Fragment {
    private StockRepository repo;
    private SettingsStore settings;
    private RecyclerView recyclerView;
    private SwipeRefreshLayout swipe;
    private View emptyView;
    private StockAdapter adapter;

    private final List<Stock> stocks = new ArrayList<>();
    private final Map<String, StockRepository.Quote> quotes = new HashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_stock, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repo = StockRepository.get(requireContext());
        settings = SettingsStore.get(requireContext());
        recyclerView = view.findViewById(R.id.recyclerView);
        swipe = view.findViewById(R.id.swipeRefresh);
        emptyView = view.findViewById(R.id.emptyView);
        TextView btnBigAdd = view.findViewById(R.id.btnBigAdd);

        recyclerView.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new StockAdapter();
        recyclerView.setAdapter(adapter);

        ItemTouchHelper helper = new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(
                ItemTouchHelper.UP | ItemTouchHelper.DOWN, 0) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder viewHolder,
                                  @NonNull RecyclerView.ViewHolder target) {
                int from = viewHolder.getBindingAdapterPosition();
                int to = target.getBindingAdapterPosition();
                if (from < 0 || to < 0 || from >= stocks.size() || to >= stocks.size()) {
                    return false;
                }
                Collections.swap(stocks, from, to);
                adapter.notifyItemMoved(from, to);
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
                    viewHolder.itemView.setAlpha(0.6f);
                }
            }

            @Override
            public void clearView(@NonNull RecyclerView recyclerView, @NonNull RecyclerView.ViewHolder viewHolder) {
                super.clearView(recyclerView, viewHolder);
                viewHolder.itemView.setAlpha(1f);
                repo.saveOrder(new ArrayList<>(stocks));
            }
        });
        helper.attachToRecyclerView(recyclerView);

        swipe.setColorSchemeColors(settings.getAccentColor());
        swipe.setOnRefreshListener(this::loadQuotes);
        btnBigAdd.setOnClickListener(v -> showAddDialog());
    }

    @Override
    public void onResume() {
        super.onResume();
        if (swipe != null) {
            swipe.setColorSchemeColors(settings.getAccentColor());
        }
        loadStocks();
    }

    private void loadStocks() {
        repo.listStocks(list -> {
            if (!isAdded()) {
                return;
            }
            applyStocks(list);
        });
    }

    private void applyStocks(List<Stock> list) {
        stocks.clear();
        stocks.addAll(list);
        if (stocks.isEmpty()) {
            emptyView.setVisibility(View.VISIBLE);
            swipe.setVisibility(View.INVISIBLE);
            swipe.setRefreshing(false);
        } else {
            emptyView.setVisibility(View.GONE);
            swipe.setVisibility(View.VISIBLE);
        }
        adapter.notifyDataSetChanged();
        if (!stocks.isEmpty()) {
            loadQuotes();
        }
    }

    private void loadQuotes() {
        if (stocks.isEmpty()) {
            swipe.setRefreshing(false);
            return;
        }
        repo.fetchQuotes(new ArrayList<>(stocks), map -> {
            if (!isAdded()) {
                return;
            }
            quotes.clear();
            quotes.putAll(map);
            adapter.notifyDataSetChanged();
            swipe.setRefreshing(false);
        });
    }

    private void showAddDialog() {
        DialogHelper.showAddStockDialog(requireContext(), repo, list -> {
            if (!isAdded()) {
                return;
            }
            applyStocks(list);
        });
    }

    private class StockAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int TYPE_STOCK = 0;
        private static final int TYPE_ADD = 1;

        @Override
        public int getItemViewType(int position) {
            return position >= stocks.size() ? TYPE_ADD : TYPE_STOCK;
        }

        @Override
        public int getItemCount() {
            return stocks.isEmpty() ? 0 : stocks.size() + 1;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            LayoutInflater inflater = LayoutInflater.from(parent.getContext());
            if (viewType == TYPE_ADD) {
                View v = inflater.inflate(R.layout.item_add_row, parent, false);
                v.setOnClickListener(x -> showAddDialog());
                return new AddHolder(v);
            }
            return new StockHolder(inflater.inflate(R.layout.item_stock, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
            if (!(holder instanceof StockHolder)) {
                return;
            }
            StockHolder h = (StockHolder) holder;
            final Stock s = stocks.get(position);
            String code6 = s.code.contains(".") ? s.code.substring(s.code.indexOf('.') + 1) : s.code;
            h.tvName.setText(s.name);
            h.tvCode.setText((s.market == null ? "" : s.market.toUpperCase(Locale.ROOT)) + code6);
            StockRepository.Quote q = quotes.get(s.code);
            int neutral = ContextCompat.getColor(requireContext(), R.color.text_secondary);
            if (q != null && q.ok) {
                h.tvPrice.setText(String.format(Locale.CHINA, "%.2f", q.price));
                h.tvPct.setText(String.format(Locale.CHINA, "%+.2f  %+.2f%%", q.change, q.pct));
                int color;
                if (q.pct > 0) {
                    color = ContextCompat.getColor(requireContext(), R.color.stock_up);
                } else if (q.pct < 0) {
                    color = ContextCompat.getColor(requireContext(), R.color.stock_down);
                } else {
                    color = neutral;
                }
                h.tvPrice.setTextColor(color);
                h.tvPct.setTextColor(color);
            } else {
                h.tvPrice.setText("--");
                h.tvPct.setText("--");
                h.tvPrice.setTextColor(Color.parseColor("#888888"));
                h.tvPct.setTextColor(neutral);
            }
            h.itemView.setOnClickListener(v -> {
                MainActivity act = (MainActivity) requireActivity();
                act.openFragment(StockDetailFragment.newInstance(s.code, s.name), "stock_" + s.code);
            });
        }
    }

    static class StockHolder extends RecyclerView.ViewHolder {
        final TextView tvName;
        final TextView tvCode;
        final TextView tvPrice;
        final TextView tvPct;

        StockHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvStockName);
            tvCode = itemView.findViewById(R.id.tvStockCode);
            tvPrice = itemView.findViewById(R.id.tvStockPrice);
            tvPct = itemView.findViewById(R.id.tvStockPct);
        }
    }

    static class AddHolder extends RecyclerView.ViewHolder {
        AddHolder(@NonNull View itemView) {
            super(itemView);
        }
    }
}
