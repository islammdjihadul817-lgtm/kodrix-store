package com.kodrix.bio;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private SharedPreferences prefs;
    private TextInputEditText name, role, location, interest;
    private ChipGroup chosen;
    private MaterialSwitch emoji;
    private final List<String> interests = new ArrayList<>();
    private final List<String> saved = new ArrayList<>();
    private int platform = 0, vibe = 0;
    private long seed = 1;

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
        prefs = getSharedPreferences("bio", MODE_PRIVATE);

        name = findViewById(R.id.in_name);
        role = findViewById(R.id.in_role);
        location = findViewById(R.id.in_location);
        interest = findViewById(R.id.in_interest);
        chosen = findViewById(R.id.chosen);
        emoji = findViewById(R.id.sw_emoji);

        name.setText(prefs.getString("name", ""));
        role.setText(prefs.getString("role", ""));
        location.setText(prefs.getString("location", ""));
        platform = prefs.getInt("platform", 0);
        vibe = prefs.getInt("vibe", 0);
        emoji.setChecked(prefs.getBoolean("emoji", true));
        readList("interests", interests);
        readList("saved", saved);
        if (interests.isEmpty() && !prefs.contains("interests")) {
            interests.add("coding");
            interests.add("coffee");
        }

        buildTabs();
        renderChosen();
        buildSuggestions();
        buildSingleChoice(R.id.platforms, BioMaker.PLATFORMS, platform, i -> platform = i);
        buildSingleChoice(R.id.vibes, BioMaker.VIBES, vibe, i -> vibe = i);

        findViewById(R.id.btn_add).setOnClickListener(v -> addInterest(String.valueOf(interest.getText())));
        interest.setOnEditorActionListener((v, actionId, e) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                addInterest(String.valueOf(interest.getText()));
                return true;
            }
            return false;
        });
        findViewById(R.id.btn_generate).setOnClickListener(v -> {
            seed = System.currentTimeMillis();
            generate();
        });
        renderSaved();
    }

    @Override
    protected void onPause() {
        super.onPause();
        prefs.edit()
                .putString("name", String.valueOf(name.getText()))
                .putString("role", String.valueOf(role.getText()))
                .putString("location", String.valueOf(location.getText()))
                .putInt("platform", platform)
                .putInt("vibe", vibe)
                .putBoolean("emoji", emoji.isChecked())
                .apply();
        writeList("interests", interests);
    }

    // ---------------------------------------------------------------- inputs

    private interface OnPick {
        void pick(int index);
    }

    private void buildTabs() {
        ChipGroup tabs = findViewById(R.id.tabs);
        int[] labels = {R.string.create, R.string.saved};
        for (int i = 0; i < 2; i++) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, tabs, false);
            chip.setText(labels[i]);
            chip.setId(View.generateViewId());
            chip.setChecked(i == 0);
            final boolean savedTab = i == 1;
            chip.setOnClickListener(v -> {
                findViewById(R.id.page_create).setVisibility(savedTab ? View.GONE : View.VISIBLE);
                findViewById(R.id.page_saved).setVisibility(savedTab ? View.VISIBLE : View.GONE);
                if (savedTab) renderSaved();
            });
            tabs.addView(chip);
        }
    }

    private void buildSingleChoice(int groupId, String[] labels, int selected, final OnPick onPick) {
        ChipGroup g = findViewById(groupId);
        for (int i = 0; i < labels.length; i++) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, g, false);
            String label = labels[i];
            if (groupId == R.id.platforms) label += " · " + BioMaker.LIMITS[i];
            chip.setText(label);
            chip.setId(View.generateViewId());
            chip.setChecked(i == selected);
            final int index = i;
            chip.setOnClickListener(v -> onPick.pick(index));
            g.addView(chip);
        }
    }

    private void addInterest(String raw) {
        String s = raw.trim().replaceAll("\\s+", " ").toLowerCase(Locale.getDefault());
        if (s.isEmpty() || interests.contains(s) || interests.size() >= 8) {
            interest.setText("");
            return;
        }
        interests.add(s);
        interest.setText("");
        renderChosen();
    }

    private void renderChosen() {
        chosen.removeAllViews();
        for (final String s : interests) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_input_chip, chosen, false);
            chip.setText(BioMaker.emojiFor(s) + " " + s);
            chip.setCloseIconVisible(true);
            chip.setOnCloseIconClickListener(v -> {
                interests.remove(s);
                renderChosen();
            });
            chosen.addView(chip);
        }
    }

    private void buildSuggestions() {
        ChipGroup g = findViewById(R.id.suggested);
        for (final String s : BioMaker.SUGGESTED) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, g, false);
            chip.setCheckable(false);
            chip.setText(BioMaker.emojiFor(s) + " " + s);
            chip.setOnClickListener(v -> addInterest(s));
            g.addView(chip);
        }
    }

    // ---------------------------------------------------------------- results

    private void generate() {
        BioMaker.Input in = new BioMaker.Input();
        in.name = String.valueOf(name.getText());
        in.role = String.valueOf(role.getText());
        in.location = String.valueOf(location.getText());
        in.interests = new ArrayList<>(interests);
        in.vibe = vibe;
        in.platform = platform;
        in.emoji = emoji.isChecked();
        List<String> bios = BioMaker.make(in, seed);

        TextView title = findViewById(R.id.results_title);
        title.setVisibility(View.VISIBLE);
        LinearLayout box = findViewById(R.id.results);
        box.removeAllViews();
        int limit = BioMaker.LIMITS[platform];
        for (String b : bios) box.addView(bioCard(b, limit, false));

        View more = LayoutInflater.from(this).inflate(R.layout.btn_more, box, false);
        more.setOnClickListener(v -> {
            seed++;
            generate();
        });
        box.addView(more);

        final NestedScrollView scroll = findViewById(R.id.page_create);
        scroll.post(() -> scroll.smoothScrollTo(0, title.getTop() - dp(8)));
    }

    private View bioCard(final String text, int limit, final boolean inSaved) {
        View card = LayoutInflater.from(this).inflate(R.layout.item_bio, (LinearLayout) findViewById(R.id.results), false);
        ((TextView) card.findViewById(R.id.text)).setText(text);
        TextView count = card.findViewById(R.id.count);
        int n = text.codePointCount(0, text.length());
        if (inSaved) {
            count.setText(n + " characters");
            count.setTextColor(ContextCompat.getColor(this, R.color.c_onSurfaceVariant));
        } else {
            count.setText(n + " / " + limit + (n > limit ? " · too long" : ""));
            count.setTextColor(ContextCompat.getColor(this, n > limit ? R.color.c_error : R.color.c_onSurfaceVariant));
        }
        final MaterialButton star = card.findViewById(R.id.btn_star);
        MaterialButton copy = card.findViewById(R.id.btn_copy);
        int muted = ContextCompat.getColor(this, R.color.c_onSurfaceVariant);
        copy.setIconTint(ColorStateList.valueOf(muted));
        if (inSaved) {
            star.setIconResource(R.drawable.ic_delete);
            star.setIconTint(ColorStateList.valueOf(muted));
            star.setContentDescription(getString(R.string.delete));
            star.setOnClickListener(v -> {
                saved.remove(text);
                writeList("saved", saved);
                renderSaved();
            });
        } else {
            final boolean[] isSaved = {saved.contains(text)};
            paintStar(star, isSaved[0]);
            star.setOnClickListener(v -> {
                if (isSaved[0]) saved.remove(text);
                else saved.add(0, text);
                isSaved[0] = !isSaved[0];
                writeList("saved", saved);
                paintStar(star, isSaved[0]);
                if (isSaved[0]) Toast.makeText(this, R.string.saved_toast, Toast.LENGTH_SHORT).show();
            });
        }
        copy.setOnClickListener(v -> copy(text, v));
        card.setOnClickListener(v -> copy(text, v));
        return card;
    }

    private void paintStar(MaterialButton b, boolean on) {
        b.setIconResource(on ? R.drawable.ic_star : R.drawable.ic_star_border);
        b.setIconTint(ColorStateList.valueOf(ContextCompat.getColor(this, on ? R.color.c_primary : R.color.c_onSurfaceVariant)));
    }

    private void renderSaved() {
        LinearLayout box = findViewById(R.id.saved_list);
        box.removeAllViews();
        findViewById(R.id.no_saved).setVisibility(saved.isEmpty() ? View.VISIBLE : View.GONE);
        for (String s : saved) box.addView(bioCard(s, 0, true));
    }

    // ---------------------------------------------------------------- helpers

    private void copy(String text, View from) {
        from.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("bio", text));
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
    }

    private void readList(String key, List<String> into) {
        into.clear();
        try {
            JSONArray a = new JSONArray(prefs.getString(key, "[]"));
            for (int i = 0; i < a.length(); i++) into.add(a.getString(i));
        } catch (Exception ignored) {
        }
    }

    private void writeList(String key, List<String> list) {
        JSONArray a = new JSONArray();
        for (String s : list) a.put(s);
        prefs.edit().putString(key, a.toString()).apply();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
