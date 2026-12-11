package com.kodrix.inventory;

import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

public class MainActivity extends AppCompatActivity {

    private static final String[] CURRENCIES = {"৳", "$", "€", "£", "₹", "RM", "¥"};
    private static final String ALL = "\u0000all", LOW = "\u0000low";
    private static final int[] BADGE_COLORS = {0xFFEA580C, 0xFF2563EB, 0xFF059669, 0xFF7C3AED, 0xFFDB2777, 0xFF0891B2, 0xFFCA8A04};

    private ProductStore store;
    private SharedPreferences prefs;
    private final List<Product> products = new ArrayList<>();
    private final List<Product> shown = new ArrayList<>();
    private String filter = ALL;
    private String query = "";
    private ProductAdapter adapter;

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

        store = new ProductStore(this);
        prefs = getSharedPreferences("inventory", MODE_PRIVATE);
        boolean first = !store.exists();
        products.addAll(store.load());
        if (first) addExamples();

        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProductAdapter();
        list.setAdapter(adapter);

        ((EditText) findViewById(R.id.search)).addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                query = s.toString().trim();
                applyFilter();
            }
        });

        final ExtendedFloatingActionButton fab = findViewById(R.id.fab);
        fab.setOnClickListener(v -> openEditor(null));
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (dy > 6) fab.shrink();
                else if (dy < -6) fab.extend();
            }
        });
        findViewById(R.id.btn_settings).setOnClickListener(v -> showSettings());
        refreshAll();
    }

    // ---------------------------------------------------------------- screen

    private void refreshAll() {
        renderStats();
        buildFilters();
        applyFilter();
    }

    private String currency() {
        return prefs.getString("currency", "৳");
    }

    private String money(double v) {
        return currency() + new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.US)).format(v);
    }

    private void renderStats() {
        int units = 0, low = 0;
        double value = 0;
        for (Product p : products) {
            units += p.qty;
            value += p.qty * p.cost;
            if (p.isLow()) low++;
        }
        GridLayout grid = findViewById(R.id.stats);
        grid.removeAllViews();
        addStat(grid, String.valueOf(products.size()), "Items", R.color.c_onSurface);
        addStat(grid, String.valueOf(units), "Units in stock", R.color.c_onSurface);
        addStat(grid, money(value), "Stock value", R.color.c_primary);
        addStat(grid, String.valueOf(low), "Low stock", low > 0 ? R.color.stock_low : R.color.stock_ok);
    }

    private void addStat(GridLayout grid, String value, String label, int color) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_stat);
        box.setPadding(dp(16), dp(12), dp(16), dp(12));
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        box.setLayoutParams(lp);
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextAppearance(R.style.TextAppearance_App_TitleLarge);
        v.setTextColor(ContextCompat.getColor(this, color));
        v.setMaxLines(1);
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextAppearance(R.style.TextAppearance_App_BodySmall);
        l.setTextColor(ContextCompat.getColor(this, R.color.c_onSurfaceVariant));
        box.addView(v);
        box.addView(l);
        grid.addView(box);
    }

    private TreeSet<String> categories() {
        TreeSet<String> set = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for (Product p : products) if (!p.category.trim().isEmpty()) set.add(p.category.trim());
        return set;
    }

    private void buildFilters() {
        ChipGroup group = findViewById(R.id.filters);
        group.removeAllViews();
        TreeSet<String> cats = categories();
        if (!filter.equals(ALL) && !filter.equals(LOW) && !cats.contains(filter)) filter = ALL;
        addFilterChip(group, getString(R.string.all), ALL);
        addFilterChip(group, "⚠ " + getString(R.string.low_stock), LOW);
        for (String c : cats) addFilterChip(group, c, c);
    }

    private void addFilterChip(ChipGroup group, String label, final String key) {
        Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, group, false);
        chip.setText(label);
        chip.setId(View.generateViewId());
        chip.setChecked(key.equals(filter));
        chip.setOnClickListener(v -> {
            filter = key;
            applyFilter();
        });
        group.addView(chip);
    }

    private void applyFilter() {
        shown.clear();
        for (Product p : products) {
            if (filter.equals(LOW) && !p.isLow()) continue;
            if (!filter.equals(ALL) && !filter.equals(LOW) && !p.category.trim().equalsIgnoreCase(filter)) continue;
            if (!query.isEmpty() && !p.matches(query)) continue;
            shown.add(p);
        }
        Collections.sort(shown, (a, b) -> {
            if (a.isLow() != b.isLow()) return a.isLow() ? -1 : 1;
            return a.name.compareToIgnoreCase(b.name);
        });
        adapter.notifyDataSetChanged();
        findViewById(R.id.empty).setVisibility(products.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void changeStock(Product p, int delta) {
        if (delta == 0) return;
        boolean wasLow = p.isLow();
        p.adjust(delta);
        store.save(products);
        renderStats();
        int pos = shown.indexOf(p);
        if (wasLow != p.isLow() || pos < 0) applyFilter();
        else adapter.notifyItemChanged(pos);
    }

    private void askAdjust(final Product p) {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_adjust, null);
        final TextInputEditText amount = v.findViewById(R.id.in_amount);
        new MaterialAlertDialogBuilder(this)
                .setTitle(getString(R.string.adjust_title) + " · " + p.name)
                .setView(v)
                .setNeutralButton(R.string.cancel, null)
                .setNegativeButton(R.string.remove_stock, (d, w) -> changeStock(p, -parseInt(amount)))
                .setPositiveButton(R.string.add_stock, (d, w) -> changeStock(p, parseInt(amount)))
                .show();
        amount.requestFocus();
    }

    // ---------------------------------------------------------------- list

    private class ProductAdapter extends RecyclerView.Adapter<ProductAdapter.Holder> {

        class Holder extends RecyclerView.ViewHolder {
            final TextView badge, name, sub, low, qty, unit;
            final View minus, plus, qtyBox;

            Holder(View v) {
                super(v);
                badge = v.findViewById(R.id.badge);
                name = v.findViewById(R.id.name);
                sub = v.findViewById(R.id.sub);
                low = v.findViewById(R.id.low);
                qty = v.findViewById(R.id.qty);
                unit = v.findViewById(R.id.unit);
                minus = v.findViewById(R.id.minus);
                plus = v.findViewById(R.id.plus);
                qtyBox = v.findViewById(R.id.qty_box);
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_product, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull final Holder h, int position) {
            final Product p = shown.get(position);
            int color = BADGE_COLORS[Math.abs(p.category.toLowerCase().hashCode()) % BADGE_COLORS.length];
            h.badge.setText(initials(p.name));
            h.badge.setTextColor(color);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(14));
            bg.setColor(ColorUtils.setAlphaComponent(color, 36));
            h.badge.setBackground(bg);

            h.name.setText(p.name);
            List<String> parts = new ArrayList<>();
            if (!p.sku.isEmpty()) parts.add(p.sku);
            if (!p.category.isEmpty()) parts.add(p.category);
            parts.add(money(p.price));
            h.sub.setText(android.text.TextUtils.join(" · ", parts));
            h.low.setVisibility(p.isLow() ? View.VISIBLE : View.GONE);
            h.low.setText(p.qty == 0 ? "Out of stock" : getString(R.string.low_stock));
            h.qty.setText(String.valueOf(p.qty));
            h.qty.setTextColor(ContextCompat.getColor(MainActivity.this, p.isLow() ? R.color.stock_low : R.color.c_onSurface));
            h.unit.setText(p.unit);

            h.minus.setOnClickListener(v -> changeStock(p, -1));
            h.plus.setOnClickListener(v -> changeStock(p, 1));
            h.qtyBox.setOnClickListener(v -> askAdjust(p));
            h.itemView.setOnClickListener(v -> openEditor(p));
        }

        @Override
        public int getItemCount() {
            return shown.size();
        }
    }

    // ---------------------------------------------------------------- editor

    private void openEditor(final Product existing) {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = LayoutInflater.from(this).inflate(R.layout.sheet_item, null);
        sheet.setContentView(v);
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        sheet.getBehavior().setSkipCollapsed(true);

        ((TextView) v.findViewById(R.id.sheet_title)).setText(existing == null ? R.string.new_item : R.string.edit_item);
        final TextInputLayout nameLayout = v.findViewById(R.id.name_layout);
        final TextInputEditText name = v.findViewById(R.id.in_name);
        final TextInputEditText sku = v.findViewById(R.id.in_sku);
        final MaterialAutoCompleteTextView category = v.findViewById(R.id.in_category);
        final TextInputEditText qty = v.findViewById(R.id.in_qty);
        final TextInputEditText cost = v.findViewById(R.id.in_cost);
        final TextInputEditText price = v.findViewById(R.id.in_price);
        final TextInputEditText low = v.findViewById(R.id.in_low);
        final TextInputEditText note = v.findViewById(R.id.in_note);
        ((TextInputLayout) v.findViewById(R.id.cost_layout)).setPrefixText(currency());
        ((TextInputLayout) v.findViewById(R.id.price_layout)).setPrefixText(currency());
        category.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>(categories())));

        final String[] unit = {existing == null ? "pcs" : existing.unit};
        ChipGroup units = v.findViewById(R.id.units);
        for (final String u : Product.UNITS) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, units, false);
            chip.setText(u);
            chip.setId(View.generateViewId());
            chip.setChecked(u.equals(unit[0]));
            chip.setOnClickListener(x -> unit[0] = u);
            units.addView(chip);
        }

        DecimalFormat plain = new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.US));
        if (existing != null) {
            name.setText(existing.name);
            sku.setText(existing.sku);
            category.setText(existing.category, false);
            qty.setText(String.valueOf(existing.qty));
            cost.setText(existing.cost > 0 ? plain.format(existing.cost) : "");
            price.setText(existing.price > 0 ? plain.format(existing.price) : "");
            low.setText(String.valueOf(existing.low));
            note.setText(existing.note);
            showHistory(v, existing);
        } else {
            low.setText("5");
            if (!filter.equals(ALL) && !filter.equals(LOW)) category.setText(filter, false);
        }

        v.findViewById(R.id.btn_save).setOnClickListener(x -> {
            String n = String.valueOf(name.getText()).trim();
            if (n.isEmpty()) {
                nameLayout.setError(getString(R.string.name_required));
                return;
            }
            Product p = existing == null ? new Product() : existing;
            int newQty = parseInt(qty);
            if (existing == null) {
                p.id = System.currentTimeMillis();
                p.qty = 0;
                products.add(p);
            }
            if (newQty != p.qty) p.adjust(newQty - p.qty);
            p.name = n;
            p.sku = String.valueOf(sku.getText()).trim();
            p.category = category.getText().toString().trim();
            p.unit = unit[0];
            p.cost = parseDouble(cost);
            p.price = parseDouble(price);
            p.low = parseInt(low);
            p.note = String.valueOf(note.getText()).trim();
            store.save(products);
            refreshAll();
            sheet.dismiss();
        });

        View delete = v.findViewById(R.id.btn_delete);
        delete.setVisibility(existing == null ? View.GONE : View.VISIBLE);
        delete.setOnClickListener(x -> {
            sheet.dismiss();
            if (existing == null) return;
            final int index = products.indexOf(existing);
            products.remove(existing);
            store.save(products);
            refreshAll();
            Snackbar.make(findViewById(R.id.main), R.string.deleted, Snackbar.LENGTH_LONG)
                    .setAnchorView(R.id.fab)
                    .setAction(R.string.undo, y -> {
                        products.add(Math.max(0, Math.min(index, products.size())), existing);
                        store.save(products);
                        refreshAll();
                    }).show();
        });

        if (existing == null) name.requestFocus();
        sheet.show();
    }

    private void showHistory(View sheet, Product p) {
        if (p.moves.isEmpty()) return;
        sheet.findViewById(R.id.history_box).setVisibility(View.VISIBLE);
        LinearLayout box = sheet.findViewById(R.id.history);
        int n = Math.min(6, p.moves.size());
        for (int i = 0; i < n; i++) {
            long[] m = p.moves.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setPadding(0, dp(6), 0, dp(6));
            TextView when = new TextView(this);
            when.setText(DateUtils.getRelativeTimeSpanString(m[0], System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS));
            when.setTextAppearance(R.style.TextAppearance_App_BodySmall);
            when.setTextColor(ContextCompat.getColor(this, R.color.c_onSurfaceVariant));
            when.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            TextView delta = new TextView(this);
            delta.setText((m[1] > 0 ? "+" : "") + m[1] + " " + p.unit);
            delta.setTextAppearance(R.style.TextAppearance_App_LabelLarge);
            delta.setTextColor(ContextCompat.getColor(this, m[1] > 0 ? R.color.stock_ok : R.color.stock_low));
            row.addView(when);
            row.addView(delta);
            box.addView(row);
        }
    }

    // ---------------------------------------------------------------- settings

    private void showSettings() {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = LayoutInflater.from(this).inflate(R.layout.sheet_settings, null);
        sheet.setContentView(v);
        ChipGroup group = v.findViewById(R.id.currencies);
        for (final String c : CURRENCIES) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, group, false);
            chip.setText(c);
            chip.setId(View.generateViewId());
            chip.setChecked(c.equals(currency()));
            chip.setOnClickListener(x -> prefs.edit().putString("currency", c).apply());
            group.addView(chip);
        }
        v.findViewById(R.id.btn_export).setOnClickListener(x -> exportCsv());
        v.findViewById(R.id.btn_done).setOnClickListener(x -> sheet.dismiss());
        sheet.setOnDismissListener(d -> refreshAll());
        sheet.show();
    }

    private void exportCsv() {
        StringBuilder sb = new StringBuilder("Name,SKU,Category,Quantity,Unit,Cost,Price,Low stock at\n");
        for (Product p : products) {
            sb.append(csv(p.name)).append(',').append(csv(p.sku)).append(',').append(csv(p.category)).append(',')
                    .append(p.qty).append(',').append(p.unit).append(',').append(p.cost).append(',')
                    .append(p.price).append(',').append(p.low).append('\n');
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/csv");
        send.putExtra(Intent.EXTRA_SUBJECT, "Inventory");
        send.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(send, getString(R.string.export)));
    }

    private static String csv(String s) {
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }

    // ---------------------------------------------------------------- helpers

    private static String initials(String name) {
        String[] w = name.trim().split("\\s+");
        if (w.length == 0 || w[0].isEmpty()) return "?";
        String s = w.length > 1 && !w[1].isEmpty() ? "" + w[0].charAt(0) + w[1].charAt(0) : w[0].substring(0, Math.min(2, w[0].length()));
        return s.toUpperCase(Locale.getDefault());
    }

    private static int parseInt(TextInputEditText e) {
        try {
            return Integer.parseInt(String.valueOf(e.getText()).trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static double parseDouble(TextInputEditText e) {
        try {
            return Double.parseDouble(String.valueOf(e.getText()).trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void addExamples() {
        Object[][] rows = {
                {"Notebook A5", "NB-A5", "Stationery", 42, "pcs", 45.0, 70.0, 10},
                {"Gel pen (blue)", "PEN-BL", "Stationery", 6, "pcs", 12.0, 20.0, 15},
                {"Rice (miniket)", "RC-MK", "Grocery", 18, "kg", 68.0, 78.0, 20},
                {"Mineral water 1L", "WTR-1L", "Drinks", 0, "pcs", 15.0, 20.0, 12},
                {"USB-C cable", "USB-C1", "Electronics", 25, "pcs", 120.0, 220.0, 5},
        };
        long now = System.currentTimeMillis();
        for (int i = 0; i < rows.length; i++) {
            Product p = new Product();
            p.id = now + i;
            p.name = (String) rows[i][0];
            p.sku = (String) rows[i][1];
            p.category = (String) rows[i][2];
            p.qty = (Integer) rows[i][3];
            p.unit = (String) rows[i][4];
            p.cost = (Double) rows[i][5];
            p.price = (Double) rows[i][6];
            p.low = (Integer) rows[i][7];
            products.add(p);
        }
        store.save(products);
    }
}
