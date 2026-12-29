package com.newsreader.app.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.newsreader.app.R;
import com.newsreader.app.data.entity.FeedArticle;
import com.newsreader.app.util.DateUtil;

import java.util.ArrayList;
import java.util.List;

/** 信息流列表适配器（含底部"所有新闻均已展示"提示行）。 */
public class NewsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    public interface Listener {
        void onItemClick(FeedArticle article);

        void onItemLongClick(View anchor, FeedArticle article);
    }

    private static final int TYPE_ITEM = 0;
    private static final int TYPE_FOOTER = 1;

    private final List<FeedArticle> items = new ArrayList<>();
    private final Listener listener;
    private float fontScale;

    public NewsAdapter(float fontScale, Listener listener) {
        this.fontScale = fontScale;
        this.listener = listener;
    }

    public void setFontScale(float scale) {
        this.fontScale = scale;
        notifyDataSetChanged();
    }

    public void setItems(List<FeedArticle> list) {
        items.clear();
        if (list != null) {
            items.addAll(list);
        }
        notifyDataSetChanged();
    }

    public List<FeedArticle> getItems() {
        return new ArrayList<>(items);
    }

    public List<String> getUrls() {
        List<String> urls = new ArrayList<>();
        for (FeedArticle a : items) {
            urls.add(a.url);
        }
        return urls;
    }

    @Override
    public int getItemViewType(int position) {
        return position >= items.size() ? TYPE_FOOTER : TYPE_ITEM;
    }

    @Override
    public int getItemCount() {
        return items.isEmpty() ? 0 : items.size() + 1;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_FOOTER) {
            return new FooterHolder(inflater.inflate(R.layout.item_footer, parent, false));
        }
        return new ItemHolder(inflater.inflate(R.layout.item_news, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (holder instanceof ItemHolder) {
            ((ItemHolder) holder).bind(items.get(position), fontScale, listener);
        }
    }

    static class ItemHolder extends RecyclerView.ViewHolder {
        final TextView tvHotBadge;
        final TextView tvTitle;
        final TextView tvSource;
        final TextView tvTime;
        final TextView tvTag;
        final View coverBox;
        final ImageView ivCover;
        final TextView tvPlayBadge;

        ItemHolder(@NonNull View itemView) {
            super(itemView);
            tvHotBadge = itemView.findViewById(R.id.tvHotBadge);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvSource = itemView.findViewById(R.id.tvSource);
            tvTime = itemView.findViewById(R.id.tvTime);
            tvTag = itemView.findViewById(R.id.tvTag);
            coverBox = itemView.findViewById(R.id.coverBox);
            ivCover = itemView.findViewById(R.id.ivCover);
            tvPlayBadge = itemView.findViewById(R.id.tvPlayBadge);
        }

        void bind(final FeedArticle a, float scale, final Listener listener) {
            tvHotBadge.setVisibility(a.isHot ? View.VISIBLE : View.GONE);
            tvTitle.setText(a.title);
            tvTitle.setTextSize(17 * scale);
            tvSource.setText(a.source);
            tvTime.setText(DateUtil.shortTime(a.publishTime));
            String tag = firstTag(a.tags);
            tvTag.setText(tag.isEmpty() ? "" : "#" + tag);
            boolean isVideo = "视频".equals(a.category);
            boolean hasCover = a.cover != null && !a.cover.trim().isEmpty();
            if (hasCover || isVideo) {
                coverBox.setVisibility(View.VISIBLE);
                tvPlayBadge.setVisibility(isVideo ? View.VISIBLE : View.GONE);
                if (hasCover) {
                    ivCover.setVisibility(View.VISIBLE);
                    Glide.with(ivCover).load(a.cover).centerCrop().into(ivCover);
                } else {
                    ivCover.setVisibility(View.GONE);
                }
            } else {
                coverBox.setVisibility(View.GONE);
            }
            itemView.setOnClickListener(v -> listener.onItemClick(a));
            itemView.setOnLongClickListener(v -> {
                listener.onItemLongClick(v, a);
                return true;
            });
        }

        private static String firstTag(String tags) {
            if (tags == null) {
                return "";
            }
            for (String t : tags.split("[,，、\\s]+")) {
                if (!t.trim().isEmpty()) {
                    return t.trim();
                }
            }
            return "";
        }
    }

    static class FooterHolder extends RecyclerView.ViewHolder {
        FooterHolder(@NonNull View itemView) {
            super(itemView);
        }
    }
}
