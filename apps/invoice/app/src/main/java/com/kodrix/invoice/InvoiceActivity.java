package com.kodrix.invoice;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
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
import java.util.TimeZone;

/** Create or edit one invoice. Saves by itself when you leave. */
public class InvoiceActivity extends AppCompatActivity {

    public static final String EXTRA_ID = "id";
    public static final String EXTRA_CUSTOMER = "customer";
    public static final String EXTRA_EMAIL = "email";
    public static final String EXTRA_ADDRESS = "address";
    private static final String AUTHORITY = "com.kodrix.invoice.files";

    private Store store;
    private Invoice inv;
    private boolean isNew;
    private boolean deleted = false;

    private MaterialAutoCompleteTextView customer;
    private TextInputEditText email, address, discount, tax, notes;
    private LinearLayout itemsBox;
    private final List<View> rows = new ArrayList<>();
    private final DecimalFormat plain = new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.US));

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_invoice);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        store = new Store(this);
        long id = getIntent().getLongExtra(EXTRA_ID, -1);
        inv = id == -1 ? null : store.get(id);
        isNew = inv == null;
        if (isNew) {
            inv = new Invoice();
            inv.id = System.currentTimeMillis();
            inv.number = store.nextNumber();
            inv.issued = System.currentTimeMillis();
            Calendar due = Calendar.getInstance();
            due.add(Calendar.DAY_OF_MONTH, 14);
            inv.due = due.getTimeInMillis();
            inv.customer = str(getIntent().getStringExtra(EXTRA_CUSTOMER));
            inv.email = str(getIntent().getStringExtra(EXTRA_EMAIL));
            inv.address = str(getIntent().getStringExtra(EXTRA_ADDRESS));
            inv.items.add(new Invoice.Item());
        }

        ((TextView) findViewById(R.id.number)).setText(inv.number);
        customer = findViewById(R.id.in_customer);
        email = findViewById(R.id.in_email);
        address = findViewById(R.id.in_address);
        discount = findViewById(R.id.in_discount);
        tax = findViewById(R.id.in_tax);
        notes = findViewById(R.id.in_notes);
        itemsBox = findViewById(R.id.items);

        customer.setText(inv.customer, false);
        email.setText(inv.email);
        address.setText(inv.address);
        discount.setText(inv.discountPct > 0 ? plain.format(inv.discountPct) : "");
        tax.setText(inv.taxPct > 0 ? plain.format(inv.taxPct) : "");
        notes.setText(inv.notes);
        setupCustomerSuggestions();

        for (Invoice.Item it : inv.items) addRow(it);
        findViewById(R.id.btn_add_item).setOnClickListener(v -> {
            View row = addRow(new Invoice.Item());
            row.findViewById(R.id.l_desc).requestFocus();
        });
        TextWatcher recalc = watcher();
        discount.addTextChangedListener(recalc);
        tax.addTextChangedListener(recalc);

        MaterialSwitch paid = findViewById(R.id.sw_paid);
        paid.setChecked(inv.paid);
        paid.setOnCheckedChangeListener((b, c) -> {
            inv.paid = c;
            inv.paidAt = c ? System.currentTimeMillis() : 0;
        });

        bindDate(R.id.btn_issued, true);
        bindDate(R.id.btn_due, false);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_pdf).setOnClickListener(v -> sharePdf());
        findViewById(R.id.btn_share_pdf).setOnClickListener(v -> sharePdf());
        findViewById(R.id.btn_delete).setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_title)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    deleted = true;
                    store.delete(inv.id);
                    finish();
                }).show());
        recalc();
        if (isNew && inv.customer.isEmpty()) customer.requestFocus();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (deleted) return;
        collect();
        // a brand-new invoice with nothing in it isn't kept
        boolean empty = inv.customer.isEmpty() && inv.subtotal() == 0;
        if (isNew && empty) return;
        store.put(inv);
        isNew = false;
    }

    // ---------------------------------------------------------------- items

    private View addRow(Invoice.Item it) {
        final View row = LayoutInflater.from(this).inflate(R.layout.item_line, itemsBox, false);
        EditText d = row.findViewById(R.id.l_desc);
        EditText q = row.findViewById(R.id.l_qty);
        EditText p = row.findViewById(R.id.l_price);
        ((TextInputLayout) row.findViewById(R.id.l_price_layout)).setPrefixText(store.currency());
        d.setText(it.description);
        q.setText(plain.format(it.qty));
        p.setText(it.price > 0 ? plain.format(it.price) : "");
        TextWatcher w = watcher();
        q.addTextChangedListener(w);
        p.addTextChangedListener(w);
        row.findViewById(R.id.l_remove).setOnClickListener(v -> {
            itemsBox.removeView(row);
            rows.remove(row);
            recalc();
        });
        itemsBox.addView(row);
        rows.add(row);
        recalc();
        return row;
    }

    private TextWatcher watcher() {
        return new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                recalc();
            }
        };
    }

    /** Copies everything on screen into the invoice. */
    private void collect() {
        inv.customer = customer.getText().toString().trim();
        inv.email = String.valueOf(email.getText()).trim();
        inv.address = String.valueOf(address.getText()).trim();
        inv.discountPct = Math.max(0, Math.min(100, num(discount)));
        inv.taxPct = Math.max(0, Math.min(100, num(tax)));
        inv.notes = String.valueOf(notes.getText()).trim();
        inv.items.clear();
        for (View r : rows) {
            Invoice.Item it = new Invoice.Item();
            it.description = ((EditText) r.findViewById(R.id.l_desc)).getText().toString().trim();
            it.qty = num(r.findViewById(R.id.l_qty));
            it.price = num(r.findViewById(R.id.l_price));
            if (it.description.isEmpty() && it.price == 0) continue;
            inv.items.add(it);
        }
    }

    private void recalc() {
        if (customer == null || tax == null) return;
        double subtotal = 0;
        for (View r : rows) {
            double amount = num(r.findViewById(R.id.l_qty)) * num(r.findViewById(R.id.l_price));
            subtotal += amount;
            ((TextView) r.findViewById(R.id.l_amount)).setText(store.money(amount));
        }
        double dPct = Math.max(0, Math.min(100, num(discount)));
        double tPct = Math.max(0, Math.min(100, num(tax)));
        double d = subtotal * dPct / 100.0;
        double t = (subtotal - d) * tPct / 100.0;
        double total = Math.round((subtotal - d + t) * 100.0) / 100.0;

        LinearLayout box = findViewById(R.id.totals);
        box.removeAllViews();
        box.addView(totalRow(getString(R.string.subtotal), store.money(subtotal), false));
        if (dPct > 0) box.addView(totalRow(getString(R.string.discount) + " (" + plain.format(dPct) + "%)", "−" + store.money(d), false));
        if (tPct > 0) box.addView(totalRow(getString(R.string.tax) + " (" + plain.format(tPct) + "%)", store.money(t), false));
        box.addView(totalRow(getString(R.string.total), store.money(total), true));
    }

    private View totalRow(String label, String value, boolean strong) {
        LinearLayout row = new LinearLayout(this);
        row.setPadding(0, strong ? dp(8) : dp(3), 0, dp(3));
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextAppearance(strong ? R.style.TextAppearance_App_TitleMedium : R.style.TextAppearance_App_BodyMedium);
        l.setTextColor(ContextCompat.getColor(this, strong ? R.color.c_onSurface : R.color.c_onSurfaceVariant));
        l.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextAppearance(strong ? R.style.TextAppearance_App_TitleLarge : R.style.TextAppearance_App_BodyMedium);
        v.setTextColor(ContextCompat.getColor(this, strong ? R.color.c_primary : R.color.c_onSurface));
        row.addView(l);
        row.addView(v);
        return row;
    }

    // ---------------------------------------------------------------- customer

    /** Suggests past customers and fills in their email and address. */
    private void setupCustomerSuggestions() {
        final Map<String, Invoice> known = new LinkedHashMap<>();
        for (Invoice v : store.load()) if (!v.customer.trim().isEmpty()) known.put(v.customer.trim(), v);
        customer.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, new ArrayList<>(known.keySet())));
        customer.setOnItemClickListener((parent, view, position, id) -> {
            Invoice v = known.get(parent.getItemAtPosition(position).toString());
            if (v == null) return;
            if (String.valueOf(email.getText()).trim().isEmpty()) email.setText(v.email);
            if (String.valueOf(address.getText()).trim().isEmpty()) address.setText(v.address);
        });
    }

    // ---------------------------------------------------------------- dates

    private void bindDate(final int buttonId, final boolean issued) {
        final Button b = findViewById(buttonId);
        final SimpleDateFormat f = new SimpleDateFormat("d MMM yyyy", Locale.getDefault());
        final Runnable show = () -> {
            long t = issued ? inv.issued : inv.due;
            b.setText(getString(issued ? R.string.issued : R.string.due) + ": " + (t == 0 ? "—" : f.format(new Date(t))));
        };
        show.run();
        b.setOnClickListener(v -> {
            long t = issued ? inv.issued : (inv.due == 0 ? System.currentTimeMillis() : inv.due);
            Calendar local = Calendar.getInstance();
            local.setTimeInMillis(t);
            Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            utc.clear();
            utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));
            MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker().setSelection(utc.getTimeInMillis()).build();
            picker.addOnPositiveButtonClickListener(sel -> {
                Calendar p = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
                p.setTimeInMillis(sel);
                Calendar d = Calendar.getInstance();
                d.set(p.get(Calendar.YEAR), p.get(Calendar.MONTH), p.get(Calendar.DAY_OF_MONTH), 12, 0, 0);
                if (issued) inv.issued = d.getTimeInMillis();
                else inv.due = d.getTimeInMillis();
                show.run();
            });
            picker.show(getSupportFragmentManager(), issued ? "issued" : "due");
        });
    }

    // ---------------------------------------------------------------- pdf

    private void sharePdf() {
        collect();
        if (inv.customer.isEmpty()) {
            ((TextInputLayout) findViewById(R.id.customer_layout)).setError(getString(R.string.need_customer));
            customer.requestFocus();
            return;
        }
        ((TextInputLayout) findViewById(R.id.customer_layout)).setError(null);
        store.put(inv);
        isNew = false;
        try {
            File file = new Pdf(this, store).write(inv);
            Uri uri = FileProvider.getUriForFile(this, AUTHORITY, file);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("application/pdf");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_SUBJECT, "Invoice " + inv.number);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(send, getString(R.string.make_pdf)));
        } catch (Exception e) {
            Toast.makeText(this, R.string.pdf_failed, Toast.LENGTH_LONG).show();
        }
    }

    // ---------------------------------------------------------------- helpers

    private static double num(View v) {
        try {
            return Double.parseDouble(((TextView) v).getText().toString().trim());
        } catch (Exception e) {
            return 0;
        }
    }

    private static String str(String s) {
        return s == null ? "" : s;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
