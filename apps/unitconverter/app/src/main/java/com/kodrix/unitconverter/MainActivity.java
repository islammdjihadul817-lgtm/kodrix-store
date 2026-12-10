package com.kodrix.unitconverter;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

public class MainActivity extends AppCompatActivity {

    private SharedPreferences prefs;
    private EditText input;
    private TextView fromUnit, toUnit, fromName, toName, result, formula;
    private LinearLayout allUnits;

    private int category;
    private int from;
    private int to;
    private boolean ignoreText = false;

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

        prefs = getSharedPreferences("converter", MODE_PRIVATE);
        input = findViewById(R.id.input);
        fromUnit = findViewById(R.id.from_unit);
        toUnit = findViewById(R.id.to_unit);
        fromName = findViewById(R.id.from_name);
        toName = findViewById(R.id.to_name);
        result = findViewById(R.id.result);
        formula = findViewById(R.id.formula);
        allUnits = findViewById(R.id.all_units);

        buildCategoryChips();

        input.setText(prefs.getString("input", "1"));
        input.setSelection(input.getText().length());
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                if (!ignoreText) update();
            }
        });

        fromUnit.setOnClickListener(v -> pickUnit(true));
        toUnit.setOnClickListener(v -> pickUnit(false));
        findViewById(R.id.swap).setOnClickListener(v -> swap());
        findViewById(R.id.copy).setOnClickListener(v -> copy(result.getText().toString().replace(",", "")));
        result.setOnClickListener(v -> copy(result.getText().toString().replace(",", "")));

        selectCategory(prefs.getInt("category", 0), false);
    }

    @Override
    protected void onPause() {
        super.onPause();
        prefs.edit().putString("input", input.getText().toString()).putInt("category", category).apply();
    }

    private void buildCategoryChips() {
        ChipGroup group = findViewById(R.id.categories);
        for (int i = 0; i < Units.CATEGORIES.length; i++) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, group, false);
            chip.setText(Units.CATEGORIES[i].name);
            chip.setId(View.generateViewId());
            final int index = i;
            chip.setOnClickListener(v -> selectCategory(index, true));
            group.addView(chip);
        }
    }

    private void selectCategory(int index, boolean animate) {
        if (index < 0 || index >= Units.CATEGORIES.length) index = 0;
        category = index;
        Units.Category c = Units.CATEGORIES[index];
        from = clamp(prefs.getInt("from_" + index, c.defaultFrom), c.units.length);
        to = clamp(prefs.getInt("to_" + index, c.defaultTo), c.units.length);
        ChipGroup group = findViewById(R.id.categories);
        ((Chip) group.getChildAt(index)).setChecked(true);
        update();
        if (animate) {
            View card = findViewById(R.id.to_card);
            card.setAlpha(0.5f);
            card.animate().alpha(1f).setDuration(200).start();
        }
    }

    private void pickUnit(final boolean isFrom) {
        final Units.Unit[] units = Units.CATEGORIES[category].units;
        String[] names = new String[units.length];
        for (int i = 0; i < units.length; i++) names[i] = units[i].name + "  (" + units[i].symbol + ")";
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.choose_unit)
                .setSingleChoiceItems(names, isFrom ? from : to, (dialog, which) -> {
                    if (isFrom) from = which;
                    else to = which;
                    saveUnits();
                    update();
                    dialog.dismiss();
                })
                .show();
    }

    private void swap() {
        int t = from;
        from = to;
        to = t;
        // carry the result over, so 5 km → 3.1 mi becomes 3.1 mi → 5 km
        String r = result.getText().toString().replace(",", "");
        if (!r.equals("—") && !r.isEmpty()) {
            ignoreText = true;
            input.setText(r);
            input.setSelection(input.getText().length());
            ignoreText = false;
        }
        saveUnits();
        update();
        View swap = findViewById(R.id.swap);
        swap.setRotation(0f);
        swap.animate().rotation(180f).setDuration(260).start();
    }

    private void update() {
        Units.Category c = Units.CATEGORIES[category];
        Units.Unit a = c.units[from];
        Units.Unit b = c.units[to];
        fromUnit.setText(a.symbol);
        toUnit.setText(b.symbol);
        fromName.setText(a.name);
        toName.setText(b.name);

        double value = parse(input.getText().toString());
        double converted = Units.convert(value, a, b);
        result.setText(Units.format(converted));
        formula.setText("1 " + a.symbol + " = " + Units.format(Units.convert(1, a, b)) + " " + b.symbol);

        // every unit of this category at once
        allUnits.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < c.units.length; i++) {
            if (i == from) continue;
            Units.Unit u = c.units[i];
            View row = inflater.inflate(R.layout.item_unit_row, allUnits, false);
            ((TextView) row.findViewById(R.id.row_symbol)).setText(u.symbol);
            ((TextView) row.findViewById(R.id.row_name)).setText(u.name);
            ((TextView) row.findViewById(R.id.row_value)).setText(Units.format(Units.convert(value, a, u)));
            final int index = i;
            row.setOnClickListener(v -> {
                to = index;
                saveUnits();
                update();
            });
            allUnits.addView(row);
        }
    }

    private double parse(String text) {
        String t = text.trim().replace(",", "");
        if (t.isEmpty() || t.equals("-") || t.equals(".") || t.equals("-.")) return 0;
        try {
            return Double.parseDouble(t);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void saveUnits() {
        prefs.edit().putInt("from_" + category, from).putInt("to_" + category, to).apply();
    }

    private void copy(String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("result", text));
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
    }

    private static int clamp(int i, int size) {
        return i < 0 || i >= size ? 0 : i;
    }
}
