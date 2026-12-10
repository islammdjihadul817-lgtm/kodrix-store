package com.kodrix.focustimer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

/** Seven rounded bars: focus minutes for the last seven days, today on the right. */
public class WeekChartView extends View {
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint value = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private int[] minutes = new int[7];
    private String[] days = {"", "", "", "", "", "", ""};

    public WeekChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        float sp = getResources().getDisplayMetrics().scaledDensity;
        label.setTextSize(11 * sp);
        label.setTextAlign(Paint.Align.CENTER);
        label.setColor(ContextCompat.getColor(context, R.color.c_onSurfaceVariant));
        value.setTextSize(11 * sp);
        value.setTextAlign(Paint.Align.CENTER);
        value.setColor(ContextCompat.getColor(context, R.color.c_onSurface));
        try {
            label.setTypeface(ResourcesCompat.getFont(context, R.font.inter_medium));
            value.setTypeface(ResourcesCompat.getFont(context, R.font.inter_semibold));
        } catch (Exception ignored) {
        }
    }

    public void setData(int[] minutes, String[] days) {
        this.minutes = minutes;
        this.days = days;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float d = getResources().getDisplayMetrics().density;
        float labelSpace = 22 * d;
        float valueSpace = 18 * d;
        float chartH = getHeight() - labelSpace - valueSpace;
        int max = 1;
        for (int m : minutes) max = Math.max(max, m);
        float slot = getWidth() / 7f;
        float barW = Math.min(28 * d, slot * 0.55f);
        int muted = ContextCompat.getColor(getContext(), R.color.c_primaryContainer);
        int strong = ContextCompat.getColor(getContext(), R.color.c_primary);
        for (int i = 0; i < 7; i++) {
            float cx = slot * i + slot / 2f;
            float h = minutes[i] == 0 ? 4 * d : Math.max(8 * d, chartH * minutes[i] / max);
            float top = valueSpace + chartH - h;
            r.set(cx - barW / 2f, top, cx + barW / 2f, valueSpace + chartH);
            bar.setColor(i == 6 ? strong : muted);
            canvas.drawRoundRect(r, barW / 2.6f, barW / 2.6f, bar);
            if (minutes[i] > 0) canvas.drawText(minutes[i] + "m", cx, top - 5 * d, value);
            canvas.drawText(days[i], cx, getHeight() - 5 * d, label);
        }
    }
}
