package com.kodrix.fonts;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    private SharedPreferences prefs;
    private final Set<String> favorites = new HashSet<>();
    private final List<Styles.Style> shown = new ArrayList<>();
    private boolean onlyFavorites = false;
    private String text = "";
    private StyleAdapter adapter;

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

        prefs = getSharedPreferences("fonts", MODE_PRIVATE);
        favorites.addAll(prefs.getStringSet("favorites", new HashSet<String>()));
        text = prefs.getString("text", "KODRIX Fonts");

        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new StyleAdapter();
        list.setAdapter(adapter);

        final EditText input = findViewById(R.id.input);
        input.setText(text);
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
                text = s.toString();
                prefs.edit().putString("text", text).apply();
                adapter.notifyDataSetChanged();
            }
        });
        findViewById(R.id.btn_clear).setOnClickListener(v -> input.setText(""));

        ChipGroup filters = findViewById(R.id.filters);
        int[] labels = {R.string.all, R.string.favorites};
        for (int i = 0; i < 2; i++) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, filters, false);
            chip.setText(labels[i]);
            chip.setId(View.generateViewId());
            chip.setChecked(i == 0);
            final boolean fav = i == 1;
            chip.setOnClickListener(v -> {
                onlyFavorites = fav;
                refresh();
            });
            filters.addView(chip);
        }
        refresh();
    }

    private void refresh() {
        shown.clear();
        // favorites always first
        for (Styles.Style s : Styles.ALL) if (favorites.contains(s.name())) shown.add(s);
        if (!onlyFavorites) for (Styles.Style s : Styles.ALL) if (!favorites.contains(s.name())) shown.add(s);
        adapter.notifyDataSetChanged();
        findViewById(R.id.empty).setVisibility(shown.isEmpty() ? View.VISIBLE : View.GONE);
        ((TextView) findViewById(R.id.subtitle)).setText(getString(R.string.subtitle) + " · "
                + getString(R.string.styles_count, Styles.ALL.size()));
    }

    private String preview(Styles.Style s) {
        String t = text.trim().isEmpty() ? s.name() : text;
        return s.apply(t);
    }

    private void copy(String value, View from) {
        from.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("text", value));
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
        from.animate().scaleX(0.97f).scaleY(0.97f).setDuration(80)
                .withEndAction(() -> from.animate().scaleX(1f).scaleY(1f).setDuration(120).start()).start();
    }

    private class StyleAdapter extends RecyclerView.Adapter<StyleAdapter.Holder> {

        class Holder extends RecyclerView.ViewHolder {
            final TextView name, preview;
            final MaterialButton star, copy;

            Holder(View v) {
                super(v);
                name = v.findViewById(R.id.name);
                preview = v.findViewById(R.id.preview);
                star = v.findViewById(R.id.star);
                copy = v.findViewById(R.id.copy);
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_style, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull final Holder h, int position) {
            final Styles.Style s = shown.get(position);
            h.name.setText(s.name());
            h.preview.setText(preview(s));
            boolean fav = favorites.contains(s.name());
            h.star.setIconResource(fav ? R.drawable.ic_star : R.drawable.ic_star_border);
            h.star.setIconTint(ColorStateList.valueOf(ContextCompat.getColor(MainActivity.this,
                    fav ? R.color.c_primary : R.color.c_onSurfaceVariant)));
            h.copy.setIconTint(ColorStateList.valueOf(ContextCompat.getColor(MainActivity.this, R.color.c_onSurfaceVariant)));
            h.star.setOnClickListener(v -> {
                if (!favorites.remove(s.name())) favorites.add(s.name());
                prefs.edit().putStringSet("favorites", new HashSet<>(favorites)).apply();
                refresh();
            });
            h.copy.setOnClickListener(v -> copy(preview(s), h.itemView));
            h.itemView.setOnClickListener(v -> copy(preview(s), h.itemView));
        }

        @Override
        public int getItemCount() {
            return shown.size();
        }
    }
}
