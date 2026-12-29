package com.newsreader.app.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.newsreader.app.MainActivity;
import com.newsreader.app.R;

/** 我的：浏览历史 / 收藏 / 阅读列表 / 设置。 */
public class MineFragment extends Fragment {
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_mine, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        MainActivity act = (MainActivity) requireActivity();
        view.findViewById(R.id.tvBackHome).setOnClickListener(v -> act.goHome());
        view.findViewById(R.id.rowHistory).setOnClickListener(v ->
                act.openFragment(SimpleListFragment.newInstance(SimpleListFragment.TYPE_HISTORY), "history"));
        view.findViewById(R.id.rowFavorites).setOnClickListener(v ->
                act.openFragment(SimpleListFragment.newInstance(SimpleListFragment.TYPE_FAVORITE), "favorites"));
        view.findViewById(R.id.rowReadingList).setOnClickListener(v ->
                act.openFragment(SimpleListFragment.newInstance(SimpleListFragment.TYPE_READING), "reading"));
        view.findViewById(R.id.rowSettings).setOnClickListener(v ->
                act.openFragment(new SettingsFragment(), "settings"));
        TextView tvVersion = view.findViewById(R.id.tvMineVersion);
        tvVersion.setText("版本号：" + versionName());
    }

    private String versionName() {
        try {
            return requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1.2";
        }
    }
}
