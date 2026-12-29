package com.newsreader.app.ui.widget;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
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

/** 分时走势图：价格线 + 均价线 + 昨收虚线 + 成交量柱。 */
public class TrendChartView extends View {
    private final List<StockRepository.TrendPoint> points = new ArrayList<>();
    private float preClose;
    private final Paint pricePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint avgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint volPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public TrendChartView(@NonNull Context context) {
        this(context, null);
    }

    public TrendChartView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        pricePaint.setColor(Color.parseColor("#3A7AFE"));
        pricePaint.setStrokeWidth(dp(1.5f));
        pricePaint.setStyle(Paint.Style.STROKE);
        avgPaint.setColor(Color.parseColor("#F5A623"));
        avgPaint.setStrokeWidth(dp(1.2f));
        avgPaint.setStyle(Paint.Style.STROKE);
        volPaint.setColor(Color.parseColor("#803A7AFE"));
        gridPaint.setColor(Color.parseColor("#22888888"));
        gridPaint.setStrokeWidth(dp(0.6f));
        textPaint.setColor(Color.parseColor("#888888"));
        textPaint.setTextSize(sp(10));
        dashPaint.setColor(Color.parseColor("#AAAAAA"));
        dashPaint.setStyle(Paint.Style.STROKE);
        dashPaint.setStrokeWidth(dp(1));
        dashPaint.setPathEffect(new DashPathEffect(new float[]{dp(4), dp(4)}, 0));
    }

    public void setData(List<StockRepository.TrendPoint> list, float preClose) {
        points.clear();
        if (list != null) {
            points.addAll(list);
        }
        this.preClose = preClose;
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
        float left = dp(6);
        float right = w - dp(50);
        float top = dp(8);
        float bottom = h - dp(6);
        float chartH = (bottom - top) * 0.74f;
        float volTop = top + chartH + dp(8);
        float volBottom = bottom;

        if (points.isEmpty()) {
            String hint = "暂无分时数据";
            float tw = textPaint.measureText(hint);
            canvas.drawText(hint, (w - tw) / 2, h / 2f, textPaint);
            return;
        }
        float min = preClose > 0 ? preClose : Float.MAX_VALUE;
        float max = preClose > 0 ? preClose : -Float.MAX_VALUE;
        long maxVol = 1;
        for (StockRepository.TrendPoint p : points) {
            min = Math.min(min, p.price);
            max = Math.max(max, p.price);
            if (p.avg > 0) {
                min = Math.min(min, p.avg);
                max = Math.max(max, p.avg);
            }
            maxVol = Math.max(maxVol, p.volume);
        }
        if (max <= min) {
            max = min + 0.5f;
            min = Math.max(0, min - 0.5f);
        }
        float pad = (max - min) * 0.08f;
        min -= pad;
        max += pad;

        // 网格与价格刻度
        for (int i = 0; i <= 4; i++) {
            float y = top + chartH * i / 4f;
            canvas.drawLine(left, y, right, y, gridPaint);
            float val = max - (max - min) * i / 4f;
            canvas.drawText(String.format(Locale.CHINA, "%.2f", val), right + dp(4), y + sp(3), textPaint);
        }
        // 昨收虚线
        if (preClose >= min && preClose <= max) {
            float y = top + chartH * (max - preClose) / (max - min);
            Path dp = new Path();
            dp.moveTo(left, y);
            dp.lineTo(right, y);
            canvas.drawPath(dp, dashPaint);
        }
        // 价格线与均价线
        float stepX = (right - left) / Math.max(1, points.size() - 1);
        Path pricePath = new Path();
        Path avgPath = new Path();
        boolean avgStarted = false;
        for (int i = 0; i < points.size(); i++) {
            StockRepository.TrendPoint p = points.get(i);
            float x = left + stepX * i;
            float y = top + chartH * (max - p.price) / (max - min);
            if (i == 0) {
                pricePath.moveTo(x, y);
            } else {
                pricePath.lineTo(x, y);
            }
            if (p.avg > 0) {
                float ay = top + chartH * (max - p.avg) / (max - min);
                if (!avgStarted) {
                    avgPath.moveTo(x, ay);
                    avgStarted = true;
                } else {
                    avgPath.lineTo(x, ay);
                }
            }
            // 成交量柱
            float vh = (volBottom - volTop) * p.volume / maxVol;
            float prevClose = i > 0 ? points.get(i - 1).price : p.price;
            volPaint.setColor(p.price >= prevClose ? Color.parseColor("#66E53935") : Color.parseColor("#661B9E5A"));
            canvas.drawRect(x - Math.max(0.6f, stepX * 0.35f), volBottom - vh,
                    x + Math.max(0.6f, stepX * 0.35f), volBottom, volPaint);
        }
        canvas.drawPath(pricePath, pricePaint);
        if (avgStarted) {
            canvas.drawPath(avgPath, avgPaint);
        }
        // 时间刻度
        canvas.drawText(points.get(0).time, left, bottom - dp(2), textPaint);
        String end = points.get(points.size() - 1).time;
        canvas.drawText(end, right - textPaint.measureText(end), bottom - dp(2), textPaint);
    }

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private float sp(float v) {
        return v * getResources().getDisplayMetrics().scaledDensity;
    }
}
