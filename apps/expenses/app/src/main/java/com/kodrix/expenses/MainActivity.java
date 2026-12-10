package com.kodrix.expenses;

import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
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
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

public class MainActivity extends AppCompatActivity {

    private static final String[] CURRENCIES = {"৳", "$", "€", "£", "₹", "RM", "¥"};

    private TxStore store;
    private SharedPreferences prefs;
    private final List<Tx> all = new ArrayList<>();
    private final Calendar month = Calendar.getInstance();   // the month on screen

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

        store = new TxStore(this);
        prefs = getSharedPreferences("wallet", MODE_PRIVATE);
        boolean first = !store.exists();
        all.addAll(store.load());
        if (first) addExamples();

        month.set(Calendar.DAY_OF_MONTH, 1);
        findViewById(R.id.btn_prev).setOnClickListener(v -> {
            month.add(Calendar.MONTH, -1);
            refresh();
        });
        findViewById(R.id.btn_next).setOnClickListener(v -> {
            month.add(Calendar.MONTH, 1);
            refresh();
        });
        findViewById(R.id.btn_settings).setOnClickListener(v -> showSettings());

        final ExtendedFloatingActionButton fab = findViewById(R.id.fab);
        fab.setOnClickListener(v -> openEditor(null));
        ((NestedScrollView) findViewById(R.id.scroll)).setOnScrollChangeListener(
                (NestedScrollView.OnScrollChangeListener) (sv, x, y, ox, oy) -> {
                    if (y > oy + 6) fab.shrink();
                    else if (y < oy - 6) fab.extend();
                });
        refresh();
    }

    // ---------------------------------------------------------------- data

    private String currency() {
        return prefs.getString("currency", "৳");
    }

    private double budget() {
        return Double.longBitsToDouble(prefs.getLong("budget", Double.doubleToLongBits(0)));
    }

    private String money(double v) {
        DecimalFormat f = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.US));
        return currency() + f.format(v);
    }

    private boolean inMonth(Tx t) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(t.date);
        return c.get(Calendar.YEAR) == month.get(Calendar.YEAR) && c.get(Calendar.MONTH) == month.get(Calendar.MONTH);
    }

    private List<Tx> monthTx() {
        List<Tx> list = new ArrayList<>();
        for (Tx t : all) if (inMonth(t)) list.add(t);
        Collections.sort(list, (a, b) -> Long.compare(b.date, a.date));
        return list;
    }

    // ---------------------------------------------------------------- screen

    private void refresh() {
        ((TextView) findViewById(R.id.month)).setText(
                new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(month.getTime()));
        List<Tx> list = monthTx();
        double income = 0, expense = 0;
        for (Tx t : list) {
            if (t.type == Tx.INCOME) income += t.amount;
            else expense += t.amount;
        }
        double balance = income - expense;
        ((TextView) findViewById(R.id.balance)).setText((balance < 0 ? "−" : "") + money(Math.abs(balance)));
        ((TextView) findViewById(R.id.income)).setText(money(income));
        ((TextView) findViewById(R.id.expense)).setText(money(expense));

        renderBudget(expense);
        renderCategories(list, expense);
        renderList(list);
    }

    private void renderBudget(double spent) {
        double budget = budget();
        View card = findViewById(R.id.budget_card);
        if (budget <= 0) {
            card.setVisibility(View.GONE);
            return;
        }
        card.setVisibility(View.VISIBLE);
        int pct = (int) Math.round(spent * 100 / budget);
        LinearProgressIndicator bar = findViewById(R.id.budget_bar);
        int color = ContextCompat.getColor(this, pct >= 90 ? R.color.expense : R.color.c_primary);
        bar.setIndicatorColor(color);
        bar.setTrackColor(ColorUtils.setAlphaComponent(color, 40));
        bar.setProgressCompat(Math.min(100, pct), true);
        TextView p = findViewById(R.id.budget_pct);
        p.setText(pct + "%");
        p.setTextColor(color);
        double left = budget - spent;
        ((TextView) findViewById(R.id.budget_text)).setText(money(spent) + " of " + money(budget) + " spent · "
                + (left >= 0 ? money(left) + " left" : money(-left) + " over"));
    }

    private void renderCategories(List<Tx> list, double totalExpense) {
        Map<String, Double> sums = new LinkedHashMap<>();
        for (String c : Tx.EXPENSE_CATS) sums.put(c, 0.0);
        for (Tx t : list) {
            if (t.type != Tx.EXPENSE) continue;
            String key = sums.containsKey(t.category) ? t.category : "Other";
            sums.put(key, sums.get(key) + t.amount);
        }
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < Tx.EXPENSE_CATS.length; i++) if (sums.get(Tx.EXPENSE_CATS[i]) > 0) order.add(i);
        Collections.sort(order, (a, b) -> Double.compare(sums.get(Tx.EXPENSE_CATS[b]), sums.get(Tx.EXPENSE_CATS[a])));

        boolean none = order.isEmpty();
        findViewById(R.id.no_spending).setVisibility(none ? View.VISIBLE : View.GONE);
        findViewById(R.id.donut_row).setVisibility(none ? View.GONE : View.VISIBLE);
        if (none) return;

        double[] values = new double[order.size()];
        int[] colors = new int[order.size()];
        LinearLayout legend = findViewById(R.id.legend);
        legend.removeAllViews();
        for (int k = 0; k < order.size(); k++) {
            int i = order.get(k);
            values[k] = sums.get(Tx.EXPENSE_CATS[i]);
            colors[k] = Tx.CAT_COLORS[i];

            LinearLayout row = new LinearLayout(this);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(4), 0, dp(4));
            View dot = new View(this);
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(10), dp(10));
            dl.setMarginEnd(dp(8));
            dot.setLayoutParams(dl);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(colors[k]);
            dot.setBackground(g);
            TextView name = new TextView(this);
            name.setText(Tx.EXPENSE_ICONS[i] + " " + Tx.EXPENSE_CATS[i]);
            name.setTextAppearance(R.style.TextAppearance_App_BodySmall);
            name.setTextColor(ContextCompat.getColor(this, R.color.c_onSurface));
            name.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
            TextView pct = new TextView(this);
            pct.setText(Math.round(values[k] * 100 / totalExpense) + "%");
            pct.setTextAppearance(R.style.TextAppearance_App_LabelMedium);
            pct.setTextColor(ContextCompat.getColor(this, R.color.c_onSurfaceVariant));
            row.addView(dot);
            row.addView(name);
            row.addView(pct);
            legend.addView(row);
        }
        ((DonutView) findViewById(R.id.donut)).setData(values, colors, money(totalExpense), "spent");
    }

    private void renderList(List<Tx> list) {
        LinearLayout box = findViewById(R.id.tx_list);
        box.removeAllViews();
        findViewById(R.id.empty).setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        String lastDay = null;
        LayoutInflater inf = LayoutInflater.from(this);
        for (final Tx t : list) {
            String day = dayLabel(t.date);
            if (!day.equals(lastDay)) {
                TextView header = new TextView(this);
                header.setText(day);
                header.setTextAppearance(R.style.TextAppearance_App_LabelLarge);
                header.setTextColor(ContextCompat.getColor(this, R.color.c_onSurfaceVariant));
                header.setPadding(dp(20), dp(14), dp(20), dp(4));
                box.addView(header);
                lastDay = day;
            }
            View row = inf.inflate(R.layout.item_tx, box, false);
            TextView icon = row.findViewById(R.id.tx_icon);
            icon.setText(t.icon());
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(14));
            bg.setColor(ColorUtils.setAlphaComponent(t.color(), 45));
            icon.setBackground(bg);
            ((TextView) row.findViewById(R.id.tx_title)).setText(t.note.isEmpty() ? t.category : t.note);
            ((TextView) row.findViewById(R.id.tx_sub)).setText(t.category + " · "
                    + DateFormat.getTimeFormat(this).format(new Date(t.date)));
            TextView amount = row.findViewById(R.id.tx_amount);
            amount.setText((t.type == Tx.INCOME ? "+" : "−") + money(t.amount));
            amount.setTextColor(ContextCompat.getColor(this, t.type == Tx.INCOME ? R.color.income : R.color.c_onSurface));
            row.setOnClickListener(v -> openEditor(t));
            row.setOnLongClickListener(v -> {
                delete(t);
                return true;
            });
            box.addView(row);
        }
    }

    private String dayLabel(long millis) {
        Calendar now = Calendar.getInstance();
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        if (sameDay(now, c)) return "Today";
        now.add(Calendar.DAY_OF_MONTH, -1);
        if (sameDay(now, c)) return "Yesterday";
        return new SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(new Date(millis));
    }

    private static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private void delete(final Tx t) {
        final int index = all.indexOf(t);
        all.remove(t);
        store.save(all);
        refresh();
        Snackbar.make(findViewById(R.id.main), R.string.deleted, Snackbar.LENGTH_LONG)
                .setAnchorView(R.id.fab)
                .setAction(R.string.undo, v -> {
                    all.add(Math.max(0, Math.min(index, all.size())), t);
                    store.save(all);
                    refresh();
                })
                .show();
    }

    // ---------------------------------------------------------------- editor

    private void openEditor(final Tx existing) {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = LayoutInflater.from(this).inflate(R.layout.sheet_tx, null);
        sheet.setContentView(v);
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        sheet.getBehavior().setSkipCollapsed(true);

        final Tx draft;
        if (existing != null) {
            draft = existing.copy();
        } else {
            draft = new Tx();
            Calendar c = Calendar.getInstance();
            // adding while looking at an older month: date it in that month
            if (c.get(Calendar.MONTH) != month.get(Calendar.MONTH) || c.get(Calendar.YEAR) != month.get(Calendar.YEAR)) {
                c.setTimeInMillis(month.getTimeInMillis());
                c.set(Calendar.HOUR_OF_DAY, 12);
            }
            draft.date = c.getTimeInMillis();
        }

        ((TextView) v.findViewById(R.id.sheet_title)).setText(existing == null ? R.string.new_tx : R.string.edit_tx);
        ((TextView) v.findViewById(R.id.currency)).setText(currency());
        final EditText amount = v.findViewById(R.id.input_amount);
        final TextView amountError = v.findViewById(R.id.amount_error);
        if (existing != null) amount.setText(new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.US)).format(existing.amount));
        final TextInputEditText note = v.findViewById(R.id.input_note);
        note.setText(draft.note);

        final ChipGroup cats = v.findViewById(R.id.categories);
        final MaterialButtonToggleGroup type = v.findViewById(R.id.type_group);
        final Runnable fillCategories = () -> {
            cats.removeAllViews();
            String[] names = draft.type == Tx.INCOME ? Tx.INCOME_CATS : Tx.EXPENSE_CATS;
            String[] icons = draft.type == Tx.INCOME ? Tx.INCOME_ICONS : Tx.EXPENSE_ICONS;
            boolean found = false;
            for (String n : names) if (n.equals(draft.category)) found = true;
            if (!found) draft.category = names[0];
            for (int i = 0; i < names.length; i++) {
                Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, cats, false);
                chip.setText(icons[i] + "  " + names[i]);
                chip.setId(View.generateViewId());
                final String n = names[i];
                chip.setChecked(n.equals(draft.category));
                chip.setOnClickListener(x -> draft.category = n);
                cats.addView(chip);
            }
        };
        type.check(draft.type == Tx.INCOME ? R.id.type_income : R.id.type_expense);
        fillCategories.run();
        type.addOnButtonCheckedListener((g, id, checked) -> {
            if (!checked) return;
            draft.type = id == R.id.type_income ? Tx.INCOME : Tx.EXPENSE;
            fillCategories.run();
        });

        final android.widget.Button dateButton = v.findViewById(R.id.btn_date);
        final Runnable showDate = () -> dateButton.setText(
                new SimpleDateFormat("EEE, d MMM yyyy", Locale.getDefault()).format(new Date(draft.date)));
        showDate.run();
        dateButton.setOnClickListener(x -> {
            Calendar local = Calendar.getInstance();
            local.setTimeInMillis(draft.date);
            Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            utc.clear();
            utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));
            MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker().setSelection(utc.getTimeInMillis()).build();
            picker.addOnPositiveButtonClickListener(sel -> {
                Calendar p = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
                p.setTimeInMillis(sel);
                Calendar d = Calendar.getInstance();
                d.setTimeInMillis(draft.date);
                d.set(p.get(Calendar.YEAR), p.get(Calendar.MONTH), p.get(Calendar.DAY_OF_MONTH));
                draft.date = d.getTimeInMillis();
                showDate.run();
            });
            picker.show(getSupportFragmentManager(), "date");
        });

        v.findViewById(R.id.btn_save).setOnClickListener(x -> {
            double value;
            try {
                value = Double.parseDouble(amount.getText().toString().trim());
            } catch (NumberFormatException e) {
                value = 0;
            }
            if (value <= 0) {
                amountError.setVisibility(View.VISIBLE);
                return;
            }
            draft.amount = value;
            draft.note = String.valueOf(note.getText()).trim();
            if (existing == null) {
                draft.id = System.currentTimeMillis();
                all.add(draft);
            } else {
                int i = all.indexOf(existing);
                if (i >= 0) all.set(i, draft);
            }
            store.save(all);
            // jump to the month of the saved item so it's visible
            month.setTimeInMillis(draft.date);
            month.set(Calendar.DAY_OF_MONTH, 1);
            refresh();
            sheet.dismiss();
        });

        View deleteButton = v.findViewById(R.id.btn_delete);
        deleteButton.setVisibility(existing == null ? View.GONE : View.VISIBLE);
        deleteButton.setOnClickListener(x -> {
            sheet.dismiss();
            if (existing != null) delete(existing);
        });

        if (existing == null) amount.requestFocus();
        sheet.show();
    }

    // ---------------------------------------------------------------- settings

    private void showSettings() {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = LayoutInflater.from(this).inflate(R.layout.sheet_settings, null);
        sheet.setContentView(v);
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);

        ChipGroup group = v.findViewById(R.id.currencies);
        for (final String c : CURRENCIES) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, group, false);
            chip.setText(c);
            chip.setId(View.generateViewId());
            chip.setChecked(c.equals(currency()));
            chip.setOnClickListener(x -> prefs.edit().putString("currency", c).apply());
            group.addView(chip);
        }
        final TextInputEditText budget = v.findViewById(R.id.input_budget);
        if (budget() > 0) budget.setText(new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.US)).format(budget()));

        v.findViewById(R.id.btn_export).setOnClickListener(x -> exportCsv());
        v.findViewById(R.id.btn_done).setOnClickListener(x -> sheet.dismiss());
        sheet.setOnDismissListener(d -> {
            double b;
            try {
                b = Double.parseDouble(String.valueOf(budget.getText()).trim());
            } catch (NumberFormatException e) {
                b = 0;
            }
            prefs.edit().putLong("budget", Double.doubleToLongBits(Math.max(0, b))).apply();
            refresh();
        });
        sheet.show();
    }

    private void exportCsv() {
        StringBuilder sb = new StringBuilder("Date,Type,Category,Amount,Note\n");
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        for (Tx t : monthTx()) {
            sb.append(f.format(new Date(t.date))).append(',')
                    .append(t.type == Tx.INCOME ? "Income" : "Expense").append(',')
                    .append(t.category).append(',')
                    .append(t.amount).append(',')
                    .append('"').append(t.note.replace("\"", "\"\"")).append('"').append('\n');
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/csv");
        send.putExtra(Intent.EXTRA_SUBJECT, "Expenses " + new SimpleDateFormat("MMMM yyyy", Locale.US).format(month.getTime()));
        send.putExtra(Intent.EXTRA_TEXT, sb.toString());
        startActivity(Intent.createChooser(send, getString(R.string.export)));
    }

    // ---------------------------------------------------------------- helpers

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void addExamples() {
        Calendar c = Calendar.getInstance();
        Object[][] rows = {
                {Tx.INCOME, 45000.0, "Salary", "December salary", 0},
                {Tx.EXPENSE, 12000.0, "Bills", "Rent", 0},
                {Tx.EXPENSE, 850.0, "Food", "Groceries", 1},
                {Tx.EXPENSE, 320.0, "Transport", "Bus pass", 1},
                {Tx.EXPENSE, 1500.0, "Shopping", "New shoes", 2},
                {Tx.EXPENSE, 450.0, "Fun", "Movie night", 3},
        };
        long now = c.getTimeInMillis();
        for (int i = 0; i < rows.length; i++) {
            Tx t = new Tx();
            t.id = now + i;
            t.type = (Integer) rows[i][0];
            t.amount = (Double) rows[i][1];
            t.category = (String) rows[i][2];
            t.note = (String) rows[i][3];
            int daysAgo = (Integer) rows[i][4];
            Calendar d = Calendar.getInstance();
            d.add(Calendar.DAY_OF_MONTH, -Math.min(daysAgo, d.get(Calendar.DAY_OF_MONTH) - 1));
            d.add(Calendar.HOUR_OF_DAY, -i);
            t.date = d.getTimeInMillis();
            all.add(t);
        }
        store.save(all);
    }
}
