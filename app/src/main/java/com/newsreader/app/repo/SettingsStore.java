package com.newsreader.app.repo;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;

import androidx.appcompat.app.AppCompatDelegate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 设置项：夜间模式、字体大小、整体色调、地方新闻地区。 */
public class SettingsStore {
    private static final String PREFS = "newsreader_settings";
    private static volatile SettingsStore instance;
    private final SharedPreferences sp;

    public static final int DEFAULT_ACCENT = Color.parseColor("#F85959");

    public static final String[] PROVINCES = {"广东", "浙江", "上海", "北京", "江苏", "四川", "重庆", "湖北"};

    private static final Map<String, String[]> CITIES = new LinkedHashMap<>();

    static {
        CITIES.put("广东", new String[]{"广州", "深圳"});
        CITIES.put("浙江", new String[]{"杭州"});
        CITIES.put("上海", new String[]{"上海"});
        CITIES.put("北京", new String[]{"北京"});
        CITIES.put("江苏", new String[]{"南京"});
        CITIES.put("四川", new String[]{"成都"});
        CITIES.put("重庆", new String[]{"重庆"});
        CITIES.put("湖北", new String[]{"武汉"});
    }

    private SettingsStore(Context context) {
        sp = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static SettingsStore get(Context context) {
        if (instance == null) {
            synchronized (SettingsStore.class) {
                if (instance == null) {
                    instance = new SettingsStore(context);
                }
            }
        }
        return instance;
    }

    public boolean isNightMode() {
        return sp.getBoolean("night_mode", false);
    }

    public void setNightMode(boolean night) {
        sp.edit().putBoolean("night_mode", night).apply();
    }

    public float getFontScale() {
        return sp.getFloat("font_scale", 1.0f);
    }

    public void setFontScale(float scale) {
        sp.edit().putFloat("font_scale", scale).apply();
    }

    public int getAccentColor() {
        return sp.getInt("accent_color", DEFAULT_ACCENT);
    }

    public void setAccentColor(int color) {
        sp.edit().putInt("accent_color", color).apply();
    }

    public String getProvince() {
        String p = sp.getString("province", "广东");
        boolean exists = false;
        for (String item : PROVINCES) {
            if (item.equals(p)) {
                exists = true;
                break;
            }
        }
        return exists ? p : PROVINCES[0];
    }

    public void setProvince(String province) {
        sp.edit().putString("province", province).apply();
    }

    public static String[] citiesFor(String province) {
        String[] cities = CITIES.get(province);
        return cities != null ? cities : new String[]{"城市"};
    }

    public String getCity() {
        String province = getProvince();
        String city = sp.getString("city", citiesFor(province)[0]);
        for (String c : citiesFor(province)) {
            if (c.equals(city)) {
                return city;
            }
        }
        return citiesFor(province)[0];
    }

    public void setCity(String city) {
        sp.edit().putString("city", city).apply();
    }

    public boolean isAutoLocate() {
        return sp.getBoolean("auto_locate", true);
    }

    public void setAutoLocate(boolean auto) {
        sp.edit().putBoolean("auto_locate", auto).apply();
    }

    /** 定位成功后一次性写入省/市。 */
    public void setRegion(String province, String city) {
        if (province == null) {
            return;
        }
        String c = normalizeCity(province, city);
        sp.edit().putString("province", province).putString("city", c).apply();
    }

    /** 把定位返回的行政区名（如“广东省”“北京市”）归一化为内置省份，不在内置列表则返回 null。 */
    public static String normalizeProvince(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        for (String p : PROVINCES) {
            if (s.startsWith(p)) {
                return p;
            }
        }
        return null;
    }

    /** 把定位返回的城市名归一化为该省可选城市，匹配不到时退回该省第一个城市。 */
    public static String normalizeCity(String province, String raw) {
        String[] cities = citiesFor(province);
        if (raw != null) {
            String s = raw.trim();
            for (String c : cities) {
                if (s.startsWith(c)) {
                    return c;
                }
            }
        }
        return cities[0];
    }

    /** 应用日/夜间模式。 */
    public static void applyNightMode(boolean night) {
        AppCompatDelegate.setDefaultNightMode(night
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_NO);
    }

    // ---------------- 关键词过滤器 ----------------
    /** 强制锁定、不可删除的过滤关键词。 */
    public static final String[] LOCKED_FILTER_KEYWORDS = {"马拉松", "鸿蒙智行"};
    public static final int MAX_FILTER_KEYWORDS = 100;

    public static boolean isLockedFilterKeyword(String keyword) {
        if (keyword == null) {
            return false;
        }
        for (String k : LOCKED_FILTER_KEYWORDS) {
            if (k.equals(keyword.trim())) {
                return true;
            }
        }
        return false;
    }

    private List<String> readCustomFilterKeywords() {
        List<String> out = new ArrayList<>();
        String raw = sp.getString("filter_keywords", "");
        if (raw == null || raw.isEmpty()) {
            return out;
        }
        for (String s : raw.split("\n")) {
            String k = s.trim();
            if (!k.isEmpty() && !isLockedFilterKeyword(k) && !out.contains(k)) {
                out.add(k);
            }
        }
        return out;
    }

    private void writeCustomFilterKeywords(List<String> list) {
        StringBuilder sb = new StringBuilder();
        for (String k : list) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(k);
        }
        sp.edit().putString("filter_keywords", sb.toString()).apply();
    }

    /** 用户自定义的过滤关键词（不含锁定的 2 个）。 */
    public List<String> getCustomFilterKeywords() {
        return readCustomFilterKeywords();
    }

    /** 全部生效的过滤关键词：锁定的马拉松、鸿蒙智行在前，随后是自定义关键词。 */
    public List<String> getFilterKeywords() {
        List<String> out = new ArrayList<>();
        for (String k : LOCKED_FILTER_KEYWORDS) {
            out.add(k);
        }
        out.addAll(readCustomFilterKeywords());
        return out;
    }

    /** 添加自定义过滤关键词；总数（含锁定项）不超过 100，空/重复/超限返回 false。 */
    public boolean addFilterKeyword(String keyword) {
        if (keyword == null) {
            return false;
        }
        String k = keyword.trim();
        if (k.isEmpty() || k.length() > 20) {
            return false;
        }
        List<String> custom = readCustomFilterKeywords();
        int total = LOCKED_FILTER_KEYWORDS.length + custom.size();
        if (total >= MAX_FILTER_KEYWORDS) {
            return false;
        }
        if (isLockedFilterKeyword(k) || custom.contains(k)) {
            return false;
        }
        custom.add(k);
        writeCustomFilterKeywords(custom);
        return true;
    }

    /** 删除自定义过滤关键词；锁定关键词不可删除，返回 false。 */
    public boolean removeFilterKeyword(String keyword) {
        if (keyword == null || isLockedFilterKeyword(keyword)) {
            return false;
        }
        List<String> custom = readCustomFilterKeywords();
        boolean removed = custom.remove(keyword.trim());
        if (removed) {
            writeCustomFilterKeywords(custom);
        }
        return removed;
    }

    // ---------------- 首页板块顺序 ----------------
    public String getTabOrder() {
        return sp.getString("tab_order", "");
    }

    public void setTabOrder(String joinedKeys) {
        sp.edit().putString("tab_order", joinedKeys == null ? "" : joinedKeys).apply();
    }
}
