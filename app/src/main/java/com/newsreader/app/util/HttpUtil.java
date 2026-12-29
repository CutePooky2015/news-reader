package com.newsreader.app.util;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/** 统一网络访问，带 UA、超时与 GBK/UTF-8 自动解码。 */
public final class HttpUtil {
    public static final String UA_PC = "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";
    public static final String UA_MOBILE = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1";

    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build();

    private HttpUtil() {
    }

    public static String get(String url) throws IOException {
        return get(url, UA_PC, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
    }

    public static String get(String url, String ua) throws IOException {
        return get(url, ua, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8");
    }

    public static String getJson(String url) throws IOException {
        return get(url, UA_PC, "application/json,text/plain,*/*");
    }

    private static String get(String url, String ua, String accept) throws IOException {
        Request request = new Request.Builder()
                .url(url)
                .header("User-Agent", ua)
                .header("Accept", accept)
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.6")
                .build();
        try (Response resp = CLIENT.newCall(request).execute()) {
            if (!resp.isSuccessful()) {
                throw new IOException("HTTP " + resp.code() + " for " + url);
            }
            ResponseBody body = resp.body();
            if (body == null) {
                throw new IOException("empty body for " + url);
            }
            return decode(body.bytes(), resp.header("Content-Type", ""));
        }
    }

    public static String decode(byte[] bytes, String contentType) {
        String lower = contentType == null ? "" : contentType.toLowerCase();
        Charset cs = StandardCharsets.UTF_8;
        if (lower.contains("gbk") || lower.contains("gb2312") || lower.contains("gb18030")) {
            cs = Charset.forName("GBK");
        }
        String text = new String(bytes, cs);
        if (cs == StandardCharsets.UTF_8) {
            int bad = 0;
            for (int i = 0; i < Math.min(text.length(), 4000); i++) {
                if (text.charAt(i) == '\uFFFD') {
                    bad++;
                }
            }
            if (bad > 3) {
                text = new String(bytes, Charset.forName("GBK"));
            }
        }
        return text;
    }
}
