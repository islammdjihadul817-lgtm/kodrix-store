package com.kodrix.habits;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.ColorUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

/** A grid of the last 16 weeks: one square per day, filled when the habit was done. */
public class HeatmapView extends View {
    private static final int WEEKS = 16;
    private final Paint cell = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private Set<Long> days;
    private int color = 0xFF0F8B8D;

    public HeatmapView(Context context, AttributeSet attrs) {
        super(context, attrs);
        label.setTextSize(10 * getResources().getDisplayMetrics().scaledDensity);
        label.setColor(ContextCompat.getColor(context, R.color.c_onSurfaceVariant));
        try {
            label.setTypeface(ResourcesCompat.getFont(context, R.font.inter_medium));
        } catch (Exception ignored) {
        }
    }

    public void setData(Set<Long> days, int color) {
        this.days = days;
        this.color = color;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (days == null) return;
        float d = getResources().getDisplayMetrics().density;
        float labelW = 26 * d;
        float gap = 3 * d;
        float size = Math.min((getWidth() - labelW - gap * (WEEKS - 1)) / WEEKS, (getHeight() - gap * 6) / 7f);
        LocalDate today = LocalDate.now();
        LocalDate start = today.with(DayOfWeek.MONDAY).minusWeeks(WEEKS - 1);
        String[] names = {"Mon", "", "Wed", "", "Fri", "", ""};
        for (int row = 0; row < 7; row++) {
            if (!names[row].isEmpty()) canvas.drawText(names[row], 0, row * (size + gap) + size * 0.8f, label);
        }
        int empty = ColorUtils.setAlphaComponent(color, 34);
        for (int w = 0; w < WEEKS; w++) {
            for (int row = 0; row < 7; row++) {
                LocalDate day = start.plusDays(w * 7L + row);
                if (day.isAfter(today)) continue;
                float x = labelW + w * (size + gap);
                float y = row * (size + gap);
                r.set(x, y, x + size, y + size);
                cell.setColor(days.contains(day.toEpochDay()) ? color : empty);
                canvas.drawRoundRect(r, size * 0.28f, size * 0.28f, cell);
            }
        }
    }
}
