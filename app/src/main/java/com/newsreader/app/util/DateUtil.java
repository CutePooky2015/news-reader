package com.newsreader.app.util;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** 日期解析与展示工具。 */
public final class DateUtil {
    private DateUtil() {
    }

    /** 兼容多种常见时间格式，解析失败返回 0。 */
    public static long parse(String raw) {
        if (raw == null) {
            return 0;
        }
        String s = raw.trim();
        if (s.isEmpty()) {
            return 0;
        }
        if (s.matches("\\d{10}")) {
            return Long.parseLong(s) * 1000L;
        }
        if (s.matches("\\d{13}")) {
            return Long.parseLong(s);
        }
        String[] patterns = {
                "yyyy-MM-dd HH:mm:ss",
                "yyyy-MM-dd HH:mm",
                "yyyy-MM-dd",
                "yyyy/MM/dd HH:mm:ss",
                "yyyy/MM/dd HH:mm",
                "yyyy/MM/dd",
                "yyyy-MM-dd'T'HH:mm:ssXXX",
                "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                "yyyy-MM-dd'T'HH:mm:ss",
                "yyyyMMddHHmmss",
                "yyyyMMdd"
        };
        for (String p : patterns) {
            try {
                SimpleDateFormat f = new SimpleDateFormat(p, Locale.CHINA);
                Date d = f.parse(s);
                if (d != null) {
                    return d.getTime();
                }
            } catch (Exception ignored) {
            }
        }
        return 0;
    }

    public static long startOfDay(long time) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(time);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public static String dayKey(long time) {
        return new SimpleDateFormat("yyyyMMdd", Locale.CHINA).format(new Date(time));
    }

    /** 列表里的日期分组标题：今天 / 昨天 / MM月dd日 周X。 */
    public static String dateHeader(long time) {
        long today = startOfDay(System.currentTimeMillis());
        long day = startOfDay(time);
        long diff = Math.round((today - day) / 86400000.0);
        if (diff == 0) {
            return "今天";
        }
        if (diff == 1) {
            return "昨天";
        }
        String[] week = {"周日", "周一", "周二", "周三", "周四", "周五", "周六"};
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(time);
        String base = new SimpleDateFormat("MM月dd日", Locale.CHINA).format(new Date(time));
        return base + " " + week[c.get(Calendar.DAY_OF_WEEK) - 1];
    }

    public static String shortTime(long time) {
        if (time <= 0) {
            return "";
        }
        long now = System.currentTimeMillis();
        long delta = now - time;
        if (delta >= 0 && delta < 60 * 1000) {
            return "刚刚";
        }
        if (delta >= 0 && delta < 3600 * 1000) {
            return (delta / 60000) + "分钟前";
        }
        long today = startOfDay(now);
        if (time >= today) {
            return new SimpleDateFormat("HH:mm", Locale.CHINA).format(new Date(time));
        }
        if (time >= today - 86400000L) {
            return "昨天 " + new SimpleDateFormat("HH:mm", Locale.CHINA).format(new Date(time));
        }
        return new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(time));
    }

    public static String clock(long time) {
        return new SimpleDateFormat("HH:mm", Locale.CHINA).format(new Date(time));
    }
}
