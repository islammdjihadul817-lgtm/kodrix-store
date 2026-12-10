package com.kodrix.focustimer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/** The big round progress ring around the time. */
public class RingView extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint progress = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private float value = 1f;   // 1 = full ring, 0 = empty

    public RingView(Context context, AttributeSet attrs) {
        super(context, attrs);
        float stroke = 14 * getResources().getDisplayMetrics().density;
        track.setStyle(Paint.Style.STROKE);
        track.setStrokeWidth(stroke);
        progress.setStyle(Paint.Style.STROKE);
        progress.setStrokeWidth(stroke);
        progress.setStrokeCap(Paint.Cap.ROUND);
        knob.setStyle(Paint.Style.FILL);
    }

    public void setColors(int trackColor, int progressColor) {
        track.setColor(trackColor);
        progress.setColor(progressColor);
        knob.setColor(progressColor);
        invalidate();
    }

    public void setValue(float v) {
        value = Math.max(0f, Math.min(1f, v));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float pad = progress.getStrokeWidth() / 2f + 8 * getResources().getDisplayMetrics().density;
        box.set(pad, pad, getWidth() - pad, getHeight() - pad);
        canvas.drawArc(box, 0, 360, false, track);
        float sweep = 360f * value;
        if (sweep > 0.5f) canvas.drawArc(box, -90, sweep, false, progress);
        // a dot at the moving end
        double angle = Math.toRadians(-90 + sweep);
        float r = box.width() / 2f;
        float cx = box.centerX() + (float) (r * Math.cos(angle));
        float cy = box.centerY() + (float) (r * Math.sin(angle));
        canvas.drawCircle(cx, cy, progress.getStrokeWidth() * 0.85f, knob);
    }
}
