package com.kodrix.wallpapers;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Draws wallpapers with code, so they look sharp on any screen and need no images.
 * A wallpaper is just: style + palette + seed.
 */
public final class Art {

    public static final String[] STYLES = {"Gradient", "Aurora", "Waves", "Dots", "Shapes", "Mesh"};

    public static final int[][] PALETTES = {
            {0xFF0F2027, 0xFF2C5364, 0xFF6DD5FA}, {0xFFFF512F, 0xFFDD2476, 0xFF7A1FA2},
            {0xFF00C6FF, 0xFF0072FF, 0xFF001F54}, {0xFFF7971E, 0xFFFFD200, 0xFFFF6A00},
            {0xFF11998E, 0xFF38EF7D, 0xFF0B3D2E}, {0xFF8E2DE2, 0xFF4A00E0, 0xFF1A0033},
            {0xFFFC466B, 0xFF3F5EFB, 0xFF1B1464}, {0xFFF8CDDA, 0xFF1D2B64, 0xFFA6C0FE},
            {0xFF232526, 0xFF414345, 0xFFC9D6FF}, {0xFFFFAFBD, 0xFFFFC3A0, 0xFFFF7E5F},
    };
    public static final String[] PALETTE_NAMES = {"Deep sea", "Sunset", "Ocean", "Citrus", "Forest",
            "Violet", "Neon", "Pastel night", "Graphite", "Peach"};

    public static class Spec {
        public int style;
        public int palette;
        public long seed;

        public Spec(int style, int palette, long seed) {
            this.style = style;
            this.palette = palette;
            this.seed = seed;
        }

        public String key() {
            return style + "_" + palette + "_" + seed;
        }

        public static Spec parse(String key) {
            String[] p = key.split("_");
            return new Spec(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Long.parseLong(p[2]));
        }

        public String name() {
            return PALETTE_NAMES[palette] + " " + STYLES[style].toLowerCase();
        }
    }

    private Art() {
    }

    /** 6 styles × 10 palettes. */
    public static List<Spec> presets() {
        List<Spec> list = new ArrayList<>();
        for (int p = 0; p < PALETTES.length; p++) {
            for (int s = 0; s < STYLES.length; s++) list.add(new Spec(s, p, 1000L * p + 37L * s + 7));
        }
        return list;
    }

    public static Bitmap render(Spec spec, int w, int h) {
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        draw(new Canvas(b), spec, w, h);
        return b;
    }

    public static void draw(Canvas c, Spec spec, int w, int h) {
        int[] col = PALETTES[spec.palette];
        Random r = new Random(spec.seed);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        switch (spec.style) {
            case 0: gradient(c, p, col, r, w, h); break;
            case 1: aurora(c, p, col, r, w, h); break;
            case 2: waves(c, p, col, r, w, h); break;
            case 3: dots(c, p, col, r, w, h); break;
            case 4: shapes(c, p, col, r, w, h); break;
            default: mesh(c, p, col, r, w, h); break;
        }
    }

    private static void background(Canvas c, Paint p, int a, int b, int w, int h) {
        p.setShader(new LinearGradient(0, 0, w * 0.3f, h, a, b, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }

    private static void gradient(Canvas c, Paint p, int[] col, Random r, int w, int h) {
        float angle = (float) (r.nextFloat() * Math.PI);
        float dx = (float) Math.cos(angle) * h, dy = (float) Math.sin(angle) * h;
        p.setShader(new LinearGradient(w / 2f - dx / 2, h / 2f - dy / 2, w / 2f + dx / 2, h / 2f + dy / 2,
                col, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        // soft glow
        p.setShader(new RadialGradient(w * r.nextFloat(), h * (0.2f + 0.6f * r.nextFloat()), w * 0.9f,
                Color.argb(70, 255, 255, 255), Color.TRANSPARENT, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }

    private static void aurora(Canvas c, Paint p, int[] col, Random r, int w, int h) {
        background(c, p, darken(col[2], 0.55f), darken(col[0], 0.35f), w, h);
        for (int i = 0; i < 6; i++) {
            int color = col[i % 3];
            float cx = w * r.nextFloat(), cy = h * r.nextFloat();
            float rad = w * (0.45f + 0.5f * r.nextFloat());
            p.setShader(new RadialGradient(cx, cy, rad, withAlpha(color, 190), withAlpha(color, 0), Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, rad, p);
        }
        p.setShader(null);
    }

    private static void waves(Canvas c, Paint p, int[] col, Random r, int w, int h) {
        background(c, p, col[0], col[2], w, h);
        int layers = 6;
        for (int i = 0; i < layers; i++) {
            float t = (float) i / (layers - 1);
            float base = h * (0.35f + 0.11f * i);
            float amp = h * (0.03f + 0.03f * r.nextFloat());
            float freq = (float) (Math.PI * 2 * (0.8f + r.nextFloat()) / w);
            float phase = r.nextFloat() * 6.28f;
            Path path = new Path();
            path.moveTo(0, h);
            for (int x = 0; x <= w; x += Math.max(4, w / 120)) {
                path.lineTo(x, base + (float) Math.sin(x * freq + phase) * amp);
            }
            path.lineTo(w, h);
            path.close();
            p.setColor(withAlpha(mix(col[1], col[2], t), (int) (110 + 120 * t)));
            c.drawPath(path, p);
        }
    }

    private static void dots(Canvas c, Paint p, int[] col, Random r, int w, int h) {
        background(c, p, col[0], col[1], w, h);
        float step = w / 13f;
        float phase = r.nextFloat() * 6.28f;
        p.setColor(Color.WHITE);
        for (float y = step / 2; y < h; y += step) {
            for (float x = step / 2; x < w; x += step) {
                double v = Math.sin(x / w * 5 + phase) * Math.cos(y / h * 7 + phase);
                float rad = step * (0.08f + 0.22f * (float) ((v + 1) / 2));
                p.setAlpha((int) (40 + 90 * (v + 1) / 2));
                c.drawCircle(x, y, rad, p);
            }
        }
        p.setAlpha(255);
        p.setShader(new RadialGradient(w / 2f, h * 0.85f, w, withAlpha(col[2], 160), withAlpha(col[2], 0), Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }

    private static void shapes(Canvas c, Paint p, int[] col, Random r, int w, int h) {
        background(c, p, col[2], col[0], w, h);
        RectF rect = new RectF();
        for (int i = 0; i < 16; i++) {
            float cx = w * r.nextFloat(), cy = h * r.nextFloat();
            float s = w * (0.12f + 0.35f * r.nextFloat());
            p.setColor(withAlpha(col[r.nextInt(3)], 70 + r.nextInt(80)));
            c.save();
            c.rotate(r.nextFloat() * 360, cx, cy);
            switch (r.nextInt(3)) {
                case 0:
                    c.drawCircle(cx, cy, s / 2, p);
                    break;
                case 1:
                    rect.set(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2);
                    c.drawRoundRect(rect, s * 0.22f, s * 0.22f, p);
                    break;
                default:
                    Path t = new Path();
                    t.moveTo(cx, cy - s / 2);
                    t.lineTo(cx + s / 2, cy + s / 2);
                    t.lineTo(cx - s / 2, cy + s / 2);
                    t.close();
                    c.drawPath(t, p);
                    break;
            }
            c.restore();
        }
    }

    private static void mesh(Canvas c, Paint p, int[] col, Random r, int w, int h) {
        p.setColor(mix(col[0], col[2], 0.5f));
        c.drawRect(0, 0, w, h, p);
        float[][] points = {{0, 0}, {w, 0}, {0, h}, {w, h}, {w / 2f, h / 2f}};
        int[] colors = {col[0], col[1], col[2], mix(col[0], col[1], 0.5f), col[1]};
        for (int i = 0; i < points.length; i++) {
            float cx = points[i][0] + (r.nextFloat() - 0.5f) * w * 0.4f;
            float cy = points[i][1] + (r.nextFloat() - 0.5f) * h * 0.3f;
            float rad = Math.max(w, h) * (0.55f + 0.2f * r.nextFloat());
            p.setShader(new RadialGradient(cx, cy, rad, withAlpha(colors[i], 230), withAlpha(colors[i], 0), Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
        }
        p.setShader(null);
    }

    // ---------------------------------------------------------------- color helpers

    static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (Math.max(0, Math.min(255, alpha)) << 24);
    }

    static int mix(int a, int b, float t) {
        int r = (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t);
        int g = (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t);
        int bl = (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t);
        return Color.rgb(r, g, bl);
    }

    static int darken(int c, float f) {
        return Color.rgb((int) (Color.red(c) * f), (int) (Color.green(c) * f), (int) (Color.blue(c) * f));
    }
}
