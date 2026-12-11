package com.kodrix.pos;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private static final String[] CURRENCIES = {"৳", "$", "€", "£", "₹", "RM", "¥"};
    private static final String[] EMOJI = {"☕", "🍵", "🥤", "🧃", "💧", "🍔", "🍟", "🌭", "🥪", "🍕", "🍰", "🍩",
            "🍪", "🍦", "🍎", "🍌", "🥗", "🍜", "🍚", "🧁", "🥐", "🛍️", "📦", "⭐"};
    private static final int[] DISCOUNTS = {0, 5, 10, 15, 20};

    private Data data;
    private SharedPreferences prefs;
    private List<Data.Product> products = new ArrayList<>();
    private final List<Data.Product> shown = new ArrayList<>();
    /** product id → quantity in the cart, in the order added */
    private final Map<Long, Integer> cart = new LinkedHashMap<>();
    private int discount = 0;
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

        data = new Data(this);
        prefs = data.prefs();
        if (!data.hasProducts()) addExamples();
        products = data.products();

        RecyclerView grid = findViewById(R.id.grid);
        grid.setLayoutManager(new GridLayoutManager(this, 3));
        adapter = new ProductAdapter();
        grid.setAdapter(adapter);

        ((EditText) findViewById(R.id.search)).addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                query = s.toString().trim().toLowerCase(Locale.getDefault());
                applyFilter();
            }
        });

        buildTabs();
        findViewById(R.id.cart_bar).setOnClickListener(v -> showCart());
        findViewById(R.id.btn_settings).setOnClickListener(v -> showSettings());
        applyFilter();
        updateCartBar();
    }

    // ---------------------------------------------------------------- tabs

    private void buildTabs() {
        ChipGroup tabs = findViewById(R.id.tabs);
        int[] labels = {R.string.sell, R.string.sales};
        for (int i = 0; i < 2; i++) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, tabs, false);
            chip.setText(labels[i]);
            chip.setId(View.generateViewId());
            chip.setChecked(i == 0);
            final boolean sales = i == 1;
            chip.setOnClickListener(v -> showPage(sales));
            tabs.addView(chip);
        }
    }

    private void showPage(boolean sales) {
        findViewById(R.id.page_sell).setVisibility(sales ? View.GONE : View.VISIBLE);
        findViewById(R.id.page_sales).setVisibility(sales ? View.VISIBLE : View.GONE);
        if (sales) renderSales();
        updateCartBar();
    }

    // ---------------------------------------------------------------- money

    private String currency() {
        return prefs.getString("currency", "৳");
    }

    private double taxPct() {
        return Double.longBitsToDouble(prefs.getLong("tax", Double.doubleToLongBits(0)));
    }

    private String shopName() {
        return prefs.getString("shop", "My Shop");
    }

    private String money(double v) {
        return currency() + new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.US)).format(v);
    }

    // ---------------------------------------------------------------- sell

    private void applyFilter() {
        shown.clear();
        for (Data.Product p : products) if (query.isEmpty() || p.name.toLowerCase(Locale.getDefault()).contains(query)) shown.add(p);
        adapter.notifyDataSetChanged();
    }

    private Data.Product find(long id) {
        for (Data.Product p : products) if (p.id == id) return p;
        return null;
    }

    private void addToCart(Data.Product p, int delta) {
        Integer q = cart.get(p.id);
        int n = (q == null ? 0 : q) + delta;
        if (n <= 0) cart.remove(p.id);
        else cart.put(p.id, n);
        adapter.notifyDataSetChanged();
        updateCartBar();
    }

    private Data.Sale currentSale() {
        Data.Sale s = new Data.Sale();
        for (Map.Entry<Long, Integer> e : cart.entrySet()) {
            Data.Product p = find(e.getKey());
            if (p == null) continue;
            Data.Line l = new Data.Line();
            l.name = p.name;
            l.emoji = p.emoji;
            l.price = p.price;
            l.qty = e.getValue();
            s.lines.add(l);
        }
        s.discountPct = discount;
        s.taxPct = taxPct();
        return s;
    }

    private void updateCartBar() {
        View bar = findViewById(R.id.cart_bar);
        boolean selling = findViewById(R.id.page_sell).getVisibility() == View.VISIBLE;
        if (cart.isEmpty() || !selling) {
            bar.setVisibility(View.GONE);
            return;
        }
        Data.Sale s = currentSale();
        bar.setVisibility(View.VISIBLE);
        ((TextView) findViewById(R.id.cart_count)).setText(s.items() + (s.items() == 1 ? " item" : " items"));
        ((TextView) findViewById(R.id.cart_total)).setText(money(s.total()));
    }

    private class ProductAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private static final int ADD = 1;

        @Override
        public int getItemViewType(int position) {
            return position == shown.size() ? ADD : 0;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_product, parent, false);
            return new RecyclerView.ViewHolder(v) {
            };
        }

        @Override
        public void onBindViewHolder(@NonNull RecyclerView.ViewHolder h, int position) {
            View v = h.itemView;
            TextView emoji = v.findViewById(R.id.emoji);
            TextView name = v.findViewById(R.id.name);
            TextView price = v.findViewById(R.id.price);
            TextView count = v.findViewById(R.id.count);
            View card = v.findViewById(R.id.card);
            if (getItemViewType(position) == ADD) {
                emoji.setText("＋");
                emoji.setTextColor(ContextCompat.getColor(MainActivity.this, R.color.c_primary));
                name.setText(R.string.new_product);
                price.setText("");
                count.setVisibility(View.GONE);
                card.setOnClickListener(x -> editProduct(null));
                card.setOnLongClickListener(null);
                return;
            }
            final Data.Product p = shown.get(position);
            emoji.setText(p.emoji);
            emoji.setTextColor(ContextCompat.getColor(MainActivity.this, R.color.c_onSurface));
            name.setText(p.name);
            price.setText(money(p.price));
            Integer q = cart.get(p.id);
            count.setVisibility(q == null ? View.GONE : View.VISIBLE);
            if (q != null) count.setText(String.valueOf(q));
            card.setOnClickListener(x -> {
                x.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                x.animate().scaleX(0.93f).scaleY(0.93f).setDuration(70)
                        .withEndAction(() -> x.animate().scaleX(1f).scaleY(1f).setDuration(110).start()).start();
                addToCart(p, 1);
            });
            card.setOnLongClickListener(x -> {
                editProduct(p);
                return true;
            });
        }

        @Override
        public int getItemCount() {
            return shown.size() + 1;
        }
    }

    // ---------------------------------------------------------------- cart

    private void showCart() {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        final View v = LayoutInflater.from(this).inflate(R.layout.sheet_cart, null);
        sheet.setContentView(v);
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        sheet.getBehavior().setSkipCollapsed(true);

        final Runnable[] render = new Runnable[1];
        render[0] = () -> {
            if (cart.isEmpty()) {
                sheet.dismiss();
                return;
            }
            LinearLayout lines = v.findViewById(R.id.lines);
            lines.removeAllViews();
            for (final Map.Entry<Long, Integer> e : new ArrayList<>(cart.entrySet())) {
                final Data.Product p = find(e.getKey());
                if (p == null) continue;
                LinearLayout row = new LinearLayout(this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(0, dp(8), 0, dp(8));
                TextView em = new TextView(this);
                em.setText(p.emoji);
                em.setTextSize(24);
                em.setLayoutParams(new LinearLayout.LayoutParams(dp(42), -2));
                LinearLayout mid = new LinearLayout(this);
                mid.setOrientation(LinearLayout.VERTICAL);
                mid.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
                mid.addView(text(p.name, R.style.TextAppearance_App_TitleSmall, R.color.c_onSurface));
                mid.addView(text(money(p.price) + " × " + e.getValue() + " = " + money(p.price * e.getValue()),
                        R.style.TextAppearance_App_BodySmall, R.color.c_onSurfaceVariant));
                MaterialButton minus = roundButton(R.drawable.ic_remove);
                minus.setOnClickListener(x -> {
                    addToCart(p, -1);
                    render[0].run();
                });
                TextView qty = text(String.valueOf(e.getValue()), R.style.TextAppearance_App_TitleMedium, R.color.c_onSurface);
                qty.setGravity(Gravity.CENTER);
                qty.setLayoutParams(new LinearLayout.LayoutParams(dp(36), -2));
                MaterialButton plus = roundButton(R.drawable.ic_add);
                plus.setOnClickListener(x -> {
                    addToCart(p, 1);
                    render[0].run();
                });
                row.addView(em);
                row.addView(mid);
                row.addView(minus);
                row.addView(qty);
                row.addView(plus);
                lines.addView(row);
            }

            Data.Sale s = currentSale();
            LinearLayout totals = v.findViewById(R.id.totals);
            totals.removeAllViews();
            totals.addView(totalRow(getString(R.string.subtotal), money(s.subtotal()), false));
            if (s.discountPct > 0) totals.addView(totalRow(getString(R.string.discount) + " " + Math.round(s.discountPct) + "%", "−" + money(s.discount()), false));
            if (s.taxPct > 0) totals.addView(totalRow(getString(R.string.tax) + " " + trim(s.taxPct) + "%", money(s.tax()), false));
            totals.addView(totalRow(getString(R.string.total), money(s.total()), true));
            ((TextView) v.findViewById(R.id.btn_charge)).setText(getString(R.string.charge, money(s.total())));
        };

        ChipGroup discounts = v.findViewById(R.id.discounts);
        for (final int d : DISCOUNTS) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, discounts, false);
            chip.setText(d == 0 ? "None" : d + "%");
            chip.setId(View.generateViewId());
            chip.setChecked(d == discount);
            chip.setOnClickListener(x -> {
                discount = d;
                render[0].run();
                updateCartBar();
            });
            discounts.addView(chip);
        }
        v.findViewById(R.id.btn_clear).setOnClickListener(x -> {
            cart.clear();
            discount = 0;
            adapter.notifyDataSetChanged();
            updateCartBar();
            sheet.dismiss();
        });
        v.findViewById(R.id.btn_charge).setOnClickListener(x -> {
            sheet.dismiss();
            pay();
        });
        render[0].run();
        sheet.show();
    }

    private void pay() {
        final Data.Sale s = currentSale();
        if (s.lines.isEmpty()) return;
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = LayoutInflater.from(this).inflate(R.layout.sheet_pay, null);
        sheet.setContentView(v);
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);

        final double total = s.total();
        ((TextView) v.findViewById(R.id.pay_total)).setText(getString(R.string.total) + ": " + money(total));
        final TextInputEditText cash = v.findViewById(R.id.in_cash);
        final TextInputLayout cashLayout = v.findViewById(R.id.cash_layout);
        cashLayout.setPrefixText(currency());
        final TextView change = v.findViewById(R.id.change);
        final Runnable update = () -> {
            double paid = parse(cash);
            change.setText(paid >= total ? money(paid - total) : "—");
            cashLayout.setError(null);
        };
        cash.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {
            }

            @Override
            public void onTextChanged(CharSequence c, int a, int b, int d) {
            }

            @Override
            public void afterTextChanged(Editable e) {
                update.run();
            }
        });

        // quick buttons: exact and the next round notes
        ChipGroup quick = v.findViewById(R.id.quick_cash);
        List<Double> amounts = new ArrayList<>();
        amounts.add(total);
        for (int note : new int[]{50, 100, 500, 1000}) {
            double up = Math.ceil(total / note) * note;
            if (up > total && !amounts.contains(up)) amounts.add(up);
        }
        for (final Double a : amounts) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, quick, false);
            chip.setCheckable(false);
            chip.setText(a == total ? getString(R.string.exact) : money(a));
            chip.setOnClickListener(x -> {
                cash.setText(new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.US)).format(a));
                cash.setSelection(cash.getText().length());
            });
            quick.addView(chip);
        }
        update.run();

        v.findViewById(R.id.btn_complete).setOnClickListener(x -> {
            double paid = cash.getText().length() == 0 ? total : parse(cash);
            if (paid < total) {
                cashLayout.setError(getString(R.string.not_enough));
                return;
            }
            s.id = System.currentTimeMillis();
            s.time = s.id;
            s.paid = paid;
            data.addSale(s);
            cart.clear();
            discount = 0;
            adapter.notifyDataSetChanged();
            updateCartBar();
            sheet.dismiss();
            showReceipt(s);
        });
        sheet.show();
    }

    private void showReceipt(final Data.Sale s) {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = LayoutInflater.from(this).inflate(R.layout.sheet_receipt, null);
        sheet.setContentView(v);
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);

        ((TextView) v.findViewById(R.id.r_shop)).setText(shopName());
        ((TextView) v.findViewById(R.id.r_meta)).setText(getString(R.string.receipt) + " #" + String.format(Locale.US, "%05d", s.number)
                + " · " + new SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(new Date(s.time))
                + ", " + DateFormat.getTimeFormat(this).format(new Date(s.time)));
        LinearLayout lines = v.findViewById(R.id.r_lines);
        for (Data.Line l : s.lines) lines.addView(totalRow(l.qty + " × " + l.name, money(l.total()), false));
        LinearLayout totals = v.findViewById(R.id.r_totals);
        totals.addView(totalRow(getString(R.string.subtotal), money(s.subtotal()), false));
        if (s.discountPct > 0) totals.addView(totalRow(getString(R.string.discount), "−" + money(s.discount()), false));
        if (s.taxPct > 0) totals.addView(totalRow(getString(R.string.tax), money(s.tax()), false));
        totals.addView(totalRow(getString(R.string.total), money(s.total()), true));
        totals.addView(totalRow(getString(R.string.paid), money(s.paid), false));
        totals.addView(totalRow(getString(R.string.change), money(Math.max(0, s.paid - s.total())), false));

        v.findViewById(R.id.btn_share).setOnClickListener(x -> shareReceipt(s));
        v.findViewById(R.id.btn_new).setOnClickListener(x -> sheet.dismiss());
        sheet.setOnDismissListener(d -> {
            if (findViewById(R.id.page_sales).getVisibility() == View.VISIBLE) renderSales();
        });
        sheet.show();
    }

    private void shareReceipt(Data.Sale s) {
        StringBuilder sb = new StringBuilder();
        sb.append(shopName()).append('\n');
        sb.append("Receipt #").append(String.format(Locale.US, "%05d", s.number)).append(" · ")
                .append(new SimpleDateFormat("d MMM yyyy HH:mm", Locale.getDefault()).format(new Date(s.time))).append("\n\n");
        for (Data.Line l : s.lines) sb.append(l.qty).append(" × ").append(l.name).append("  ").append(money(l.total())).append('\n');
        sb.append("\nSubtotal  ").append(money(s.subtotal())).append('\n');
        if (s.discountPct > 0) sb.append("Discount  −").append(money(s.discount())).append('\n');
        if (s.taxPct > 0) sb.append("Tax  ").append(money(s.tax())).append('\n');
        sb.append("Total  ").append(money(s.total())).append('\n');
        sb.append("Paid  ").append(money(s.paid)).append('\n');
        sb.append("Change  ").append(money(Math.max(0, s.paid - s.total()))).append("\n\nThank you!");
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(send, getString(R.string.share)));
    }

    // ---------------------------------------------------------------- sales

    private void renderSales() {
        List<Data.Sale> sales = data.sales();
        Calendar today = Calendar.getInstance();
        double total = 0;
        int count = 0;
        for (Data.Sale s : sales) {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(s.time);
            if (c.get(Calendar.YEAR) == today.get(Calendar.YEAR) && c.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)) {
                total += s.total();
                count++;
            }
        }
        ((TextView) findViewById(R.id.today_total)).setText(money(total));
        ((TextView) findViewById(R.id.today_orders)).setText(getString(R.string.orders) + ": " + count);
        ((TextView) findViewById(R.id.today_avg)).setText(getString(R.string.average) + ": " + money(count == 0 ? 0 : total / count));

        LinearLayout list = findViewById(R.id.sales_list);
        list.removeAllViews();
        findViewById(R.id.no_sales).setVisibility(sales.isEmpty() ? View.VISIBLE : View.GONE);
        SimpleDateFormat f = new SimpleDateFormat("d MMM, HH:mm", Locale.getDefault());
        for (int i = sales.size() - 1; i >= 0 && i >= sales.size() - 200; i--) {
            final Data.Sale s = sales.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(20), dp(12), dp(20), dp(12));
            android.util.TypedValue tv = new android.util.TypedValue();
            getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true);
            row.setBackgroundResource(tv.resourceId);
            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            left.addView(text("#" + String.format(Locale.US, "%05d", s.number) + " · " + s.items() + (s.items() == 1 ? " item" : " items"),
                    R.style.TextAppearance_App_TitleSmall, R.color.c_onSurface));
            left.addView(text(f.format(new Date(s.time)), R.style.TextAppearance_App_BodySmall, R.color.c_onSurfaceVariant));
            row.addView(left);
            row.addView(text(money(s.total()), R.style.TextAppearance_App_TitleMedium, R.color.c_primary));
            row.setOnClickListener(x -> showReceipt(s));
            list.addView(row);
        }
    }

    // ---------------------------------------------------------------- products

    private void editProduct(final Data.Product existing) {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = LayoutInflater.from(this).inflate(R.layout.sheet_product, null);
        sheet.setContentView(v);
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        sheet.getBehavior().setSkipCollapsed(true);

        ((TextView) v.findViewById(R.id.sheet_title)).setText(existing == null ? R.string.new_product : R.string.edit_product);
        final TextInputEditText name = v.findViewById(R.id.in_name);
        final TextInputEditText price = v.findViewById(R.id.in_price);
        final TextInputLayout nameLayout = v.findViewById(R.id.name_layout);
        ((TextInputLayout) v.findViewById(R.id.price_layout)).setPrefixText(currency());
        final String[] emoji = {existing == null ? EMOJI[0] : existing.emoji};
        if (existing != null) {
            name.setText(existing.name);
            price.setText(new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.US)).format(existing.price));
        }

        final GridLayout grid = v.findViewById(R.id.emoji_grid);
        final Runnable[] draw = new Runnable[1];
        draw[0] = () -> {
            grid.removeAllViews();
            for (final String e : EMOJI) {
                TextView t = new TextView(this);
                t.setText(e);
                t.setTextSize(22);
                t.setGravity(Gravity.CENTER);
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                        GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
                lp.width = 0;
                lp.height = dp(48);
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                t.setLayoutParams(lp);
                android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
                d.setCornerRadius(dp(14));
                boolean on = e.equals(emoji[0]);
                d.setColor(ContextCompat.getColor(this, on ? R.color.c_primaryContainer : R.color.c_sc));
                if (on) d.setStroke(dp(2), ContextCompat.getColor(this, R.color.c_primary));
                t.setBackground(d);
                t.setOnClickListener(x -> {
                    emoji[0] = e;
                    draw[0].run();
                });
                grid.addView(t);
            }
        };
        draw[0].run();

        v.findViewById(R.id.btn_save).setOnClickListener(x -> {
            String n = String.valueOf(name.getText()).trim();
            double pr = parse(price);
            if (n.isEmpty() || pr <= 0) {
                nameLayout.setError(getString(R.string.name_price_required));
                return;
            }
            Data.Product p = existing;
            if (p == null) {
                p = new Data.Product();
                p.id = System.currentTimeMillis();
                products.add(p);
            }
            p.name = n;
            p.price = pr;
            p.emoji = emoji[0];
            data.saveProducts(products);
            applyFilter();
            updateCartBar();
            sheet.dismiss();
        });
        View delete = v.findViewById(R.id.btn_delete);
        delete.setVisibility(existing == null ? View.GONE : View.VISIBLE);
        delete.setOnClickListener(x -> new MaterialAlertDialogBuilder(this)
                .setTitle(existing == null ? "" : "Delete " + existing.name + "?")
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    products.remove(existing);
                    cart.remove(existing.id);
                    data.saveProducts(products);
                    applyFilter();
                    updateCartBar();
                    sheet.dismiss();
                }).show());
        if (existing == null) name.requestFocus();
        sheet.show();
    }

    // ---------------------------------------------------------------- settings

    private void showSettings() {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = LayoutInflater.from(this).inflate(R.layout.sheet_settings, null);
        sheet.setContentView(v);
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        final TextInputEditText shop = v.findViewById(R.id.in_shop);
        final TextInputEditText tax = v.findViewById(R.id.in_tax);
        shop.setText(shopName());
        if (taxPct() > 0) tax.setText(trim(taxPct()));
        ChipGroup group = v.findViewById(R.id.currencies);
        for (final String c : CURRENCIES) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, group, false);
            chip.setText(c);
            chip.setId(View.generateViewId());
            chip.setChecked(c.equals(currency()));
            chip.setOnClickListener(x -> prefs.edit().putString("currency", c).apply());
            group.addView(chip);
        }
        v.findViewById(R.id.btn_done).setOnClickListener(x -> sheet.dismiss());
        sheet.setOnDismissListener(d -> {
            String s = String.valueOf(shop.getText()).trim();
            double t = Math.max(0, Math.min(100, parse(tax)));
            prefs.edit().putString("shop", s.isEmpty() ? "My Shop" : s)
                    .putLong("tax", Double.doubleToLongBits(t)).apply();
            adapter.notifyDataSetChanged();
            updateCartBar();
            if (findViewById(R.id.page_sales).getVisibility() == View.VISIBLE) renderSales();
        });
        sheet.show();
    }

    // ---------------------------------------------------------------- helpers

    private View totalRow(String label, String value, boolean strong) {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, dp(strong ? 8 : 3), 0, dp(3));
        TextView l = text(label, strong ? R.style.TextAppearance_App_TitleMedium : R.style.TextAppearance_App_BodyMedium,
                strong ? R.color.c_onSurface : R.color.c_onSurfaceVariant);
        l.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        TextView v = text(value, strong ? R.style.TextAppearance_App_TitleLarge : R.style.TextAppearance_App_BodyMedium,
                strong ? R.color.c_primary : R.color.c_onSurface);
        row.addView(l);
        row.addView(v);
        return row;
    }

    private MaterialButton roundButton(int icon) {
        MaterialButton b = (MaterialButton) LayoutInflater.from(this).inflate(R.layout.btn_round, null, false);
        b.setLayoutParams(new LinearLayout.LayoutParams(dp(34), dp(34)));
        b.setIconResource(icon);
        return b;
    }

    private TextView text(String s, int style, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextAppearance(style);
        t.setTextColor(ContextCompat.getColor(this, color));
        return t;
    }

    private static double parse(TextInputEditText e) {
        try {
            return Double.parseDouble(String.valueOf(e.getText()).trim());
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static String trim(double v) {
        return new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.US)).format(v);
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void addExamples() {
        Object[][] rows = {{"Coffee", "☕", 120.0}, {"Tea", "🍵", 40.0}, {"Juice", "🧃", 90.0}, {"Water", "💧", 20.0},
                {"Burger", "🍔", 250.0}, {"Fries", "🍟", 120.0}, {"Sandwich", "🥪", 180.0}, {"Cake slice", "🍰", 150.0},
                {"Donut", "🍩", 80.0}};
        List<Data.Product> list = new ArrayList<>();
        long now = System.currentTimeMillis();
        for (int i = 0; i < rows.length; i++) {
            Data.Product p = new Data.Product();
            p.id = now + i;
            p.name = (String) rows[i][0];
            p.emoji = (String) rows[i][1];
            p.price = (Double) rows[i][2];
            list.add(p);
        }
        data.saveProducts(list);
    }
}
