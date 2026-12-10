package com.kodrix.notes;

import android.content.Intent;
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
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.Date;
import java.util.List;

/** Write or edit one note. Saves by itself when you leave. */
public class NoteActivity extends AppCompatActivity {

    public static final String EXTRA_ID = "id";
    public static final String EXTRA_FOLDER = "folder";

    private NoteStore store;
    private Note note;
    private boolean deleted = false;

    private View root;
    private EditText title, body;
    private TextView meta;
    private MaterialButton favoriteButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_note);
        root = findViewById(R.id.root);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        store = new NoteStore(this);
        long id = getIntent().getLongExtra(EXTRA_ID, -1);
        note = id == -1 ? null : store.get(id);
        if (note == null) {
            note = new Note();
            note.id = System.currentTimeMillis();
            note.createdAt = note.id;
            note.updatedAt = note.id;
            String f = getIntent().getStringExtra(EXTRA_FOLDER);
            if (f != null) note.folder = f;
        }

        title = findViewById(R.id.title);
        body = findViewById(R.id.body);
        meta = findViewById(R.id.meta);
        favoriteButton = findViewById(R.id.btn_favorite);

        title.setText(note.title);
        body.setText(note.body);
        if (note.isBlank()) title.requestFocus();

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        favoriteButton.setOnClickListener(v -> {
            note.favorite = !note.favorite;
            v.animate().scaleX(1.25f).scaleY(1.25f).setDuration(110)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(110).start()).start();
            applyStyle();
        });
        findViewById(R.id.btn_color).setOnClickListener(v -> pickColor());
        findViewById(R.id.btn_folder).setOnClickListener(v -> pickFolder());
        findViewById(R.id.btn_share).setOnClickListener(v -> share());
        findViewById(R.id.btn_delete).setOnClickListener(v -> confirmDelete());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finish();
            }
        });

        applyStyle();
    }

    @Override
    protected void onPause() {
        super.onPause();
        save();
    }

    private void save() {
        if (deleted) return;
        String t = title.getText().toString();
        String b = body.getText().toString();
        boolean changed = !t.equals(note.title) || !b.equals(note.body);
        note.title = t;
        note.body = b;
        if (note.isBlank()) {
            store.delete(note.id);           // empty notes aren't kept
            return;
        }
        if (changed) note.updatedAt = System.currentTimeMillis();
        store.put(note);
    }

    /** Paints the whole screen in the note's color and updates the icons. */
    private void applyStyle() {
        int bg = ContextCompat.getColor(this, Note.BACKGROUNDS[note.color]);
        int fg = ContextCompat.getColor(this, Note.FOREGROUNDS[note.color]);
        root.setBackgroundColor(bg);
        getWindow().getDecorView().setBackgroundColor(bg);
        boolean light = ColorUtils.calculateLuminance(bg) > 0.5;
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightStatusBars(light);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView()).setAppearanceLightNavigationBars(light);

        title.setTextColor(fg);
        body.setTextColor(fg);
        title.setHintTextColor(ColorUtils.setAlphaComponent(fg, 110));
        body.setHintTextColor(ColorUtils.setAlphaComponent(fg, 110));
        meta.setTextColor(ColorUtils.setAlphaComponent(fg, 170));

        ColorStateList tint = ColorStateList.valueOf(fg);
        int[] icons = {R.id.btn_back, R.id.btn_favorite, R.id.btn_color, R.id.btn_folder, R.id.btn_share, R.id.btn_delete};
        for (int id : icons) ((MaterialButton) findViewById(id)).setIconTint(tint);
        favoriteButton.setIconResource(note.favorite ? R.drawable.ic_star : R.drawable.ic_star_border);

        String edited = "Edited " + DateFormat.getMediumDateFormat(this).format(new Date(note.updatedAt))
                + ", " + DateFormat.getTimeFormat(this).format(new Date(note.updatedAt));
        meta.setText(note.folder.isEmpty() ? edited : edited + " · " + note.folder);
    }

    private void pickColor() {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        View view = LayoutInflater.from(this).inflate(R.layout.sheet_colors, null);
        LinearLayout swatches = view.findViewById(R.id.swatches);
        int size = dp(48);
        for (int i = 0; i < Note.BACKGROUNDS.length; i++) {
            View swatch = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, size, 1f);
            lp.setMargins(dp(4), 0, dp(4), 0);
            swatch.setLayoutParams(lp);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(ContextCompat.getColor(this, Note.BACKGROUNDS[i]));
            int ring = i == note.color ? dp(3) : dp(1);
            d.setStroke(ring, ContextCompat.getColor(this, i == note.color ? R.color.c_primary : R.color.c_outlineVariant));
            swatch.setBackground(d);
            swatch.setContentDescription("Color " + (i + 1));
            final int index = i;
            swatch.setOnClickListener(v -> {
                note.color = index;
                note.updatedAt = System.currentTimeMillis();
                applyStyle();
                sheet.dismiss();
            });
            swatches.addView(swatch);
        }
        sheet.setContentView(view);
        sheet.show();
    }

    private void pickFolder() {
        final List<String> folders = store.folders();
        final String[] items = new String[folders.size() + 2];
        items[0] = getString(R.string.no_folder);
        for (int i = 0; i < folders.size(); i++) items[i + 1] = folders.get(i);
        items[items.length - 1] = getString(R.string.new_folder);
        int checked = note.folder.isEmpty() ? 0 : folders.indexOf(note.folder) + 1;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.folder)
                .setSingleChoiceItems(items, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == items.length - 1) {
                        askNewFolder();
                        return;
                    }
                    note.folder = which == 0 ? "" : folders.get(which - 1);
                    applyStyle();
                })
                .show();
    }

    private void askNewFolder() {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_folder, null);
        final TextInputEditText input = view.findViewById(R.id.folder_input);
        final TextInputLayout layout = view.findViewById(R.id.folder_layout);
        final androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.new_folder)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.create, null)
                .show();
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = String.valueOf(input.getText()).trim();
            if (name.isEmpty()) {
                layout.setError(getString(R.string.folder_name));
                return;
            }
            store.addFolder(name);
            note.folder = name;
            applyStyle();
            dialog.dismiss();
        });
    }

    private void share() {
        String t = title.getText().toString().trim();
        String b = body.getText().toString().trim();
        String text = t.isEmpty() ? b : (b.isEmpty() ? t : t + "\n\n" + b);
        if (text.isEmpty()) return;
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, t);
        send.putExtra(Intent.EXTRA_TEXT, text);
        startActivity(Intent.createChooser(send, getString(R.string.share)));
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_title)
                .setMessage(R.string.delete_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    deleted = true;
                    store.delete(note.id);
                    finish();
                })
                .show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
