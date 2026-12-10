package com.kodrix.colorstudio;

import java.util.Locale;

/** Small color helpers: HSL, hex, contrast. Colors are 0xAARRGGBB ints. */
public final class ColorMath {
    private ColorMath() {
    }

    /** h 0..360, s 0..1, l 0..1 */
    public static int hsl(float h, float s, float l) {
        h = ((h % 360) + 360) % 360;
        s = clamp(s);
        l = clamp(l);
        float c = (1 - Math.abs(2 * l - 1)) * s;
        float x = c * (1 - Math.abs((h / 60f) % 2 - 1));
        float m = l - c / 2;
        float r, g, b;
        if (h < 60) { r = c; g = x; b = 0; }
        else if (h < 120) { r = x; g = c; b = 0; }
        else if (h < 180) { r = 0; g = c; b = x; }
        else if (h < 240) { r = 0; g = x; b = c; }
        else if (h < 300) { r = x; g = 0; b = c; }
        else { r = c; g = 0; b = x; }
        return 0xFF000000 | (Math.round((r + m) * 255) << 16) | (Math.round((g + m) * 255) << 8) | Math.round((b + m) * 255);
    }

    /** returns {h 0..360, s 0..1, l 0..1} */
    public static float[] toHsl(int color) {
        float r = ((color >> 16) & 0xFF) / 255f;
        float g = ((color >> 8) & 0xFF) / 255f;
        float b = (color & 0xFF) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float l = (max + min) / 2;
        float h = 0, s = 0;
        float d = max - min;
        if (d > 0) {
            s = d / (1 - Math.abs(2 * l - 1));
            if (max == r) h = 60 * (((g - b) / d) % 6);
            else if (max == g) h = 60 * ((b - r) / d + 2);
            else h = 60 * ((r - g) / d + 4);
        }
        if (h < 0) h += 360;
        return new float[]{h, clamp(s), clamp(l)};
    }

    public static String hex(int c) {
        return String.format(Locale.US, "#%06X", c & 0xFFFFFF);
    }

    public static String rgb(int c) {
        return "rgb(" + ((c >> 16) & 0xFF) + ", " + ((c >> 8) & 0xFF) + ", " + (c & 0xFF) + ")";
    }

    public static String hslText(int c) {
        float[] h = toHsl(c);
        return "hsl(" + Math.round(h[0]) + ", " + Math.round(h[1] * 100) + "%, " + Math.round(h[2] * 100) + "%)";
    }

    /** Parses "FF5733" or "#FF5733" (also 3-digit "F53"). Returns null when invalid. */
    public static Integer parse(String text) {
        String t = text.trim().replace("#", "");
        if (t.length() == 3) t = "" + t.charAt(0) + t.charAt(0) + t.charAt(1) + t.charAt(1) + t.charAt(2) + t.charAt(2);
        if (!t.matches("[0-9a-fA-F]{6}")) return null;
        return 0xFF000000 | Integer.parseInt(t, 16);
    }

    public static double luminance(int c) {
        double[] ch = {((c >> 16) & 0xFF) / 255.0, ((c >> 8) & 0xFF) / 255.0, (c & 0xFF) / 255.0};
        for (int i = 0; i < 3; i++) {
            ch[i] = ch[i] <= 0.03928 ? ch[i] / 12.92 : Math.pow((ch[i] + 0.055) / 1.055, 2.4);
        }
        return 0.2126 * ch[0] + 0.7152 * ch[1] + 0.0722 * ch[2];
    }

    /** WCAG contrast ratio, 1..21 */
    public static double contrast(int a, int b) {
        double la = luminance(a) + 0.05, lb = luminance(b) + 0.05;
        return Math.max(la, lb) / Math.min(la, lb);
    }

    /** Black or white, whichever reads better on this color. */
    public static int onColor(int c) {
        return contrast(c, 0xFFFFFFFF) >= contrast(c, 0xFF111111) ? 0xFFFFFFFF : 0xFF111111;
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }
}
