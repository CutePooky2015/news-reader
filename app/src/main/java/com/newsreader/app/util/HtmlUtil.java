package com.newsreader.app.util;

/** 简单文本工具。 */
public final class HtmlUtil {
    private HtmlUtil() {
    }

    public static String escape(String s) {
        if (s == null) {
            return "";
        }
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    /** 归一化标题用于去重：去空白、标点。 */
    public static String normalizeTitle(String s) {
        if (s == null) {
            return "";
        }
        return s.replaceAll("[\\s\\p{Punct}，。！？、；“”‘’（）《》【】…—\\-]", "");
    }
}
