package com.newsreader.app.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.newsreader.app.R;
import com.newsreader.app.data.entity.Stock;
import com.newsreader.app.repo.ArticleRepository;
import com.newsreader.app.repo.StockRepository;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 公共弹窗：不显示此类新闻（关键词屏蔽）、我感兴趣的标签输入、添加自选股。 */
public final class DialogHelper {
    public interface KeywordsCallback {
        void onKeywords(List<String> keywords);
    }

    public interface TagsCallback {
        void onTags(List<String> tags);
    }

    private DialogHelper() {
    }

    private static int dp(Context ctx, float v) {
        return (int) (v * ctx.getResources().getDisplayMetrics().density + 0.5f);
    }

    /** 不显示此类新闻：展示算法提取的 2~4 个关键词，勾选后按关键词屏蔽（标题/摘要/标签命中即隐藏）。 */
    public static void showKeywordHideDialog(Context ctx, final List<String> rawKeywords, final KeywordsCallback cb) {
        final List<String> keywords = new ArrayList<>();
        if (rawKeywords != null) {
            for (String k : rawKeywords) {
                String s = com.newsreader.app.recommend.KeywordExtractor.sanitizeKeyword(k);
                if (s.length() >= 2 && !keywords.contains(s)) {
                    keywords.add(s);
                }
            }
        }
        if (keywords.isEmpty()) {
            Toast.makeText(ctx, "未能提取到可屏蔽的关键词", Toast.LENGTH_SHORT).show();
            return;
        }
        LinearLayout ll = new LinearLayout(ctx);
        ll.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(ctx, 20);
        ll.setPadding(pad, dp(ctx, 6), pad, 0);

        TextView hint = new TextView(ctx);
        hint.setText("根据新闻内容提取的关键词，勾选后标题/摘要/标签包含这些词的新闻将不再显示：");
        hint.setTextSize(13);
        hint.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary));
        hint.setPadding(0, 0, 0, dp(ctx, 8));
        ll.addView(hint);

        final List<CheckBox> boxes = new ArrayList<>();
        for (String k : keywords) {
            CheckBox box = new CheckBox(ctx);
            box.setText(k);
            box.setTextSize(15);
            box.setTextColor(ContextCompat.getColor(ctx, R.color.text_title));
            box.setChecked(true);
            box.setPadding(0, dp(ctx, 2), 0, dp(ctx, 2));
            ll.addView(box);
            boxes.add(box);
        }

        new AlertDialog.Builder(ctx)
                .setTitle("不显示此类新闻")
                .setView(ll)
                .setPositiveButton("确定", (d, w) -> {
                    List<String> picked = new ArrayList<>();
                    for (int i = 0; i < boxes.size(); i++) {
                        if (boxes.get(i).isChecked()) {
                            picked.add(keywords.get(i));
                        }
                    }
                    if (picked.isEmpty()) {
                        Toast.makeText(ctx, "请至少勾选一个关键词", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    cb.onKeywords(picked);
                })
                .setNegativeButton("放弃", null)
                .show();
    }

    /** 我感兴趣的标签：单个弹窗，初始一个输入框+加号，点击加号追加输入框，单次最多 10 个，累计最多 20 个。 */
    public static void showInterestTagsDialog(Context ctx, final int existingCount, final TagsCallback cb) {
        View view = LayoutInflater.from(ctx).inflate(R.layout.dialog_interest_tags, null);
        TextView hint = view.findViewById(R.id.tvDialogHint);
        final LinearLayout container = view.findViewById(R.id.tagInputContainer);
        final int remaining = Math.max(0, ArticleRepository.MAX_TOTAL_TAGS - existingCount);
        final int maxInputs = Math.min(ArticleRepository.MAX_TAGS_PER_DIALOG, remaining);
        hint.setText("已有 " + existingCount + "/" + ArticleRepository.MAX_TOTAL_TAGS
                + " 个标签，本次最多可输入 " + maxInputs + " 个；累计不超过 "
                + ArticleRepository.MAX_TOTAL_TAGS + " 个。");

        final List<EditText> inputs = new ArrayList<>();
        final List<TextView> plusViews = new ArrayList<>();
        final int accent = com.newsreader.app.repo.SettingsStore.get(ctx).getAccentColor();

        if (maxInputs <= 0) {
            TextView tip = new TextView(ctx);
            tip.setText("已达到 20 个标签上限，请先删除已有标签后再添加。");
            tip.setTextSize(14);
            tip.setTextColor(ContextCompat.getColor(ctx, R.color.text_secondary));
            tip.setPadding(0, dp(ctx, 10), 0, dp(ctx, 10));
            container.addView(tip);
        }

        final Runnable[] addRow = new Runnable[1];
        addRow[0] = () -> {
            if (inputs.size() >= maxInputs) {
                return;
            }
            for (TextView p : plusViews) {
                p.setVisibility(View.GONE);
            }
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);

            EditText et = new EditText(ctx);
            et.setHint("输入感兴趣的标签");
            et.setSingleLine(true);
            et.setTextSize(15);
            et.setTextColor(ContextCompat.getColor(ctx, R.color.text_title));
            et.setHintTextColor(ContextCompat.getColor(ctx, R.color.text_hint));
            row.addView(et, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView plus = new TextView(ctx);
            plus.setText("＋");
            plus.setTextSize(22);
            plus.setTextColor(accent);
            plus.setPadding(dp(ctx, 12), dp(ctx, 4), dp(ctx, 4), dp(ctx, 4));
            plus.setGravity(Gravity.CENTER);
            plus.setClickable(true);
            plus.setOnClickListener(v -> addRow[0].run());
            row.addView(plus, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));

            container.addView(row);
            inputs.add(et);
            plusViews.add(plus);
            plus.setVisibility(inputs.size() < maxInputs ? View.VISIBLE : View.GONE);
        };
        if (maxInputs > 0) {
            addRow[0].run();
        }

        final AlertDialog dialog = new AlertDialog.Builder(ctx)
                .setTitle("我感兴趣的")
                .setView(view)
                .setPositiveButton("确定", null)
                .setNegativeButton("放弃", null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Set<String> tags = new LinkedHashSet<>();
            for (EditText et : inputs) {
                String t = et.getText().toString().trim();
                if (!t.isEmpty()) {
                    tags.add(t);
                }
            }
            if (tags.isEmpty()) {
                Toast.makeText(ctx, "请至少输入一个标签", Toast.LENGTH_SHORT).show();
                return;
            }
            cb.onTags(new ArrayList<>(tags));
            dialog.dismiss();
        }));
        dialog.show();
    }

    /** 添加自选股：输入关键词搜索，点击结果加入自选列表。 */
    public static void showAddStockDialog(final Context ctx, final StockRepository repo,
                                          final StockRepository.StocksCallback cb) {
        LinearLayout ll = new LinearLayout(ctx);
        ll.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(ctx, 16);
        ll.setPadding(pad, dp(ctx, 8), pad, 0);

        final EditText et = new EditText(ctx);
        et.setHint("输入股票代码或名称，如 600519 / 茅台");
        et.setSingleLine(true);
        et.setTextSize(15);
        et.setInputType(InputType.TYPE_CLASS_TEXT);
        ll.addView(et);

        final ListView listView = new ListView(ctx);
        ll.addView(listView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ctx, 260)));

        final List<String> labels = new ArrayList<>();
        final List<Stock> results = new ArrayList<>();
        final ArrayAdapter<String> adapter = new ArrayAdapter<>(ctx, android.R.layout.simple_list_item_1, labels);
        listView.setAdapter(adapter);

        final AlertDialog dialog = new AlertDialog.Builder(ctx)
                .setTitle("添加自选股")
                .setView(ll)
                .setNegativeButton("关闭", null)
                .create();

        final Handler handler = new Handler(Looper.getMainLooper());
        final Runnable[] pending = new Runnable[1];
        et.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                final String kw = s.toString().trim();
                if (pending[0] != null) {
                    handler.removeCallbacks(pending[0]);
                }
                if (kw.isEmpty()) {
                    labels.clear();
                    results.clear();
                    adapter.notifyDataSetChanged();
                    return;
                }
                pending[0] = () -> repo.searchStocks(kw, list -> {
                    labels.clear();
                    results.clear();
                    for (Stock st : list) {
                        results.add(st);
                        String code6 = st.code.contains(".") ? st.code.substring(st.code.indexOf('.') + 1) : st.code;
                        labels.add(st.name + "  " + code6);
                    }
                    adapter.notifyDataSetChanged();
                });
                handler.postDelayed(pending[0], 400);
            }
        });

        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (position < results.size()) {
                Stock stock = results.get(position);
                repo.addStock(stock, cb);
                Toast.makeText(ctx, "已添加 " + stock.name, Toast.LENGTH_SHORT).show();
                dialog.dismiss();
            }
        });
        dialog.show();
    }
}
