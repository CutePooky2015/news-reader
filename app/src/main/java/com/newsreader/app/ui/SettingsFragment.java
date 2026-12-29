package com.newsreader.app.ui;

import android.Manifest;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

import com.newsreader.app.MainActivity;
import com.newsreader.app.R;
import com.newsreader.app.repo.LocationHelper;
import com.newsreader.app.repo.NewsRepository;
import com.newsreader.app.repo.SettingsStore;
import com.newsreader.app.ui.widget.ColorWheelView;

import java.util.List;

/** 设置：日/夜间模式、字体大小、整体色调（色盘）、地方新闻地区（自动定位/手动）、关键词过滤、清除缓存。 */
public class SettingsFragment extends Fragment {
    private static final float[] SCALES = {0.85f, 0.95f, 1.0f, 1.1f, 1.25f};
    private static final String[] SCALE_LABELS = {"小", "较小", "标准", "较大", "大"};

    private SettingsStore settings;
    private View colorPreview;
    private TextView tvFontValue;
    private TextView tvLocateStatus;
    private Spinner spProvince;
    private Spinner spCity;
    private SwitchCompat switchLocate;
    private ActivityResultLauncher<String[]> locatePermLauncher;
    private boolean locating;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        settings = SettingsStore.get(requireContext());
        final NewsRepository newsRepo = NewsRepository.get(requireContext());
        locatePermLauncher = registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
            boolean granted = false;
            for (Boolean ok : result.values()) {
                if (ok != null && ok) {
                    granted = true;
                    break;
                }
            }
            if (granted) {
                startLocate();
            } else if (isAdded()) {
                settings.setAutoLocate(false);
                if (switchLocate != null) {
                    switchLocate.setChecked(false);
                }
                if (tvLocateStatus != null) {
                    tvLocateStatus.setText("未授予定位权限，请手动选择地区");
                }
            }
        });

        // 夜间模式
        SwitchCompat switchNight = view.findViewById(R.id.switchNight);
        switchNight.setChecked(settings.isNightMode());
        switchNight.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (settings.isNightMode() == isChecked) {
                return;
            }
            settings.setNightMode(isChecked);
            SettingsStore.applyNightMode(isChecked);
        });

        // 字体大小
        tvFontValue = view.findViewById(R.id.tvFontValue);
        SeekBar seekFont = view.findViewById(R.id.seekFont);
        int progress = nearestScale(settings.getFontScale());
        seekFont.setProgress(progress);
        tvFontValue.setText(SCALE_LABELS[progress]);
        seekFont.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int p, boolean fromUser) {
                tvFontValue.setText(SCALE_LABELS[p]);
                if (fromUser) {
                    settings.setFontScale(SCALES[p]);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
            }
        });

        // 整体色调
        colorPreview = view.findViewById(R.id.colorPreview);
        ColorWheelView colorWheel = view.findViewById(R.id.colorWheel);
        int accent = settings.getAccentColor();
        colorWheel.setColor(accent);
        updateColorPreview(accent);
        colorWheel.setOnColorChanged(color -> {
            settings.setAccentColor(color);
            updateColorPreview(color);
            applyAccentToActivity();
        });
        view.findViewById(R.id.btnResetColor).setOnClickListener(v -> {
            int def = SettingsStore.DEFAULT_ACCENT;
            settings.setAccentColor(def);
            colorWheel.setColor(def);
            updateColorPreview(def);
            applyAccentToActivity();
            Toast.makeText(requireContext(), "已恢复默认红色", Toast.LENGTH_SHORT).show();
        });

        // 地方新闻地区
        spProvince = view.findViewById(R.id.spProvince);
        spCity = view.findViewById(R.id.spCity);
        ArrayAdapter<String> provinceAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, SettingsStore.PROVINCES);
        provinceAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spProvince.setAdapter(provinceAdapter);
        spProvince.setSelection(indexOf(SettingsStore.PROVINCES, settings.getProvince()), false);

        bindCitySpinner(spCity, settings.getProvince(), settings.getCity());
        spProvince.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int position, long id) {
                String province = SettingsStore.PROVINCES[position];
                if (province.equals(settings.getProvince())) {
                    return;
                }
                settings.setProvince(province);
                String city = SettingsStore.citiesFor(province)[0];
                settings.setCity(city);
                bindCitySpinner(spCity, province, city);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        spCity.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View v, int position, long id) {
                if (parent.getAdapter() == null || position >= parent.getAdapter().getCount()) {
                    return;
                }
                String city = String.valueOf(parent.getAdapter().getItem(position));
                if (!city.equals(settings.getCity())) {
                    settings.setCity(city);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        // 自动获取定位
        tvLocateStatus = view.findViewById(R.id.tvLocateStatus);
        switchLocate = view.findViewById(R.id.switchLocate);
        switchLocate.setChecked(settings.isAutoLocate());
        updateLocateStatus(null);
        switchLocate.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (settings.isAutoLocate() == isChecked) {
                return;
            }
            settings.setAutoLocate(isChecked);
            if (isChecked) {
                ensurePermissionAndLocate();
            } else {
                updateLocateStatus("已关闭，使用手动选择地区");
            }
        });
        view.findViewById(R.id.btnLocateNow).setOnClickListener(v -> {
            if (!settings.isAutoLocate()) {
                switchLocate.setChecked(true);
            } else {
                ensurePermissionAndLocate();
            }
        });

        // 关键词过滤
        view.findViewById(R.id.rowKeywordFilter).setOnClickListener(v -> {
            if (isAdded()) {
                ((MainActivity) requireActivity()).openFragment(new KeywordFilterFragment(), "keyword_filter");
            }
        });
        updateFilterSummary();

        // 清除缓存
        view.findViewById(R.id.btnClearCache).setOnClickListener(v -> {
            newsRepo.clearAllData();
            Toast.makeText(requireContext(), "已清除新闻缓存", Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        updateFilterSummary();
        updateLocateStatus(null);
    }

    private void updateFilterSummary() {
        if (settings == null || !isAdded()) {
            return;
        }
        TextView tv = getView() == null ? null : getView().findViewById(R.id.tvFilterSummary);
        if (tv == null) {
            return;
        }
        StringBuilder sb = new StringBuilder("已锁定：");
        for (String k : SettingsStore.LOCKED_FILTER_KEYWORDS) {
            if (sb.length() > 4) {
                sb.append("、");
            }
            sb.append(k);
        }
        List<String> custom = settings.getCustomFilterKeywords();
        if (!custom.isEmpty()) {
            sb.append("；自定义 ").append(custom.size()).append(" 个");
        }
        tv.setText(sb.toString());
    }

    private void updateLocateStatus(String override) {
        if (tvLocateStatus == null || settings == null) {
            return;
        }
        if (override != null) {
            tvLocateStatus.setText(override);
            return;
        }
        String region = "当前地区：" + settings.getProvince() + "·" + settings.getCity();
        tvLocateStatus.setText(settings.isAutoLocate() ? "自动定位已开启，" + region : "自动定位已关闭，" + region);
    }

    private void ensurePermissionAndLocate() {
        if (LocationHelper.hasPermission(requireContext())) {
            startLocate();
        } else {
            locatePermLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private void startLocate() {
        if (locating) {
            return;
        }
        locating = true;
        if (tvLocateStatus != null) {
            tvLocateStatus.setText("正在定位...");
        }
        LocationHelper.locate(requireContext(), (province, city, message) -> {
            locating = false;
            if (!isAdded()) {
                return;
            }
            if (province != null) {
                settings.setRegion(province, city);
                String finalProvince = settings.getProvince();
                String finalCity = settings.getCity();
                spProvince.setSelection(indexOf(SettingsStore.PROVINCES, finalProvince), false);
                bindCitySpinner(spCity, finalProvince, finalCity);
                spCity.setSelection(indexOf(SettingsStore.citiesFor(finalProvince), finalCity), false);
                updateLocateStatus("已定位：" + finalProvince + "·" + finalCity);
                Toast.makeText(requireContext(), "已自动定位到 " + finalProvince + "·" + finalCity,
                        Toast.LENGTH_SHORT).show();
            } else {
                updateLocateStatus(message == null ? "定位失败，请手动选择" : message);
                Toast.makeText(requireContext(), message == null ? "定位失败" : message,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void bindCitySpinner(Spinner spCity, String province, String selectedCity) {
        String[] cities = SettingsStore.citiesFor(province);
        ArrayAdapter<String> cityAdapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, cities);
        cityAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spCity.setAdapter(cityAdapter);
        spCity.setSelection(indexOf(cities, selectedCity), false);
    }

    private void updateColorPreview(int color) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.OVAL);
        gd.setColor(color);
        colorPreview.setBackground(gd);
    }

    private void applyAccentToActivity() {
        if (getActivity() instanceof MainActivity) {
            MainActivity act = (MainActivity) getActivity();
            // 触发底部栏及当前页重新着色
            act.switchRootInPlace();
        }
    }

    private static int nearestScale(float scale) {
        int best = 2;
        float diff = Float.MAX_VALUE;
        for (int i = 0; i < SCALES.length; i++) {
            float d = Math.abs(SCALES[i] - scale);
            if (d < diff) {
                diff = d;
                best = i;
            }
        }
        return best;
    }

    private static int indexOf(String[] arr, String value) {
        for (int i = 0; i < arr.length; i++) {
            if (arr[i].equals(value)) {
                return i;
            }
        }
        return 0;
    }
}
