package com.newsreader.app.ui.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/** HSV 色盘：点击/拖动选色。 */
public class ColorWheelView extends View {
    public interface OnColorChanged {
        void onColorChanged(int color);
    }

    private Bitmap wheel;
    private final Paint bitmapPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float cx;
    private float cy;
    private float radius;
    private float hue;
    private float sat;
    private OnColorChanged listener;

    public ColorWheelView(@NonNull Context context) {
        this(context, null);
    }

    public ColorWheelView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(3f);
        ringPaint.setColor(Color.WHITE);
    }

    public void setOnColorChanged(OnColorChanged listener) {
        this.listener = listener;
    }

    public void setColor(int color) {
        float[] hsv = new float[3];
        Color.colorToHSV(color, hsv);
        hue = hsv[0];
        sat = hsv[1];
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        cx = w / 2f;
        cy = h / 2f;
        radius = Math.min(w, h) / 2f - 4f;
        buildWheel();
    }

    private void buildWheel() {
        int size = (int) (radius * 2);
        if (size <= 0) {
            return;
        }
        wheel = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        int[] pixels = new int[size * size];
        float r = radius;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = x - r;
                float dy = y - r;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                if (dist > r) {
                    pixels[y * size + x] = 0;
                    continue;
                }
                float s = dist / r;
                float h = (float) Math.toDegrees(Math.atan2(dy, dx));
                if (h < 0) {
                    h += 360;
                }
                pixels[y * size + x] = Color.HSVToColor(new float[]{h, s, 1f});
            }
        }
        wheel.setPixels(pixels, 0, size, 0, 0, size, size);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (wheel != null) {
            canvas.drawBitmap(wheel, cx - radius, cy - radius, bitmapPaint);
        }
        double rad = Math.toRadians(hue);
        float px = cx + (float) Math.cos(rad) * sat * radius;
        float py = cy + (float) Math.sin(rad) * sat * radius;
        canvas.drawCircle(px, py, 12f, ringPaint);
        ringPaint.setColor(Color.BLACK);
        ringPaint.setStrokeWidth(1.5f);
        canvas.drawCircle(px, py, 12f, ringPaint);
        ringPaint.setColor(Color.WHITE);
        ringPaint.setStrokeWidth(3f);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_MOVE: {
                float dx = event.getX() - cx;
                float dy = event.getY() - cy;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                float h = (float) Math.toDegrees(Math.atan2(dy, dx));
                if (h < 0) {
                    h += 360;
                }
                float s = Math.min(1f, dist / Math.max(1f, radius));
                if (s < 0.06f) {
                    s = 0.06f;
                }
                hue = h;
                sat = s;
                invalidate();
                if (listener != null) {
                    listener.onColorChanged(Color.HSVToColor(new float[]{hue, sat, 1f}));
                }
                return true;
            }
            default:
                break;
        }
        return super.onTouchEvent(event);
    }
}
