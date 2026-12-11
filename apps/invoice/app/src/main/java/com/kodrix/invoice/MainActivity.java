package com.kodrix.invoice;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private static final String[] CURRENCIES = {"৳", "$", "€", "£", "₹", "RM", "¥"};
    private static final int ALL = 0, UNPAID = 1, PAID = 2;

    private Store store;
    private List<Invoice> invoices = new ArrayList<>();
    private boolean customersTab = false;
    private int filter = ALL;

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
        store = new Store(this);
        if (!store.exists()) addExample();

        final ExtendedFloatingActionButton fab = findViewById(R.id.fab);
        fab.setOnClickListener(v -> openInvoice(-1, null));
        ((NestedScrollView) findViewById(R.id.scroll)).setOnScrollChangeListener(
                (NestedScrollView.OnScrollChangeListener) (sv, x, y, ox, oy) -> {
                    if (y > oy + 6) fab.shrink();
                    else if (y < oy - 6) fab.extend();
                });
        findViewById(R.id.btn_business).setOnClickListener(v -> editBusiness());
        buildChips();
    }

    @Override
    protected void onResume() {
        super.onResume();
        invoices = store.load();
        render();
    }

    private void openInvoice(long id, Invoice prefill) {
        Intent i = new Intent(this, InvoiceActivity.class);
        i.putExtra(InvoiceActivity.EXTRA_ID, id);
        if (prefill != null) {
            i.putExtra(InvoiceActivity.EXTRA_CUSTOMER, prefill.customer);
            i.putExtra(InvoiceActivity.EXTRA_EMAIL, prefill.email);
            i.putExtra(InvoiceActivity.EXTRA_ADDRESS, prefill.address);
        }
        startActivity(i);
    }

    private void buildChips() {
        ChipGroup tabs = findViewById(R.id.tabs);
        int[] tabLabels = {R.string.invoices, R.string.customers};
        for (int i = 0; i < 2; i++) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, tabs, false);
            chip.setText(tabLabels[i]);
            chip.setId(View.generateViewId());
            chip.setChecked(i == 0);
            final boolean customers = i == 1;
            chip.setOnClickListener(v -> {
                customersTab = customers;
                render();
            });
            tabs.addView(chip);
        }
        ChipGroup filters = findViewById(R.id.filters);
        int[] labels = {R.string.all, R.string.unpaid, R.string.paid};
        for (int i = 0; i < 3; i++) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, filters, false);
            chip.setText(labels[i]);
            chip.setId(View.generateViewId());
            chip.setChecked(i == ALL);
            final int f = i;
            chip.setOnClickListener(v -> {
                filter = f;
                render();
            });
            filters.addView(chip);
        }
    }

    private void render() {
        double unpaid = 0, paidMonth = 0;
        Calendar now = Calendar.getInstance();
        for (Invoice v : invoices) {
            if (!v.paid) unpaid += v.total();
            else {
                Calendar c = Calendar.getInstance();
                c.setTimeInMillis(v.paidAt > 0 ? v.paidAt : v.issued);
                if (c.get(Calendar.YEAR) == now.get(Calendar.YEAR) && c.get(Calendar.MONTH) == now.get(Calendar.MONTH)) {
                    paidMonth += v.total();
                }
            }
        }
        ((TextView) findViewById(R.id.unpaid_total)).setText(store.money(unpaid));
        ((TextView) findViewById(R.id.paid_total)).setText(store.money(paidMonth));
        findViewById(R.id.filters).setVisibility(customersTab ? View.GONE : View.VISIBLE);
        if (customersTab) renderCustomers();
        else renderInvoices();
    }

    private void renderInvoices() {
        LinearLayout list = findViewById(R.id.list);
        list.removeAllViews();
        List<Invoice> shown = new ArrayList<>();
        for (Invoice v : invoices) {
            if (filter == UNPAID && v.paid) continue;
            if (filter == PAID && !v.paid) continue;
            shown.add(v);
        }
        Collections.sort(shown, (a, b) -> Long.compare(b.issued, a.issued));
        TextView empty = findViewById(R.id.empty);
        empty.setText(R.string.empty_invoices);
        empty.setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        SimpleDateFormat df = new SimpleDateFormat("d MMM yyyy", Locale.getDefault());
        for (final Invoice v : shown) {
            MaterialCardView card = card();
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(16), dp(14), dp(16), dp(14));

            LinearLayout top = new LinearLayout(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            TextView number = text(v.number, R.style.TextAppearance_App_LabelLarge, R.color.c_onSurfaceVariant);
            number.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            top.addView(number);
            top.addView(statusChip(v));
            box.addView(top);

            LinearLayout bottom = new LinearLayout(this);
            bottom.setGravity(Gravity.BOTTOM);
            bottom.setPadding(0, dp(6), 0, 0);
            LinearLayout who = new LinearLayout(this);
            who.setOrientation(LinearLayout.VERTICAL);
            who.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            who.addView(text(v.customer.isEmpty() ? "No customer" : v.customer, R.style.TextAppearance_App_TitleMedium, R.color.c_onSurface));
            who.addView(text(df.format(new Date(v.issued)) + " · " + v.items.size() + (v.items.size() == 1 ? " item" : " items"),
                    R.style.TextAppearance_App_BodySmall, R.color.c_onSurfaceVariant));
            bottom.addView(who);
            bottom.addView(text(store.money(v.total()), R.style.TextAppearance_App_TitleLarge, R.color.c_onSurface));
            box.addView(bottom);

            card.addView(box);
            card.setOnClickListener(x -> openInvoice(v.id, null));
            list.addView(card);
        }
    }

    private View statusChip(Invoice v) {
        int color = ContextCompat.getColor(this, v.paid ? R.color.paid : v.overdue() ? R.color.c_error : R.color.unpaid);
        TextView t = text(v.paid ? "Paid" : v.overdue() ? "Overdue" : "Unpaid", R.style.TextAppearance_App_LabelMedium, R.color.c_onSurface);
        t.setTextColor(color);
        t.setPadding(dp(10), dp(3), dp(10), dp(3));
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(10));
        d.setColor(ColorUtils.setAlphaComponent(color, 36));
        t.setBackground(d);
        return t;
    }

    private void renderCustomers() {
        LinearLayout list = findViewById(R.id.list);
        list.removeAllViews();
        Map<String, Invoice> latest = new LinkedHashMap<>();
        Map<String, double[]> stats = new LinkedHashMap<>();   // {count, billed, open}
        List<Invoice> sorted = new ArrayList<>(invoices);
        Collections.sort(sorted, (a, b) -> Long.compare(b.issued, a.issued));
        for (Invoice v : sorted) {
            String key = v.customer.trim();
            if (key.isEmpty()) continue;
            String k = key.toLowerCase(Locale.getDefault());
            if (!latest.containsKey(k)) latest.put(k, v);
            double[] s = stats.get(k);
            if (s == null) {
                s = new double[3];
                stats.put(k, s);
            }
            s[0]++;
            s[1] += v.total();
            if (!v.paid) s[2] += v.total();
        }
        TextView empty = findViewById(R.id.empty);
        empty.setText(R.string.empty_customers);
        empty.setVisibility(latest.isEmpty() ? View.VISIBLE : View.GONE);
        for (Map.Entry<String, Invoice> e : latest.entrySet()) {
            final Invoice v = e.getValue();
            double[] s = stats.get(e.getKey());
            MaterialCardView card = card();
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(16), dp(12));
            TextView avatar = text(initials(v.customer), R.style.TextAppearance_App_TitleSmall, R.color.c_onPrimaryContainer);
            avatar.setGravity(Gravity.CENTER);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(ContextCompat.getColor(this, R.color.c_primaryContainer));
            avatar.setBackground(d);
            avatar.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
            LinearLayout mid = new LinearLayout(this);
            mid.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            lp.setMarginStart(dp(12));
            mid.setLayoutParams(lp);
            mid.addView(text(v.customer, R.style.TextAppearance_App_TitleMedium, R.color.c_onSurface));
            String sub = (int) s[0] + ((int) s[0] == 1 ? " invoice" : " invoices") + " · billed " + store.money(s[1]);
            if (s[2] > 0) sub += " · " + store.money(s[2]) + " open";
            mid.addView(text(sub, R.style.TextAppearance_App_BodySmall, R.color.c_onSurfaceVariant));
            row.addView(avatar);
            row.addView(mid);
            card.addView(row);
            card.setOnClickListener(x -> openInvoice(-1, v));
            list.addView(card);
        }
    }

    // ---------------------------------------------------------------- business

    private void editBusiness() {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = LayoutInflater.from(this).inflate(R.layout.sheet_business, null);
        sheet.setContentView(v);
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        final TextInputEditText name = v.findViewById(R.id.b_name);
        final TextInputEditText email = v.findViewById(R.id.b_email);
        final TextInputEditText phone = v.findViewById(R.id.b_phone);
        final TextInputEditText address = v.findViewById(R.id.b_address);
        name.setText(store.business("name", ""));
        email.setText(store.business("email", ""));
        phone.setText(store.business("phone", ""));
        address.setText(store.business("address", ""));
        final String[] currency = {store.currency()};
        ChipGroup group = v.findViewById(R.id.currencies);
        for (final String c : CURRENCIES) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, group, false);
            chip.setText(c);
            chip.setId(View.generateViewId());
            chip.setChecked(c.equals(currency[0]));
            chip.setOnClickListener(x -> currency[0] = c);
            group.addView(chip);
        }
        v.findViewById(R.id.b_save).setOnClickListener(x -> {
            store.prefs.edit()
                    .putString("name", String.valueOf(name.getText()).trim())
                    .putString("email", String.valueOf(email.getText()).trim())
                    .putString("phone", String.valueOf(phone.getText()).trim())
                    .putString("address", String.valueOf(address.getText()).trim())
                    .putString("currency", currency[0])
                    .apply();
            render();
            sheet.dismiss();
        });
        sheet.show();
    }

    // ---------------------------------------------------------------- helpers

    private MaterialCardView card() {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        card.setLayoutParams(lp);
        card.setRadius(dp(20));
        card.setCardElevation(0);
        card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.c_sclow));
        card.setStrokeColor(ContextCompat.getColor(this, R.color.c_outlineVariant));
        card.setStrokeWidth(dp(1));
        return card;
    }

    private TextView text(String s, int style, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextAppearance(style);
        t.setTextColor(ContextCompat.getColor(this, color));
        return t;
    }

    private static String initials(String name) {
        String[] w = name.trim().split("\\s+");
        if (w.length == 0 || w[0].isEmpty()) return "?";
        String s = w.length > 1 && !w[1].isEmpty() ? "" + w[0].charAt(0) + w[1].charAt(0) : "" + w[0].charAt(0);
        return s.toUpperCase(Locale.getDefault());
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void addExample() {
        store.prefs.edit().putString("name", "Your Business").putString("email", "hello@yourbusiness.com").apply();
        Invoice v = new Invoice();
        v.id = System.currentTimeMillis();
        v.number = store.nextNumber();
        v.customer = "Sample Customer";
        v.email = "customer@example.com";
        v.issued = System.currentTimeMillis();
        Calendar due = Calendar.getInstance();
        due.add(Calendar.DAY_OF_MONTH, 14);
        v.due = due.getTimeInMillis();
        String[][] rows = {{"Logo design", "1", "8000"}, {"Business card design", "2", "1500"}, {"Social media kit", "1", "4500"}};
        for (String[] r : rows) {
            Invoice.Item it = new Invoice.Item();
            it.description = r[0];
            it.qty = Double.parseDouble(r[1]);
            it.price = Double.parseDouble(r[2]);
            v.items.add(it);
        }
        v.notes = "Pay by bank transfer within 14 days. Thank you!";
        List<Invoice> list = new ArrayList<>();
        list.add(v);
        store.save(list);
    }
}
