package com.newsreader.app.ui;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.MediaController;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.newsreader.app.R;
import com.newsreader.app.data.entity.FeedArticle;
import com.newsreader.app.repo.SettingsStore;
import com.newsreader.app.util.AppExecutors;
import com.newsreader.app.util.HttpUtil;

import org.json.JSONObject;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 视频播放页：优先解析直链（凤凰 mp4 / 央视 m3u8）用系统 VideoView 播放，
 * 解析不到（如网易视频页）时降级为 WebView 打开原网页播放。
 */
public class VideoDetailFragment extends Fragment {
    private static final String ARG_TITLE = "title";
    private static final String ARG_URL = "url";
    private static final String ARG_SOURCE = "source";

    private String title;
    private String url;
    private String source;

    private VideoView videoView;
    private WebView webView;
    private View progress;
    private TextView tvError;
    private View fullscreenContainer;
    private WebChromeClient.CustomViewCallback fullscreenCallback;
    private OnBackPressedCallback fullscreenBackCallback;

    public static VideoDetailFragment newInstance(FeedArticle a) {
        VideoDetailFragment f = new VideoDetailFragment();
        Bundle b = new Bundle();
        b.putString(ARG_TITLE, a.title);
        b.putString(ARG_URL, a.url);
        b.putString(ARG_SOURCE, a.source);
        f.setArguments(b);
        return f;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            title = getArguments().getString(ARG_TITLE, "");
            url = getArguments().getString(ARG_URL, "");
            source = getArguments().getString(ARG_SOURCE, "");
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_video_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        videoView = view.findViewById(R.id.videoView);
        webView = view.findViewById(R.id.webVideo);
        progress = view.findViewById(R.id.videoProgress);
        tvError = view.findViewById(R.id.tvVideoError);
        fullscreenContainer = view.findViewById(R.id.fullscreenContainer);
        TextView tvTitle = view.findViewById(R.id.tvVideoTitle);
        tvTitle.setText(title);
        TextView tvSource = view.findViewById(R.id.tvVideoSource);
        tvSource.setText(source);
        view.findViewById(R.id.tvVideoBack).setOnClickListener(v ->
                requireActivity().getOnBackPressedDispatcher().onBackPressed());
        tvTitle.setOnLongClickListener(v -> {
            PopupMenu menu = new PopupMenu(requireContext(), v);
            menu.getMenu().add("刷新");
            menu.setOnMenuItemClickListener(item -> {
                loadVideo();
                Toast.makeText(requireContext(), "正在刷新…", Toast.LENGTH_SHORT).show();
                return true;
            });
            menu.show();
            return true;
        });
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        ws.setUserAgentString(HttpUtil.UA_MOBILE);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String u) {
                if (isAdded()) {
                    progress.setVisibility(View.GONE);
                }
            }
        });
        // 支持网页播放器点击全屏：接管 WebChromeClient 的自定义 View 回调
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View customView, CustomViewCallback callback) {
                if (fullscreenCallback != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                fullscreenCallback = callback;
                if (customView.getParent() instanceof ViewGroup) {
                    ((ViewGroup) customView.getParent()).removeView(customView);
                }
                ViewGroup container = (ViewGroup) fullscreenContainer;
                container.removeAllViews();
                container.addView(customView, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                fullscreenContainer.setVisibility(View.VISIBLE);
                webView.setVisibility(View.GONE);
                videoView.setVisibility(View.GONE);
                if (fullscreenBackCallback != null) {
                    fullscreenBackCallback.setEnabled(true);
                }
            }

            @Override
            public void onHideCustomView() {
                exitFullscreen();
            }
        });
        fullscreenBackCallback = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                exitFullscreen();
            }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), fullscreenBackCallback);
        loadVideo();
    }

    /** 退出网页视频全屏，还原 WebView 页面。 */
    private void exitFullscreen() {
        if (fullscreenCallback == null || fullscreenContainer == null) {
            return;
        }
        WebChromeClient.CustomViewCallback cb = fullscreenCallback;
        fullscreenCallback = null;
        ((ViewGroup) fullscreenContainer).removeAllViews();
        fullscreenContainer.setVisibility(View.GONE);
        if (webView != null) {
            webView.setVisibility(View.VISIBLE);
        }
        if (fullscreenBackCallback != null) {
            fullscreenBackCallback.setEnabled(false);
        }
        cb.onCustomViewHidden();
    }

    @Override
    public void onDestroyView() {
        exitFullscreen();
        super.onDestroyView();
        try {
            if (videoView != null) {
                videoView.stopPlayback();
            }
        } catch (Exception ignored) {
        }
        if (webView != null) {
            webView.destroy();
            webView = null;
        }
    }

    private void loadVideo() {
        progress.setVisibility(View.VISIBLE);
        tvError.setVisibility(View.GONE);
        webView.setVisibility(View.GONE);
        videoView.setVisibility(View.VISIBLE);
        AppExecutors.io(() -> {
            final String stream = resolveStream(url);
            AppExecutors.main(() -> {
                if (!isAdded()) {
                    return;
                }
                if (stream != null && !stream.isEmpty()) {
                    playDirect(stream);
                } else {
                    openWeb();
                }
            });
        });
    }

    private void playDirect(String stream) {
        try {
            MediaController controller = new MediaController(requireContext());
            controller.setAnchorView(videoView);
            videoView.setMediaController(controller);
            videoView.setOnPreparedListener(mp -> {
                if (isAdded()) {
                    progress.setVisibility(View.GONE);
                    mp.start();
                }
            });
            videoView.setOnErrorListener((mp, what, extra) -> {
                openWeb();
                return true;
            });
            videoView.setVideoPath(stream);
            videoView.requestFocus();
            videoView.start();
        } catch (Exception e) {
            openWeb();
        }
    }

    private void openWeb() {
        if (!isAdded()) {
            return;
        }
        try {
            videoView.stopPlayback();
        } catch (Exception ignored) {
        }
        videoView.setVisibility(View.GONE);
        webView.setVisibility(View.VISIBLE);
        progress.setVisibility(View.VISIBLE);
        webView.loadUrl(url);
    }

    /** 解析可直接播放的流地址：凤凰 = mp4；央视 = cntv 接口返回的 m3u8；其它返回 null 走 WebView。 */
    private static String resolveStream(String pageUrl) {
        if (pageUrl == null || pageUrl.isEmpty()) {
            return null;
        }
        String lower = pageUrl.toLowerCase();
        try {
            if (lower.contains("ifeng.com")) {
                String html = HttpUtil.get(pageUrl, HttpUtil.UA_PC);
                // 主页面的视频地址在 allData.docData.videoPlayUrl 中；页面其它位置还混有广告/推荐视频，不能取第一个
                String main = extractIfengMainVideo(html);
                if (main != null) {
                    return main;
                }
                // 兜底：docData 在页面靠后位置，取最后一个非空的 videoPlayUrl
                Matcher m = Pattern.compile("\"videoPlayUrl\"\\s*:\\s*\"(https?:[^\"]+?\\.mp4[^\"]*)\"").matcher(html);
                String last = null;
                while (m.find()) {
                    last = m.group(1).replace("\\/", "/");
                }
                if (last != null) {
                    return last;
                }
            } else if (lower.contains("cctv.com")) {
                String html = HttpUtil.get(pageUrl, HttpUtil.UA_PC);
                Matcher m = Pattern.compile("var\\s+guid\\s*=\\s*\"([0-9a-zA-Z]{16,})\"").matcher(html);
                if (m.find()) {
                    String api = "https://vdn.apps.cntv.cn/api/getHttpVideoInfo.do?pid=" + m.group(1);
                    String raw = HttpUtil.get(api, HttpUtil.UA_PC);
                    JSONObject root = new JSONObject(raw);
                    String hls = root.optString("hls_url");
                    if (hls != null && !hls.isEmpty()) {
                        return hls;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    /** 从凤凰视频页的 `var allData = {...}` 中解析 docData.videoPlayUrl（主视频），失败返回 null。 */
    private static String extractIfengMainVideo(String html) {
        try {
            int idx = html.indexOf("var allData");
            if (idx < 0) {
                idx = html.indexOf("allData");
            }
            if (idx < 0) {
                return null;
            }
            int start = html.indexOf('{', idx);
            if (start < 0) {
                return null;
            }
            int depth = 0;
            boolean inStr = false;
            boolean esc = false;
            int end = -1;
            for (int i = start; i < html.length(); i++) {
                char ch = html.charAt(i);
                if (inStr) {
                    if (esc) {
                        esc = false;
                    } else if (ch == '\\') {
                        esc = true;
                    } else if (ch == '"') {
                        inStr = false;
                    }
                } else if (ch == '"') {
                    inStr = true;
                } else if (ch == '{') {
                    depth++;
                } else if (ch == '}') {
                    depth--;
                    if (depth == 0) {
                        end = i;
                        break;
                    }
                }
            }
            if (end <= start) {
                return null;
            }
            JSONObject all = new JSONObject(html.substring(start, end + 1));
            JSONObject doc = all.optJSONObject("docData");
            if (doc == null) {
                return null;
            }
            String u = doc.optString("videoPlayUrl", "").replace("\\/", "/");
            if (u.startsWith("http")) {
                return u;
            }
        } catch (Exception ignored) {
        }
        return null;
    }
}
