package com.newsreader.app.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.newsreader.app.repo.StockRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** K线图：红涨绿跌蜡烛 + MA5/MA10/MA20 均线 + 成交量。 */
public class KLineView extends View {
    private final List<StockRepository.Candle> all = new ArrayList<>();
    private final Paint upPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint downPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wickUpPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wickDownPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ma5Paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ma10Paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ma20Paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private static final int SHOW = 40;

    public KLineView(@NonNull Context context) {
        this(context, null);
    }

    public KLineView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        int red = Color.parseColor("#E53935");
        int green = Color.parseColor("#1B9E5A");
        upPaint.setColor(red);
        upPaint.setStyle(Paint.Style.FILL);
        downPaint.setColor(green);
        downPaint.setStyle(Paint.Style.FILL);
        wickUpPaint.setColor(red);
        wickUpPaint.setStrokeWidth(dp(1));
        wickDownPaint.setColor(green);
        wickDownPaint.setStrokeWidth(dp(1));
        ma5Paint.setColor(Color.parseColor("#F5A623"));
        ma10Paint.setColor(Color.parseColor("#3A7AFE"));
        ma20Paint.setColor(Color.parseColor("#B44DFF"));
        for (Paint p : new Paint[]{ma5Paint, ma10Paint, ma20Paint}) {
            p.setStrokeWidth(dp(1.1f));
            p.setStyle(Paint.Style.STROKE);
        }
        gridPaint.setColor(Color.parseColor("#22888888"));
        gridPaint.setStrokeWidth(dp(0.6f));
        textPaint.setColor(Color.parseColor("#888888"));
        textPaint.setTextSize(sp(10));
    }

    public void setData(List<StockRepository.Candle> list) {
        all.clear();
        if (list != null) {
            all.addAll(list);
        }
        invalidate();
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        if (all.isEmpty()) {
            String hint = "暂无K线数据";
            canvas.drawText(hint, (w - textPaint.measureText(hint)) / 2f, h / 2f, textPaint);
            return;
        }
        int start = Math.max(0, all.size() - SHOW);
        List<StockRepository.Candle> data = all.subList(start, all.size());
        int n = data.size();

        float left = dp(6);
        float right = w - dp(50);
        float top = dp(8);
        float bottom = h - dp(6);
        float chartH = (bottom - top) * 0.74f;
        float volTop = top + chartH + dp(8);
        float volBottom = bottom;

        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;
        long maxVol = 1;
        for (StockRepository.Candle c : data) {
            min = Math.min(min, c.low);
            max = Math.max(max, c.high);
            maxVol = Math.max(maxVol, c.volume);
        }
        if (max <= min) {
            max = min + 0.5f;
        }
        float pad = (max - min) * 0.06f;
        min -= pad;
        max += pad;

        for (int i = 0; i <= 4; i++) {
            float y = top + chartH * i / 4f;
            canvas.drawLine(left, y, right, y, gridPaint);
            float val = max - (max - min) * i / 4f;
            canvas.drawText(String.format(Locale.CHINA, "%.2f", val), right + dp(4), y + sp(3), textPaint);
        }

        float step = (right - left) / n;
        float bodyW = Math.max(dp(2), step * 0.62f);
        for (int i = 0; i < n; i++) {
            StockRepository.Candle c = data.get(i);
            float x = left + step * (i + 0.5f);
            float yHigh = top + chartH * (max - c.high) / (max - min);
            float yLow = top + chartH * (max - c.low) / (max - min);
            float yOpen = top + chartH * (max - c.open) / (max - min);
            float yClose = top + chartH * (max - c.close) / (max - min);
            boolean up = c.close >= c.open;
            Paint wick = up ? wickUpPaint : wickDownPaint;
            Paint body = up ? upPaint : downPaint;
            canvas.drawLine(x, yHigh, x, yLow, wick);
            float bt = Math.min(yOpen, yClose);
            float bb = Math.max(yOpen, yClose);
            if (bb - bt < dp(1)) {
                bb = bt + dp(1);
            }
            canvas.drawRect(x - bodyW / 2, bt, x + bodyW / 2, bb, body);
            float vh = (volBottom - volTop) * c.volume / maxVol;
            Paint vp = up ? upPaint : downPaint;
            vp.setAlpha(120);
            canvas.drawRect(x - bodyW / 2, volBottom - vh, x + bodyW / 2, volBottom, vp);
            vp.setAlpha(255);
        }

        drawMa(canvas, start, data, 5, ma5Paint, left, right, top, chartH, max, min);
        drawMa(canvas, start, data, 10, ma10Paint, left, right, top, chartH, max, min);
        drawMa(canvas, start, data, 20, ma20Paint, left, right, top, chartH, max, min);

        canvas.drawText(data.get(0).date, left, bottom - dp(2), textPaint);
        String end = data.get(n - 1).date;
        canvas.drawText(end, right - textPaint.measureText(end), bottom - dp(2), textPaint);
    }

    private void drawMa(Canvas canvas, int start, List<StockRepository.Candle> data, int period,
                        Paint paint, float left, float right, float top, float chartH, float max, float min) {
        Path path = new Path();
        boolean started = false;
        float step = (right - left) / data.size();
        for (int i = 0; i < data.size(); i++) {
            int globalIdx = start + i;
            if (globalIdx + 1 < period) {
                continue;
            }
            float sum = 0;
            for (int k = globalIdx - period + 1; k <= globalIdx; k++) {
                sum += all.get(k).close;
            }
            float ma = sum / period;
            float x = left + step * (i + 0.5f);
            float y = top + chartH * (max - ma) / (max - min);
            if (!started) {
                path.moveTo(x, y);
                started = true;
            } else {
                path.lineTo(x, y);
            }
        }
        if (started) {
            canvas.drawPath(path, paint);
        }
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }
}
