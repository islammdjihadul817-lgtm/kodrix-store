package com.kodrix.colorstudio;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.slider.Slider;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import org.json.JSONArray;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public class MainActivity extends AppCompatActivity {

    private SharedPreferences prefs;
    private final Random random = new Random();

    // picker state
    private float hue = 330, sat = 0.75f, light = 0.5f;
    private boolean updating = false;   // avoids loops between sliders and the hex box

    // generator state
    private final int[] palette = new int[5];
    private final boolean[] locked = new boolean[5];

    // saved palettes: each is {time, c1..c5}
    private final List<long[]> saved = new ArrayList<>();

    private MaterialCardView swatch;
    private TextView swatchHex, swatchHint;
    private TextInputEditText hexInput;
    private TextInputLayout hexLayout;
    private Slider sliderH, sliderS, sliderL;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        prefs = getSharedPreferences("studio", MODE_PRIVATE);

        swatch = findViewById(R.id.swatch);
        swatchHex = findViewById(R.id.swatch_hex);
        swatchHint = findViewById(R.id.swatch_hint);
        hexInput = findViewById(R.id.hex_input);
        hexLayout = findViewById(R.id.hex_layout);
        sliderH = findViewById(R.id.slider_h);
        sliderS = findViewById(R.id.slider_s);
        sliderL = findViewById(R.id.slider_l);

        int start = prefs.getInt("color", ColorMath.hsl(330, 0.75f, 0.5f));
        float[] h = ColorMath.toHsl(start);
        hue = h[0];
        sat = h[1];
        light = h[2];

        sliderH.addOnChangeListener((s, v, user) -> { if (user) { hue = v; onPickerChanged(true); } });
        sliderS.addOnChangeListener((s, v, user) -> { if (user) { sat = v / 100f; onPickerChanged(true); } });
        sliderL.addOnChangeListener((s, v, user) -> { if (user) { light = v / 100f; onPickerChanged(true); } });
        hexInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (updating) return;
                Integer c = ColorMath.parse(s.toString());
                if (c == null) {
                    hexLayout.setError(s.length() == 6 ? getString(R.string.bad_hex) : null);
                    return;
                }
                hexLayout.setError(null);
                float[] v = ColorMath.toHsl(c);
                hue = v[0];
                sat = v[1];
                light = v[2];
                onPickerChanged(false);
            }
        });
        swatch.setOnClickListener(v -> copy(ColorMath.hex(current())));
        findViewById(R.id.btn_use).setOnClickListener(v -> {
            int slot = 0;
            for (int i = 0; i < 5; i++) if (!locked[i]) { slot = i; break; }
            palette[slot] = current();
            locked[slot] = true;
            renderPalette();
            ((BottomNavigationView) findViewById(R.id.nav)).setSelectedItemId(R.id.nav_generate);
        });

        // generator
        loadPalette();
        findViewById(R.id.btn_generate).setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            generate();
        });
        findViewById(R.id.btn_save).setOnClickListener(v -> savePalette());

        // saved
        loadSaved();

        BottomNavigationView nav = findViewById(R.id.nav);
        nav.setOnItemSelectedListener(item -> {
            showPage(item.getItemId());
            return true;
        });
        int page = prefs.getInt("page", R.id.nav_picker);
        if (page != R.id.nav_picker && page != R.id.nav_generate && page != R.id.nav_saved) page = R.id.nav_picker;
        nav.setSelectedItemId(page);
        showPage(page);

        onPickerChanged(true);
        renderPalette();
        renderSaved();
    }

    @Override
    protected void onPause() {
        super.onPause();
        prefs.edit().putInt("color", current()).apply();
        savePaletteState();
    }

    private void showPage(int id) {
        findViewById(R.id.page_picker).setVisibility(id == R.id.nav_picker ? View.VISIBLE : View.GONE);
        findViewById(R.id.page_generate).setVisibility(id == R.id.nav_generate ? View.VISIBLE : View.GONE);
        findViewById(R.id.page_saved).setVisibility(id == R.id.nav_saved ? View.VISIBLE : View.GONE);
        ((TextView) findViewById(R.id.title)).setText(id == R.id.nav_generate ? R.string.tab_generate
                : id == R.id.nav_saved ? R.string.saved_palettes : R.string.app_name);
        prefs.edit().putInt("page", id).apply();
    }

    // ================================================================ picker

    private int current() {
        return ColorMath.hsl(hue, sat, light);
    }

    private void onPickerChanged(boolean fromSlider) {
        int c = current();
        int on = ColorMath.onColor(c);
        swatch.setCardBackgroundColor(c);
        swatchHex.setText(ColorMath.hex(c));
        swatchHex.setTextColor(on);
        swatchHint.setTextColor(on);
        swatchHint.setAlpha(0.75f);

        updating = true;
        sliderH.setValue(Math.round(hue) % 361);
        sliderS.setValue(Math.round(sat * 100));
        sliderL.setValue(Math.round(light * 100));
        if (fromSlider) {
            hexInput.setText(ColorMath.hex(c).substring(1));
            hexLayout.setError(null);
        }
        updating = false;

        ColorStateList tint = ColorStateList.valueOf(c);
        for (Slider s : new Slider[]{sliderH, sliderS, sliderL}) {
            s.setTrackActiveTintList(tint);
            s.setThumbTintList(tint);
        }
        ((TextView) findViewById(R.id.label_h)).setText(getString(R.string.hue) + " · " + Math.round(hue) + "°");
        ((TextView) findViewById(R.id.label_s)).setText(getString(R.string.saturation) + " · " + Math.round(sat * 100) + "%");
        ((TextView) findViewById(R.id.label_l)).setText(getString(R.string.lightness) + " · " + Math.round(light * 100) + "%");

        renderValues(c);
        renderHarmonies();
        renderContrast(c);
    }

    private void renderValues(int c) {
        LinearLayout box = findViewById(R.id.value_rows);
        box.removeAllViews();
        String[][] rows = {{"HEX", ColorMath.hex(c)}, {"RGB", ColorMath.rgb(c)}, {"HSL", ColorMath.hslText(c)}};
        for (final String[] r : rows) {
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(48));
            row.setBackgroundResource(outValue());
            TextView label = text(r[0], R.style.TextAppearance_App_LabelLarge, R.color.c_onSurfaceVariant);
            label.setLayoutParams(new LinearLayout.LayoutParams(dp(52), -2));
            TextView value = text(r[1], R.style.TextAppearance_App_BodyLarge, R.color.c_onSurface);
            value.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            ImageView icon = new ImageView(this);
            icon.setImageResource(R.drawable.ic_copy);
            icon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.c_onSurfaceVariant)));
            icon.setLayoutParams(new LinearLayout.LayoutParams(dp(20), dp(20)));
            row.addView(label);
            row.addView(value);
            row.addView(icon);
            row.setOnClickListener(v -> copy(r[1]));
            box.addView(row);
        }
    }

    private void renderHarmonies() {
        LinearLayout box = findViewById(R.id.harmonies);
        box.removeAllViews();
        addHarmony(box, "Complementary", new int[]{current(), ColorMath.hsl(hue + 180, sat, light)});
        addHarmony(box, "Analogous", new int[]{ColorMath.hsl(hue - 30, sat, light), current(), ColorMath.hsl(hue + 30, sat, light)});
        addHarmony(box, "Triadic", new int[]{current(), ColorMath.hsl(hue + 120, sat, light), ColorMath.hsl(hue + 240, sat, light)});
        addHarmony(box, "Tetradic", new int[]{current(), ColorMath.hsl(hue + 90, sat, light),
                ColorMath.hsl(hue + 180, sat, light), ColorMath.hsl(hue + 270, sat, light)});
        addHarmony(box, "Shades", new int[]{ColorMath.hsl(hue, sat, 0.2f), ColorMath.hsl(hue, sat, 0.35f),
                ColorMath.hsl(hue, sat, 0.5f), ColorMath.hsl(hue, sat, 0.65f), ColorMath.hsl(hue, sat, 0.8f)});
    }

    private void addHarmony(LinearLayout box, String name, int[] colors) {
        TextView label = text(name, R.style.TextAppearance_App_LabelLarge, R.color.c_onSurfaceVariant);
        label.setPadding(0, dp(14), 0, dp(6));
        box.addView(label);
        LinearLayout strip = new LinearLayout(this);
        strip.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(52)));
        for (int i = 0; i < colors.length; i++) {
            final int c = colors[i];
            TextView sw = new TextView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f);
            lp.setMargins(i == 0 ? 0 : dp(3), 0, 0, 0);
            sw.setLayoutParams(lp);
            sw.setGravity(Gravity.CENTER);
            sw.setText(ColorMath.hex(c).substring(1));
            sw.setTextAppearance(R.style.TextAppearance_App_LabelSmall);
            sw.setTextColor(ColorMath.onColor(c));
            GradientDrawable d = new GradientDrawable();
            float r = dp(14);
            float left = i == 0 ? r : dp(4), right = i == colors.length - 1 ? r : dp(4);
            d.setCornerRadii(new float[]{left, left, right, right, right, right, left, left});
            d.setColor(c);
            sw.setBackground(d);
            sw.setOnClickListener(v -> setColor(c));
            sw.setOnLongClickListener(v -> {
                copy(ColorMath.hex(c));
                return true;
            });
            strip.addView(sw);
        }
        box.addView(strip);
    }

    private void setColor(int c) {
        float[] v = ColorMath.toHsl(c);
        hue = v[0];
        sat = v[1];
        light = v[2];
        onPickerChanged(true);
    }

    private void renderContrast(int c) {
        LinearLayout box = findViewById(R.id.contrast);
        box.removeAllViews();
        int[] backgrounds = {0xFFFFFFFF, 0xFF111111};
        for (int i = 0; i < 2; i++) {
            int bg = backgrounds[i];
            double ratio = ColorMath.contrast(c, bg);
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMargins(i == 0 ? 0 : dp(6), 0, i == 0 ? dp(6) : 0, 0);
            card.setLayoutParams(lp);
            GradientDrawable d = new GradientDrawable();
            d.setCornerRadius(dp(16));
            d.setColor(bg);
            d.setStroke(dp(1), ContextCompat.getColor(this, R.color.c_outlineVariant));
            card.setBackground(d);
            TextView sample = new TextView(this);
            sample.setText("Aa");
            sample.setTextAppearance(R.style.TextAppearance_App_HeadlineMedium);
            sample.setTextColor(c);
            TextView r = new TextView(this);
            r.setText(String.format(Locale.US, "%.2f : 1", ratio));
            r.setTextAppearance(R.style.TextAppearance_App_TitleSmall);
            r.setTextColor(bg == 0xFFFFFFFF ? 0xFF111111 : 0xFFFFFFFF);
            TextView grade = new TextView(this);
            grade.setText(ratio >= 7 ? "AAA · great" : ratio >= 4.5 ? "AA · good for text" : ratio >= 3 ? "AA large text only" : "Too low for text");
            grade.setTextAppearance(R.style.TextAppearance_App_LabelSmall);
            grade.setTextColor(bg == 0xFFFFFFFF ? 0xFF555555 : 0xFFBBBBBB);
            card.addView(sample);
            card.addView(r);
            card.addView(grade);
            box.addView(card);
        }
    }

    // ================================================================ generator

    private void loadPalette() {
        String s = prefs.getString("palette", null);
        boolean ok = false;
        if (s != null) {
            try {
                JSONArray a = new JSONArray(s);
                for (int i = 0; i < 5; i++) {
                    palette[i] = a.getJSONArray(i).getInt(0);
                    locked[i] = a.getJSONArray(i).getBoolean(1);
                }
                ok = true;
            } catch (Exception ignored) {
            }
        }
        if (!ok) generate();
    }

    private void savePaletteState() {
        JSONArray a = new JSONArray();
        for (int i = 0; i < 5; i++) a.put(new JSONArray().put(palette[i]).put(locked[i]));
        prefs.edit().putString("palette", a.toString()).apply();
    }

    /** New harmonious colors for every unlocked slot. */
    private void generate() {
        float base = -1;
        for (int i = 0; i < 5; i++) {
            if (locked[i]) {
                base = ColorMath.toHsl(palette[i])[0];
                break;
            }
        }
        if (base < 0) base = random.nextInt(360);
        int scheme = random.nextInt(4);
        float s = 0.45f + random.nextFloat() * 0.4f;
        for (int i = 0; i < 5; i++) {
            if (locked[i]) continue;
            float h, l;
            switch (scheme) {
                case 0:   // analogous
                    h = base + (i - 2) * 18;
                    l = 0.3f + i * 0.12f;
                    break;
                case 1:   // complementary
                    h = i < 3 ? base : base + 180;
                    l = 0.28f + (i % 3) * 0.2f + random.nextFloat() * 0.06f;
                    break;
                case 2:   // triadic
                    h = base + (i % 3) * 120;
                    l = 0.4f + random.nextFloat() * 0.3f;
                    break;
                default:  // monochrome
                    h = base;
                    l = 0.18f + i * 0.16f;
                    break;
            }
            palette[i] = ColorMath.hsl(h + random.nextInt(9) - 4, Math.min(1f, s + random.nextFloat() * 0.1f), l);
        }
        renderPalette();
        savePaletteState();
    }

    private void renderPalette() {
        LinearLayout box = findViewById(R.id.palette);
        if (box == null) return;
        box.removeAllViews();
        for (int i = 0; i < 5; i++) {
            final int index = i;
            final int c = palette[i];
            int on = ColorMath.onColor(c);
            FrameLayout cell = new FrameLayout(this);
            cell.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1f));
            cell.setBackgroundColor(c);
            cell.setOnClickListener(v -> copy(ColorMath.hex(c)));
            cell.setOnLongClickListener(v -> {
                setColor(c);
                ((BottomNavigationView) findViewById(R.id.nav)).setSelectedItemId(R.id.nav_picker);
                return true;
            });

            TextView hex = new TextView(this);
            hex.setText(ColorMath.hex(c));
            hex.setTextAppearance(R.style.TextAppearance_App_TitleLarge);
            hex.setTextColor(on);
            FrameLayout.LayoutParams hl = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_VERTICAL | Gravity.START);
            hl.setMarginStart(dp(22));
            hex.setLayoutParams(hl);

            ImageView lock = new ImageView(this);
            lock.setImageResource(locked[i] ? R.drawable.ic_lock : R.drawable.ic_lock_open);
            lock.setImageTintList(ColorStateList.valueOf(on));
            lock.setAlpha(locked[i] ? 1f : 0.55f);
            lock.setPadding(dp(12), dp(12), dp(12), dp(12));
            lock.setContentDescription(getString(R.string.lock));
            FrameLayout.LayoutParams ll = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER_VERTICAL | Gravity.END);
            ll.setMarginEnd(dp(10));
            lock.setLayoutParams(ll);
            lock.setOnClickListener(v -> {
                locked[index] = !locked[index];
                renderPalette();
                savePaletteState();
            });

            cell.addView(hex);
            cell.addView(lock);
            box.addView(cell);
        }
    }

    private void savePalette() {
        long[] p = new long[6];
        p[0] = System.currentTimeMillis();
        for (int i = 0; i < 5; i++) p[i + 1] = palette[i];
        saved.add(0, p);
        storeSaved();
        renderSaved();
        Snackbar.make(findViewById(R.id.main), R.string.saved, Snackbar.LENGTH_SHORT)
                .setAnchorView(R.id.nav).show();
    }

    // ================================================================ saved

    private void loadSaved() {
        saved.clear();
        try {
            JSONArray a = new JSONArray(prefs.getString("saved", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONArray p = a.getJSONArray(i);
                long[] v = new long[6];
                for (int k = 0; k < 6; k++) v[k] = p.getLong(k);
                saved.add(v);
            }
        } catch (Exception ignored) {
        }
    }

    private void storeSaved() {
        JSONArray a = new JSONArray();
        for (long[] p : saved) {
            JSONArray v = new JSONArray();
            for (long x : p) v.put(x);
            a.put(v);
        }
        prefs.edit().putString("saved", a.toString()).apply();
    }

    private void renderSaved() {
        LinearLayout list = findViewById(R.id.saved_list);
        list.removeAllViews();
        findViewById(R.id.saved_empty).setVisibility(saved.isEmpty() ? View.VISIBLE : View.GONE);
        SimpleDateFormat f = new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault());
        for (final long[] p : saved) {
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.bg_card);
            card.setPadding(dp(14), dp(14), dp(14), dp(10));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.setMargins(dp(16), dp(12), dp(16), 0);
            card.setLayoutParams(lp);

            LinearLayout strip = new LinearLayout(this);
            strip.setLayoutParams(new LinearLayout.LayoutParams(-1, dp(64)));
            for (int i = 1; i <= 5; i++) {
                View sw = new View(this);
                sw.setLayoutParams(new LinearLayout.LayoutParams(0, -1, 1f));
                GradientDrawable d = new GradientDrawable();
                float r = dp(14);
                float left = i == 1 ? r : 0, right = i == 5 ? r : 0;
                d.setCornerRadii(new float[]{left, left, right, right, right, right, left, left});
                d.setColor((int) p[i]);
                sw.setBackground(d);
                strip.addView(sw);
            }

            LinearLayout bottom = new LinearLayout(this);
            bottom.setGravity(Gravity.CENTER_VERTICAL);
            bottom.setPadding(0, dp(8), 0, 0);
            TextView date = text(f.format(new Date(p[0])), R.style.TextAppearance_App_BodySmall, R.color.c_onSurfaceVariant);
            date.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            ImageView share = new ImageView(this);
            share.setImageResource(R.drawable.ic_share);
            share.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.c_onSurfaceVariant)));
            share.setPadding(dp(10), dp(10), dp(10), dp(10));
            share.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
            share.setContentDescription(getString(R.string.share));
            share.setOnClickListener(v -> share(p));
            ImageView del = new ImageView(this);
            del.setImageResource(R.drawable.ic_delete);
            del.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.c_onSurfaceVariant)));
            del.setPadding(dp(10), dp(10), dp(10), dp(10));
            del.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
            del.setOnClickListener(v -> {
                final int index = saved.indexOf(p);
                saved.remove(p);
                storeSaved();
                renderSaved();
                Snackbar.make(findViewById(R.id.main), R.string.deleted, Snackbar.LENGTH_LONG)
                        .setAnchorView(R.id.nav)
                        .setAction(R.string.undo, x -> {
                            saved.add(Math.max(0, Math.min(index, saved.size())), p);
                            storeSaved();
                            renderSaved();
                        }).show();
            });
            bottom.addView(date);
            bottom.addView(share);
            bottom.addView(del);

            card.addView(strip);
            card.addView(bottom);
            card.setOnClickListener(v -> {
                for (int i = 0; i < 5; i++) {
                    palette[i] = (int) p[i + 1];
                    locked[i] = true;
                }
                renderPalette();
                savePaletteState();
                ((BottomNavigationView) findViewById(R.id.nav)).setSelectedItemId(R.id.nav_generate);
            });
            list.addView(card);
        }
    }

    private void share(long[] p) {
        StringBuilder sb = new StringBuilder("My palette from Color Studio:\n");
        for (int i = 1; i <= 5; i++) sb.append(ColorMath.hex((int) p[i])).append('\n');
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(send, getString(R.string.share)));
    }

    // ================================================================ helpers

    private TextView text(String s, int style, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextAppearance(style);
        t.setTextColor(ContextCompat.getColor(this, color));
        return t;
    }

    private int outValue() {
        android.util.TypedValue tv = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
        return tv.resourceId;
    }

    private void copy(String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("color", text));
        Toast.makeText(this, getString(R.string.copied, text), Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
