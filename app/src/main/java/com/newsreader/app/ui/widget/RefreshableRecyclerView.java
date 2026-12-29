package com.newsreader.app.ui.widget;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

/** 滑到底部后继续上划即触发刷新的 RecyclerView。 */
public class RefreshableRecyclerView extends RecyclerView {
    public interface OnBottomPullListener {
        void onBottomPull();
    }

    private OnBottomPullListener listener;
    private float lastY;
    private float acc;
    private boolean tracking;
    private long lastTrigger;
    private final float density;

    public RefreshableRecyclerView(@NonNull Context context) {
        this(context, null);
    }

    public RefreshableRecyclerView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
    }

    public void setOnBottomPullListener(OnBottomPullListener listener) {
        this.listener = listener;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                tracking = true;
                acc = 0;
                lastY = e.getY();
                break;
            case MotionEvent.ACTION_MOVE:
                if (tracking) {
                    float y = e.getY();
                    float dy = y - lastY;
                    lastY = y;
                    if (!canScrollVertically(1)) {
                        if (dy < 0) {
                            acc += -dy;
                        } else {
                            acc = 0;
                        }
                        if (acc > 140 * density && listener != null
                                && System.currentTimeMillis() - lastTrigger > 1200) {
                            lastTrigger = System.currentTimeMillis();
                            acc = 0;
                            listener.onBottomPull();
                        }
                    } else {
                        acc = 0;
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                tracking = false;
                acc = 0;
                break;
            default:
                break;
        }
        return super.onTouchEvent(e);
    }
}
