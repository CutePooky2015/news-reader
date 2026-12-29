package com.newsreader.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.newsreader.app.R;

import java.util.ArrayList;
import java.util.List;

/** 简单列表：日期分组头 + 标题行（历史/收藏/阅读列表共用）。 */
public class SimpleAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    public static class Row {
        public int viewType; // 0 日期分组头，1 标题行
        public String title = "";
        public String meta = "";
        public Object payload;

        public static Row header(String text) {
            Row r = new Row();
            r.viewType = 0;
            r.title = text;
            return r;
        }

        public static Row item(String title, String meta, Object payload) {
            Row r = new Row();
            r.viewType = 1;
            r.title = title;
            r.meta = meta;
            r.payload = payload;
            return r;
        }
    }

    public interface Listener {
        void onRowClick(Row row);

        void onRowLongClick(View anchor, Row row);
    }

    private final List<Row> rows = new ArrayList<>();
    private final Listener listener;

    public SimpleAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setRows(List<Row> list) {
        rows.clear();
        if (list != null) {
            rows.addAll(list);
        }
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return rows.get(position).viewType;
    }

    @Override
    public int getItemCount() {
        return rows.size();
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == 0) {
            return new HeaderHolder(inflater.inflate(R.layout.item_date_header, parent, false));
        }
        return new RowHolder(inflater.inflate(R.layout.item_simple, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        final Row row = rows.get(position);
        if (holder instanceof HeaderHolder) {
            ((HeaderHolder) holder).tvDateHeader.setText(row.title);
        } else if (holder instanceof RowHolder) {
            RowHolder h = (RowHolder) holder;
            h.tvTitle.setText(row.title);
            h.tvMeta.setText(row.meta);
            h.tvMeta.setVisibility(row.meta == null || row.meta.isEmpty() ? View.GONE : View.VISIBLE);
            h.itemView.setOnClickListener(v -> listener.onRowClick(row));
            h.itemView.setOnLongClickListener(v -> {
                listener.onRowLongClick(v, row);
                return true;
            });
        }
    }

    static class HeaderHolder extends RecyclerView.ViewHolder {
        final TextView tvDateHeader;

        HeaderHolder(@NonNull View itemView) {
            super(itemView);
            tvDateHeader = itemView.findViewById(R.id.tvDateHeader);
        }
    }

    static class RowHolder extends RecyclerView.ViewHolder {
        final TextView tvTitle;
        final TextView tvMeta;

        RowHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvMeta = itemView.findViewById(R.id.tvMeta);
        }
    }
}
