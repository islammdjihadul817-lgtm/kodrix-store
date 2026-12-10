package com.kodrix.expenses;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

/** A ring split into colored parts, with the total in the middle. */
public class DonutView extends View {
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint big = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint small = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private double[] values = new double[0];
    private int[] colors = new int[0];
    private String center = "", caption = "";

    public DonutView(Context context, AttributeSet attrs) {
        super(context, attrs);
        float d = getResources().getDisplayMetrics().density;
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeWidth(18 * d);
        arc.setStrokeCap(Paint.Cap.BUTT);
        float sp = getResources().getDisplayMetrics().scaledDensity;
        big.setTextAlign(Paint.Align.CENTER);
        big.setTextSize(16 * sp);
        big.setColor(ContextCompat.getColor(context, R.color.c_onSurface));
        small.setTextAlign(Paint.Align.CENTER);
        small.setTextSize(11 * sp);
        small.setColor(ContextCompat.getColor(context, R.color.c_onSurfaceVariant));
        try {
            big.setTypeface(ResourcesCompat.getFont(context, R.font.inter_bold));
            small.setTypeface(ResourcesCompat.getFont(context, R.font.inter_medium));
        } catch (Exception ignored) {
        }
    }

    public void setData(double[] values, int[] colors, String center, String caption) {
        this.values = values;
        this.colors = colors;
        this.center = center;
        this.caption = caption;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float pad = arc.getStrokeWidth() / 2f + 2;
        float size = Math.min(getWidth(), getHeight());
        box.set(pad, pad, size - pad, size - pad);
        double total = 0;
        for (double v : values) total += v;
        float start = -90;
        float gap = values.length > 1 ? 2.5f : 0f;
        for (int i = 0; i < values.length; i++) {
            if (total <= 0 || values[i] <= 0) continue;
            float sweep = (float) (360 * values[i] / total);
            arc.setColor(colors[i]);
            canvas.drawArc(box, start + gap / 2, Math.max(0.5f, sweep - gap), false, arc);
            start += sweep;
        }
        float cy = size / 2f;
        canvas.drawText(center, size / 2f, cy + big.getTextSize() * 0.15f, big);
        canvas.drawText(caption, size / 2f, cy + big.getTextSize() * 0.15f + small.getTextSize() * 1.4f, small);
    }
}
