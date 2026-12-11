package com.kodrix.currency;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;

import java.math.BigDecimal;
import java.math.MathContext;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private interface OnCode {
        void pick(String code);
    }

    private SharedPreferences prefs;
    private Rates rates;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private String from, to;
    private final List<String> quick = new ArrayList<>();
    private EditText input;
    private TextView status;
    private boolean lastFailed = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        prefs = getSharedPreferences("currency", MODE_PRIVATE);
        rates = new Rates(prefs);
        from = prefs.getString("from", "USD");
        to = prefs.getString("to", "BDT");
        readQuick();

        input = findViewById(R.id.input);
        status = findViewById(R.id.status);
        input.setText(prefs.getString("amount", "1"));
        input.setSelection(input.getText().length());
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                render();
            }
        });

        findViewById(R.id.from).setOnClickListener(v -> pick(code -> {
            from = code;
            render();
        }));
        findViewById(R.id.to).setOnClickListener(v -> pick(code -> {
            to = code;
            render();
        }));
        findViewById(R.id.swap).setOnClickListener(v -> {
            String t = from;
            from = to;
            to = t;
            v.setRotation(0f);
            v.animate().rotation(180f).setDuration(260).start();
            render();
        });
        findViewById(R.id.copy).setOnClickListener(v -> copy(((TextView) findViewById(R.id.result)).getText().toString()));
        findViewById(R.id.btn_refresh).setOnClickListener(v -> refresh());
        findViewById(R.id.btn_add).setOnClickListener(v -> pick(code -> {
            if (!quick.contains(code)) quick.add(code);
            writeQuick();
            render();
        }));
        status.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Rates.SOURCE_URL))));

        render();
        if (rates.stale()) refresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        prefs.edit().putString("from", from).putString("to", to).putString("amount", input.getText().toString()).apply();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }

    // ---------------------------------------------------------------- rates

    private void refresh() {
        findViewById(R.id.loading).setVisibility(View.VISIBLE);
        findViewById(R.id.btn_refresh).setEnabled(false);
        status.setText(R.string.loading);
        io.execute(() -> {
            boolean ok;
            try {
                rates.download();
                ok = true;
            } catch (Exception e) {
                ok = false;
            }
            final boolean success = ok;
            main.post(() -> {
                if (isFinishing()) return;
                lastFailed = !success;
                findViewById(R.id.loading).setVisibility(View.GONE);
                findViewById(R.id.btn_refresh).setEnabled(true);
                render();
            });
        });
    }

    // ---------------------------------------------------------------- screen

    private void render() {
        String[] f = Currencies.find(from), t = Currencies.find(to);
        ((TextView) findViewById(R.id.from)).setText(f[2] + "  " + f[0] + "  ▾");
        ((TextView) findViewById(R.id.to)).setText(t[2] + "  " + t[0] + "  ▾");
        ((TextView) findViewById(R.id.from_name)).setText(f[1]);

        if (!rates.has()) {
            status.setText(lastFailed ? getString(R.string.no_rates) : getString(R.string.loading));
            ((TextView) findViewById(R.id.result)).setText("—");
            ((TextView) findViewById(R.id.rate)).setText(t[1]);
            renderQuick(0);
            return;
        }
        String when = DateUtils.getRelativeTimeSpanString(rates.updatedMillis(), System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS).toString();
        status.setText((lastFailed ? getString(R.string.offline) + " " : "") + "Updated " + when + " · " + getString(R.string.source));

        double amount = amount();
        double result = rates.convert(amount, from, to);
        ((TextView) findViewById(R.id.result)).setText(format(result));
        ((TextView) findViewById(R.id.rate)).setText("1 " + from + " = " + format(rates.convert(1, from, to)) + " " + to + " · " + t[1]);
        renderQuick(amount);
    }

    private void renderQuick(double amount) {
        LinearLayout box = findViewById(R.id.quick);
        box.removeAllViews();
        for (final String code : quick) {
            if (code.equals(from)) continue;
            String[] c = Currencies.find(code);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setBackgroundResource(R.drawable.bg_row);
            row.setPadding(dp(16), dp(12), dp(16), dp(12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(6);
            row.setLayoutParams(lp);
            TextView flag = new TextView(this);
            flag.setText(c[2]);
            flag.setTextSize(24);
            LinearLayout mid = new LinearLayout(this);
            mid.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(0, -2, 1f);
            ml.setMarginStart(dp(12));
            mid.setLayoutParams(ml);
            mid.addView(text(c[0], R.style.TextAppearance_App_TitleSmall, R.color.c_onSurface));
            mid.addView(text(c[1], R.style.TextAppearance_App_BodySmall, R.color.c_onSurfaceVariant));
            TextView value = text(rates.has() ? format(rates.convert(amount, from, code)) : "—",
                    R.style.TextAppearance_App_TitleMedium, R.color.c_onSurface);
            row.addView(flag);
            row.addView(mid);
            row.addView(value);
            row.setOnClickListener(v -> {
                to = code;
                render();
            });
            row.setOnLongClickListener(v -> {
                quick.remove(code);
                writeQuick();
                render();
                return true;
            });
            box.addView(row);
        }
    }

    private void pick(final OnCode onCode) {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_pick, null);
        final EditText search = v.findViewById(R.id.search);
        final ListView list = v.findViewById(R.id.list);
        final List<String[]> shown = new ArrayList<>();
        final List<String> labels = new ArrayList<>();
        final ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels);
        list.setAdapter(adapter);
        final Runnable filter = () -> {
            String q = search.getText().toString().trim().toLowerCase(Locale.ROOT);
            shown.clear();
            labels.clear();
            for (String[] c : Currencies.ALL) {
                if (rates.has() && !rates.knows(c[0])) continue;
                if (!q.isEmpty() && !c[0].toLowerCase(Locale.ROOT).contains(q) && !c[1].toLowerCase(Locale.ROOT).contains(q)) continue;
                shown.add(c);
                labels.add(c[2] + "   " + c[0] + "  ·  " + c[1]);
            }
            adapter.notifyDataSetChanged();
        };
        filter.run();
        final AlertDialog dialog = new MaterialAlertDialogBuilder(this).setTitle(R.string.choose).setView(v).show();
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                filter.run();
            }
        });
        list.setOnItemClickListener((parent, view, position, id) -> {
            onCode.pick(shown.get(position)[0]);
            dialog.dismiss();
        });
    }

    // ---------------------------------------------------------------- helpers

    private double amount() {
        try {
            return Double.parseDouble(input.getText().toString().trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String format(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "—";
        if (v == 0) return "0";
        int digits = Math.abs(v) >= 1 ? 2 : 6;
        BigDecimal b = new BigDecimal(v);
        if (Math.abs(v) < 1) b = b.round(new MathContext(4));
        else b = b.setScale(digits, BigDecimal.ROUND_HALF_UP);
        DecimalFormat df = new DecimalFormat(Math.abs(v) >= 1 ? "#,##0.00" : "0.######", DecimalFormatSymbols.getInstance(Locale.US));
        return df.format(b);
    }

    private void readQuick() {
        quick.clear();
        try {
            JSONArray a = new JSONArray(prefs.getString("quick", "[\"BDT\",\"EUR\",\"GBP\",\"INR\",\"MYR\",\"SAR\",\"AED\"]"));
            for (int i = 0; i < a.length(); i++) quick.add(a.getString(i));
        } catch (Exception ignored) {
        }
    }

    private void writeQuick() {
        JSONArray a = new JSONArray();
        for (String s : quick) a.put(s);
        prefs.edit().putString("quick", a.toString()).apply();
    }

    private TextView text(String s, int style, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextAppearance(style);
        t.setTextColor(ContextCompat.getColor(this, color));
        return t;
    }

    private void copy(String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("amount", text.replace(",", "")));
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
