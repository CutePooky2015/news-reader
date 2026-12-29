package com.newsreader.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.newsreader.app.R;
import com.newsreader.app.data.AppDatabase;
import com.newsreader.app.data.entity.HiddenRule;
import com.newsreader.app.repo.NewsRepository;
import com.newsreader.app.repo.SettingsStore;

import java.util.ArrayList;
import java.util.List;

/**
 * 关键词过滤管理：马拉松、鸿蒙智行强制锁定不可删除；用户可自定义添加（总计上限 100 个）；
 * 同时可管理长按新闻「不显示此类新闻」生成的屏蔽关键词。
 */
public class KeywordFilterFragment extends Fragment {
    private SettingsStore settings;
    private NewsRepository newsRepo;
    private LinearLayout lockedContainer;
    private LinearLayout customContainer;
    private LinearLayout hiddenContainer;
    private TextView tvCount;
    private EditText etKeyword;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_keyword_filter, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        settings = SettingsStore.get(requireContext());
        newsRepo = NewsRepository.get(requireContext());
        lockedContainer = view.findViewById(R.id.lockedContainer);
        customContainer = view.findViewById(R.id.customContainer);
        hiddenContainer = view.findViewById(R.id.hiddenContainer);
        tvCount = view.findViewById(R.id.tvCount);
        etKeyword = view.findViewById(R.id.etKeyword);
        view.findViewById(R.id.tvBack).setOnClickListener(v ->
                requireActivity().getOnBackPressedDispatcher().onBackPressed());
        view.findViewById(R.id.btnAddKeyword).setOnClickListener(v -> addKeyword());
        render();
    }

    private void addKeyword() {
        String k = etKeyword.getText().toString().trim();
        if (k.isEmpty()) {
            Toast.makeText(requireContext(), "请输入关键词", Toast.LENGTH_SHORT).show();
            return;
        }
        if (SettingsStore.isLockedFilterKeyword(k)) {
            Toast.makeText(requireContext(), "该关键词已强制锁定", Toast.LENGTH_SHORT).show();
            return;
        }
        if (settings.getCustomFilterKeywords().contains(k)) {
            Toast.makeText(requireContext(), "关键词已存在", Toast.LENGTH_SHORT).show();
            return;
        }
        if (settings.addFilterKeyword(k)) {
            etKeyword.setText("");
            newsRepo.clearMemoryCache();
            Toast.makeText(requireContext(), "已添加过滤关键词：" + k, Toast.LENGTH_SHORT).show();
            render();
        } else {
            Toast.makeText(requireContext(), "已达到上限（总数 100 个）或关键词不合法", Toast.LENGTH_SHORT).show();
        }
    }

    private void render() {
        if (!isAdded()) {
            return;
        }
        lockedContainer.removeAllViews();
        for (String k : SettingsStore.LOCKED_FILTER_KEYWORDS) {
            addRow(lockedContainer, k, "已锁定", false, null);
        }
        customContainer.removeAllViews();
        List<String> custom = settings.getCustomFilterKeywords();
        for (final String k : custom) {
            addRow(customContainer, k, "删除", true, () -> {
                if (settings.removeFilterKeyword(k)) {
                    newsRepo.clearMemoryCache();
                    Toast.makeText(requireContext(), "已移除：" + k, Toast.LENGTH_SHORT).show();
                    render();
                }
            });
        }
        tvCount.setText("自定义 " + custom.size() + " 个 / 总上限 " + SettingsStore.MAX_FILTER_KEYWORDS
                + " 个（含锁定 " + SettingsStore.LOCKED_FILTER_KEYWORDS.length + " 个）");

        hiddenContainer.removeAllViews();
        final android.content.Context app = requireContext().getApplicationContext();
        com.newsreader.app.util.AppExecutors.io(() -> {
            final List<String> hiddenKeywords = new ArrayList<>();
            for (HiddenRule r : AppDatabase.get(app).hiddenRuleDao().all()) {
                if ("KEYWORD".equals(r.type) && r.value != null && !r.value.trim().isEmpty()) {
                    hiddenKeywords.add(r.value.trim());
                }
            }
            com.newsreader.app.util.AppExecutors.main(() -> {
                if (!isAdded() || hiddenContainer == null) {
                    return;
                }
                hiddenContainer.removeAllViews();
                if (hiddenKeywords.isEmpty()) {
                    addRow(hiddenContainer, "暂无（长按新闻标题选择「不显示此类新闻」可生成）", "", false, null);
                } else {
                    for (final String k : hiddenKeywords) {
                        addRow(hiddenContainer, k, "恢复显示", true, () -> {
                            newsRepo.removeHiddenRule("KEYWORD", k);
                            Toast.makeText(requireContext(), "已恢复显示：" + k, Toast.LENGTH_SHORT).show();
                            render();
                        });
                    }
                }
            });
        });
    }

    private void addRow(LinearLayout container, String text, String actionText, boolean enabled, Runnable action) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        int padH = dp(16);
        row.setPadding(padH, dp(11), padH, dp(11));

        TextView tv = new TextView(requireContext());
        tv.setText(text);
        tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.text_title));
        tv.setTextSize(15);
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (actionText != null && !actionText.isEmpty()) {
            TextView btn = new TextView(requireContext());
            btn.setText(actionText);
            btn.setTextSize(13);
            btn.setTextColor(enabled
                    ? ContextCompat.getColor(requireContext(), R.color.primary)
                    : ContextCompat.getColor(requireContext(), R.color.text_secondary));
            if (enabled) {
                btn.setClickable(true);
                btn.setFocusable(true);
                btn.setPadding(dp(10), dp(4), 0, dp(4));
                btn.setOnClickListener(v -> action.run());
            }
            row.addView(btn);
        }
        container.addView(row);

        View divider = new View(requireContext());
        divider.setBackgroundColor(ContextCompat.getColor(requireContext(), R.color.divider));
        container.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(0.5f))));
    }

    private int dp(float v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }
}
