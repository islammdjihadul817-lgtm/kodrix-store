package com.kodrix.qr;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.EncodeHintType;
import com.google.zxing.LuminanceSource;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.google.zxing.qrcode.encoder.ByteMatrix;
import com.google.zxing.qrcode.encoder.Encoder;
import com.google.zxing.qrcode.encoder.QRCode;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** Everything about codes: what kind of content it is, drawing a QR, reading one from a photo. */
public final class Codes {

    public static final int TEXT = 0, URL = 1, WIFI = 2, PHONE = 3, EMAIL = 4, PRODUCT = 5;
    public static final String[] KIND_NAMES = {"Text", "Link", "Wi‑Fi", "Phone", "Email", "Product"};
    public static final int[] KIND_ICONS = {R.drawable.ic_text_fields, R.drawable.ic_link, R.drawable.ic_wifi,
            R.drawable.ic_call, R.drawable.ic_mail, R.drawable.ic_cart};

    private static final Pattern EMAIL_RE = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern WEB_RE = Pattern.compile("^(www\\.)?[a-z0-9-]+(\\.[a-z0-9-]+)+(/\\S*)?$", Pattern.CASE_INSENSITIVE);

    private Codes() {
    }

    // ---------------------------------------------------------------- kinds

    public static int kindOf(String s) {
        String t = s.trim();
        String low = t.toLowerCase(Locale.ROOT);
        if (low.startsWith("http://") || low.startsWith("https://")) return URL;
        if (low.startsWith("wifi:")) return WIFI;
        if (low.startsWith("tel:")) return PHONE;
        if (low.startsWith("mailto:") || low.startsWith("matmsg:") || EMAIL_RE.matcher(t).matches()) return EMAIL;
        if (t.matches("\\d{8,14}")) return PRODUCT;
        if (t.matches("\\+?[0-9 ()-]{6,20}") && t.replaceAll("\\D", "").length() >= 6) return PHONE;
        if (!t.contains(" ") && WEB_RE.matcher(t).matches()) return URL;
        return TEXT;
    }

    /** Human-friendly version of the content, e.g. Wi‑Fi details on separate lines. */
    public static String pretty(String s) {
        int k = kindOf(s);
        String t = s.trim();
        if (k == WIFI) {
            String ssid = wifiField(t, "S"), pass = wifiField(t, "P"), type = wifiField(t, "T");
            StringBuilder b = new StringBuilder("Network: ").append(ssid);
            if (!pass.isEmpty()) b.append("\nPassword: ").append(pass);
            if (!type.isEmpty() && !type.equalsIgnoreCase("nopass")) b.append("\nSecurity: ").append(type);
            return b.toString();
        }
        if (k == PHONE && t.toLowerCase(Locale.ROOT).startsWith("tel:")) return t.substring(4);
        if (k == EMAIL && t.toLowerCase(Locale.ROOT).startsWith("mailto:")) return t.substring(7);
        if (k == EMAIL && t.toLowerCase(Locale.ROOT).startsWith("matmsg:")) {
            String to = matField(t, "TO"), sub = matField(t, "SUB"), body = matField(t, "BODY");
            StringBuilder b = new StringBuilder(to);
            if (!sub.isEmpty()) b.append("\n").append(sub);
            if (!body.isEmpty()) b.append("\n\n").append(body);
            return b.toString();
        }
        return t;
    }

    public static String wifiField(String s, String key) {
        String body = s.substring(5);
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '\\' && i + 1 < body.length()) {
                cur.append(body.charAt(++i));
            } else if (c == ';') {
                String part = cur.toString();
                if (part.startsWith(key + ":")) return part.substring(key.length() + 1);
                cur.setLength(0);
            } else cur.append(c);
        }
        String part = cur.toString();
        return part.startsWith(key + ":") ? part.substring(key.length() + 1) : "";
    }

    private static String matField(String s, String key) {
        int i = s.toUpperCase(Locale.ROOT).indexOf(key + ":");
        if (i < 0) return "";
        int end = s.indexOf(';', i);
        return s.substring(i + key.length() + 1, end < 0 ? s.length() : end);
    }

    public static String wifi(String ssid, String pass) {
        if (pass.isEmpty()) return "WIFI:T:nopass;S:" + esc(ssid) + ";;";
        return "WIFI:T:WPA;S:" + esc(ssid) + ";P:" + esc(pass) + ";;";
    }

    private static String esc(String s) {
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) {
            if (c == '\\' || c == ';' || c == ',' || c == ':' || c == '"') b.append('\\');
            b.append(c);
        }
        return b.toString();
    }

    // ---------------------------------------------------------------- draw

    /** Draws a QR with soft rounded dots and rounded corner eyes. Returns null if the text can't fit. */
    public static Bitmap draw(String text, int size, int color) {
        ByteMatrix m;
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            QRCode code = Encoder.encode(text, ErrorCorrectionLevel.M, hints);
            m = code.getMatrix();
        } catch (Exception e) {
            return null;
        }
        int n = m.getWidth();
        int quiet = 2;
        float cell = (float) size / (n + quiet * 2);
        Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        c.drawColor(Color.WHITE);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        RectF r = new RectF();
        float inset = cell * 0.06f, radius = cell * 0.38f;
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (m.get(x, y) != 1 || inEye(x, y, n)) continue;
                float left = (x + quiet) * cell, top = (y + quiet) * cell;
                r.set(left + inset, top + inset, left + cell - inset, top + cell - inset);
                c.drawRoundRect(r, radius, radius, p);
            }
        }
        eye(c, p, quiet, quiet, cell);
        eye(c, p, quiet + n - 7, quiet, cell);
        eye(c, p, quiet, quiet + n - 7, cell);
        return b;
    }

    private static boolean inEye(int x, int y, int n) {
        return (x < 7 && y < 7) || (x >= n - 7 && y < 7) || (x < 7 && y >= n - 7);
    }

    private static void eye(Canvas c, Paint p, int mx, int my, float cell) {
        float l = mx * cell, t = my * cell, s = 7 * cell;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(cell);
        RectF r = new RectF(l + cell / 2, t + cell / 2, l + s - cell / 2, t + s - cell / 2);
        c.drawRoundRect(r, cell * 1.6f, cell * 1.6f, p);
        p.setStyle(Paint.Style.FILL);
        r.set(l + 2 * cell, t + 2 * cell, l + 5 * cell, t + 5 * cell);
        c.drawRoundRect(r, cell * 0.9f, cell * 0.9f, p);
    }

    // ---------------------------------------------------------------- read

    /** Finds a code in a photo. Returns {text, format} or null. */
    public static String[] read(Bitmap photo) {
        int w = photo.getWidth(), h = photo.getHeight();
        int[] px = new int[w * h];
        photo.getPixels(px, 0, w, 0, 0, w, h);
        LuminanceSource src = new RGBLuminanceSource(w, h, px);
        Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        hints.put(DecodeHintType.POSSIBLE_FORMATS, EnumSet.allOf(BarcodeFormat.class));
        MultiFormatReader reader = new MultiFormatReader();
        reader.setHints(hints);
        LuminanceSource[] sources = {src, src.invert()};
        for (LuminanceSource s : sources) {
            for (int mode = 0; mode < 2; mode++) {
                try {
                    BinaryBitmap bb = new BinaryBitmap(mode == 0 ? new HybridBinarizer(s) : new GlobalHistogramBinarizer(s));
                    Result res = reader.decodeWithState(bb);
                    return new String[]{res.getText(), res.getBarcodeFormat().name()};
                } catch (Exception ignored) {
                    reader.reset();
                }
            }
        }
        return null;
    }
}
