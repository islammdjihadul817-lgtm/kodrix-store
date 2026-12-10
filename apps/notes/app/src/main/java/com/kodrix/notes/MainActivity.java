package com.kodrix.notes;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.widget.ImageViewCompat;
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.StaggeredGridLayoutManager;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import android.content.res.ColorStateList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static final String ALL = "\u0000all";
    private static final String FAVORITES = "\u0000fav";

    private NoteStore store;
    private List<Note> notes = new ArrayList<>();
    private final List<Note> shown = new ArrayList<>();
    private String folder = ALL;
    private String query = "";

    private NoteAdapter adapter;
    private TextView count;
    private View empty;
    private TextView emptyTitle, emptyBody;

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

        store = new NoteStore(this);
        if (!store.exists()) addExamples();

        count = findViewById(R.id.count);
        empty = findViewById(R.id.empty);
        emptyTitle = findViewById(R.id.empty_title);
        emptyBody = findViewById(R.id.empty_body);

        RecyclerView list = findViewById(R.id.list);
        StaggeredGridLayoutManager grid = new StaggeredGridLayoutManager(2, StaggeredGridLayoutManager.VERTICAL);
        grid.setGapStrategy(StaggeredGridLayoutManager.GAP_HANDLING_MOVE_ITEMS_BETWEEN_SPANS);
        list.setLayoutManager(grid);
        adapter = new NoteAdapter();
        list.setAdapter(adapter);

        EditText search = findViewById(R.id.search);
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int c, int a) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                query = s.toString().trim();
                applyFilter();
            }
        });

        findViewById(R.id.fab).setOnClickListener(v -> openNote(-1));
    }

    @Override
    protected void onResume() {
        super.onResume();
        // coming back from the editor: reload everything
        notes = store.load();
        buildFolderChips();
        applyFilter();
    }

    private void openNote(long id) {
        Intent intent = new Intent(this, NoteActivity.class);
        intent.putExtra(NoteActivity.EXTRA_ID, id);
        if (id == -1 && !folder.equals(ALL) && !folder.equals(FAVORITES)) intent.putExtra(NoteActivity.EXTRA_FOLDER, folder);
        startActivity(intent);
    }

    // ---------------------------------------------------------------- folders

    private void buildFolderChips() {
        ChipGroup group = findViewById(R.id.folders);
        group.removeAllViews();
        List<String> folders = store.folders();
        if (!folder.equals(ALL) && !folder.equals(FAVORITES) && !folders.contains(folder)) folder = ALL;

        addChip(group, getString(R.string.all), ALL);
        addChip(group, getString(R.string.favorites), FAVORITES);
        for (String f : folders) addChip(group, f, f);

        Chip add = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, group, false);
        add.setText(R.string.new_folder);
        add.setCheckable(false);
        add.setOnClickListener(v -> askNewFolder());
        group.addView(add);
    }

    private void addChip(ChipGroup group, String label, final String key) {
        Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, group, false);
        chip.setText(label);
        chip.setId(View.generateViewId());
        chip.setChecked(key.equals(folder));
        chip.setOnClickListener(v -> {
            folder = key;
            ((Chip) v).setChecked(true);
            applyFilter();
        });
        if (!key.equals(ALL) && !key.equals(FAVORITES)) {
            chip.setOnLongClickListener(v -> {
                new MaterialAlertDialogBuilder(this)
                        .setTitle(getString(R.string.delete_folder) + " \"" + key + "\"?")
                        .setMessage(R.string.delete_folder_body)
                        .setNegativeButton(R.string.cancel, null)
                        .setPositiveButton(R.string.delete, (d, w) -> {
                            store.deleteFolder(key);
                            if (folder.equals(key)) folder = ALL;
                            notes = store.load();
                            buildFolderChips();
                            applyFilter();
                        })
                        .show();
                return true;
            });
        }
        group.addView(chip);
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
            folder = name;
            buildFolderChips();
            applyFilter();
            dialog.dismiss();
        });
    }

    // ---------------------------------------------------------------- list

    private void applyFilter() {
        shown.clear();
        for (Note n : notes) {
            if (folder.equals(FAVORITES) && !n.favorite) continue;
            if (!folder.equals(ALL) && !folder.equals(FAVORITES) && !n.folder.equals(folder)) continue;
            if (!query.isEmpty() && !n.matches(query)) continue;
            shown.add(n);
        }
        // favorites first, then most recently edited
        Collections.sort(shown, (a, b) -> {
            if (a.favorite != b.favorite) return a.favorite ? -1 : 1;
            return Long.compare(b.updatedAt, a.updatedAt);
        });
        adapter.notifyDataSetChanged();

        count.setText(notes.size() == 1 ? "1 note" : notes.size() + " notes");
        boolean isEmpty = shown.isEmpty();
        empty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        if (isEmpty) {
            boolean searching = !query.isEmpty();
            emptyTitle.setVisibility(searching ? View.GONE : View.VISIBLE);
            emptyBody.setText(searching ? R.string.empty_search : R.string.empty_body);
        }
    }

    private class NoteAdapter extends RecyclerView.Adapter<NoteAdapter.Holder> {

        class Holder extends RecyclerView.ViewHolder {
            final MaterialCardView card;
            final TextView title, body, meta;
            final ImageView star;

            Holder(View v) {
                super(v);
                card = v.findViewById(R.id.card);
                title = v.findViewById(R.id.title);
                body = v.findViewById(R.id.body);
                meta = v.findViewById(R.id.meta);
                star = v.findViewById(R.id.star);
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_note, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            final Note n = shown.get(position);
            int bg = ContextCompat.getColor(MainActivity.this, Note.BACKGROUNDS[n.color]);
            int fg = ContextCompat.getColor(MainActivity.this, Note.FOREGROUNDS[n.color]);
            h.card.setCardBackgroundColor(bg);
            // plain notes get a thin outline so they don't melt into the background
            h.card.setStrokeWidth(n.color == 0 ? Math.round(getResources().getDisplayMetrics().density) : 0);

            h.title.setText(n.title);
            h.title.setVisibility(n.title.isEmpty() ? View.GONE : View.VISIBLE);
            h.title.setTextColor(fg);
            h.body.setText(n.body);
            h.body.setVisibility(n.body.isEmpty() ? View.GONE : View.VISIBLE);
            h.body.setTextColor(fg);
            h.body.setAlpha(0.85f);

            String when = DateUtils.getRelativeTimeSpanString(n.updatedAt, System.currentTimeMillis(),
                    DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString();
            h.meta.setText(n.folder.isEmpty() ? when : when + " · " + n.folder);
            h.meta.setTextColor(fg);
            h.meta.setAlpha(0.7f);
            h.star.setVisibility(n.favorite ? View.VISIBLE : View.GONE);
            ImageViewCompat.setImageTintList(h.star, ColorStateList.valueOf(fg));

            h.itemView.setOnClickListener(v -> openNote(n.id));
        }

        @Override
        public int getItemCount() {
            return shown.size();
        }
    }

    private void addExamples() {
        long now = System.currentTimeMillis();
        String[][] examples = {
                {"Welcome to Notes", "Tap + to write a note. Everything saves by itself.\n\nOpen a note to change its color, star it, put it in a folder or share it.", "1", "true", ""},
                {"Shopping", "Milk\nRice\nEggs\nCoffee", "2", "false", "Personal"},
                {"Ideas", "Long-press a folder chip to delete the folder. Notes inside stay safe.", "3", "false", ""},
        };
        List<Note> list = new ArrayList<>();
        for (int i = 0; i < examples.length; i++) {
            Note n = new Note();
            n.id = now + i;
            n.title = examples[i][0];
            n.body = examples[i][1];
            n.color = Integer.parseInt(examples[i][2]);
            n.favorite = Boolean.parseBoolean(examples[i][3]);
            n.folder = examples[i][4];
            n.createdAt = now - i * 60000L;
            n.updatedAt = n.createdAt;
            list.add(n);
        }
        store.save(list);
        store.addFolder("Personal");
    }
}
