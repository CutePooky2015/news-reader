package com.newsreader.app;

import android.Manifest;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.newsreader.app.repo.LocationHelper;
import com.newsreader.app.repo.SettingsStore;
import com.newsreader.app.source.RawArticle;
import com.newsreader.app.ui.DetailFragment;
import com.newsreader.app.ui.HomeFragment;
import com.newsreader.app.ui.MineFragment;
import com.newsreader.app.ui.NewsListFragment;

/**
 * 单 Activity 容器：
 * 顶层三个根页面（首页标签 / 推荐 / 我的）隐藏显示切换；详情与子页面以 add 方式压在根页面之上。
 * 底部栏：左「推荐」、中「⭐ 收藏键（仅详情页显示，其余页面留白）」、右「我的」。
 */
public class MainActivity extends AppCompatActivity {
    public interface StarHost {
        boolean isFavorited();

        void onStarClick();
    }

    private static final String TAG_HOME = "root_home";
    private static final String TAG_RECOMMEND = "root_recommend";
    private static final String TAG_MINE = "root_mine";
    private static final String[] ROOTS = {TAG_HOME, TAG_RECOMMEND, TAG_MINE};

    private String rootTag = TAG_HOME;
    private TextView tvNavRecommend;
    private TextView tvNavMine;
    private TextView starButton;
    private StarHost starHost;
    private boolean starFavorited;
    private ActivityResultLauncher<String[]> locationPermLauncher;
    private boolean locating;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        locationPermLauncher = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
            boolean granted = false;
            for (Boolean ok : result.values()) {
                if (ok != null && ok) {
                    granted = true;
                    break;
                }
            }
            if (granted) {
                autoLocate();
            }
        });
        tvNavRecommend = findViewById(R.id.tvNavRecommend);
        tvNavMine = findViewById(R.id.tvNavMine);
        starButton = findViewById(R.id.starButton);

        findViewById(R.id.navRecommend).setOnClickListener(v -> switchRoot(TAG_RECOMMEND));
        findViewById(R.id.navMine).setOnClickListener(v -> switchRoot(TAG_MINE));
        starButton.setOnClickListener(v -> {
            if (starHost != null) {
                starHost.onStarClick();
            }
        });

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                FragmentManager fm = getSupportFragmentManager();
                if (fm.getBackStackEntryCount() > 0) {
                    fm.popBackStack();
                    return;
                }
                if (!TAG_HOME.equals(rootTag)) {
                    switchRoot(TAG_HOME);
                    return;
                }
                showExitConfirm();
            }
        });

        if (savedInstanceState == null) {
            switchRoot(TAG_HOME);
        } else {
            rootTag = savedInstanceState.getString("rootTag", TAG_HOME);
            updateBottomNav();
        }
        initAutoLocate();
    }

    /** 最外层界面返回/侧滑返回时弹出退出确认，而不是直接退出。 */
    private void showExitConfirm() {
        if (isFinishing()) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("退出新闻阅读")
                .setMessage("确定要退出应用吗？")
                .setPositiveButton("退出", (dialog, which) -> finish())
                .setNegativeButton("取消", null)
                .show();
    }

    /** 首次启动自动定位当前城市（开关开启且未询问过权限时申请一次）。 */
    private void initAutoLocate() {
        SettingsStore settings = SettingsStore.get(this);
        if (!settings.isAutoLocate()) {
            return;
        }
        if (LocationHelper.hasPermission(this)) {
            autoLocate();
            return;
        }
        boolean asked = getSharedPreferences("newsreader_loc", MODE_PRIVATE).getBoolean("asked", false);
        if (!asked) {
            getSharedPreferences("newsreader_loc", MODE_PRIVATE).edit().putBoolean("asked", true).apply();
            locationPermLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private void autoLocate() {
        if (locating) {
            return;
        }
        locating = true;
        LocationHelper.locate(this, (province, city, message) -> {
            locating = false;
            if (province != null) {
                SettingsStore.get(this).setRegion(province, city);
            }
        });
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("rootTag", rootTag);
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyAccent();
    }

    /** 从推荐 / 我的 返回首页标签页。 */
    public void goHome() {
        switchRoot(TAG_HOME);
    }

    /** 切换根页面：首页 / 推荐 / 我的。 */
    public void switchRoot(String tag) {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.getBackStackEntryCount() > 0) {
            fm.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
        }
        Fragment target = fm.findFragmentByTag(tag);
        FragmentTransaction tx = fm.beginTransaction();
        for (String t : ROOTS) {
            if (t.equals(tag)) {
                continue;
            }
            Fragment f = fm.findFragmentByTag(t);
            if (f != null && !f.isHidden()) {
                tx.hide(f);
            }
        }
        if (target == null) {
            target = createRoot(tag);
            tx.add(R.id.container, target, tag);
        } else if (target.isHidden()) {
            tx.show(target);
        }
        tx.commitAllowingStateLoss();
        rootTag = tag;
        updateBottomNav();
        starHidden();
    }

    private Fragment createRoot(String tag) {
        if (TAG_RECOMMEND.equals(tag)) {
            return NewsListFragment.newInstance(NewsListFragment.MODE_RECOMMEND, "推荐");
        }
        if (TAG_MINE.equals(tag)) {
            return new MineFragment();
        }
        return new HomeFragment();
    }

    /** 打开详情页 / 子页面（压在根页面之上，可返回）。 */
    public void openFragment(Fragment fragment, String tag) {
        getSupportFragmentManager().beginTransaction()
                .add(R.id.container, fragment, tag)
                .addToBackStack(tag)
                .commit();
    }

    public void openDetail(RawArticle article) {
        openFragment(DetailFragment.newInstance(article), "detail_" + System.currentTimeMillis());
    }

    // ---------------- 底部收藏星 ----------------
    public void attachStar(StarHost host) {
        starHost = host;
        starFavorited = host.isFavorited();
        starButton.setVisibility(View.VISIBLE);
        updateStar();
    }

    public void detachStar(StarHost host) {
        if (starHost == host) {
            starHost = null;
            starHidden();
        }
    }

    public void bindStar(boolean favorited) {
        starFavorited = favorited;
        starButton.setVisibility(View.VISIBLE);
        updateStar();
    }

    private void starHidden() {
        starButton.setVisibility(View.GONE);
    }

    private void updateStar() {
        starButton.setText(starFavorited ? "★" : "☆");
        int color = starFavorited ? ContextCompat.getColor(this, R.color.star_gold)
                : SettingsStore.get(this).getAccentColor();
        starButton.setTextColor(color);
    }

    // ---------------- 主题色 ----------------
    /** 设置页选色后刷新底部栏等处的主题色。 */
    public void switchRootInPlace() {
        updateBottomNav();
    }

    private void updateBottomNav() {
        if (tvNavRecommend == null) {
            return;
        }
        int accent = SettingsStore.get(this).getAccentColor();
        int secondary = ContextCompat.getColor(this, R.color.text_secondary);
        tvNavRecommend.setTextColor(TAG_RECOMMEND.equals(rootTag) ? accent : secondary);
        tvNavMine.setTextColor(TAG_MINE.equals(rootTag) ? accent : secondary);
        applyAccent();
    }

    private void applyAccent() {
        if (tvNavRecommend == null) {
            return;
        }
        int accent = SettingsStore.get(this).getAccentColor();
        int secondary = ContextCompat.getColor(this, R.color.text_secondary);
        tvNavRecommend.setTextColor(TAG_RECOMMEND.equals(rootTag) ? accent : secondary);
        tvNavMine.setTextColor(TAG_MINE.equals(rootTag) ? accent : secondary);
        getWindow().setStatusBarColor(accent);
        // Android 15 起状态栏/导航栏为透明沉浸样式，需按日夜间切换图标深浅
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        WindowInsetsControllerCompat controller = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(!night);
            controller.setAppearanceLightNavigationBars(!night);
        }
        updateStar();
    }
}
