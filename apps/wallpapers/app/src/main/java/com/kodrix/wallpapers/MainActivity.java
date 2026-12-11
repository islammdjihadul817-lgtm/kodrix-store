package com.kodrix.wallpapers;

import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    static final int THUMB_W = 270, THUMB_H = 525;
    static final int FILTER_ALL = -1, FILTER_FAV = -2;

    private final List<Art.Spec> shown = new ArrayList<>();
    private final ExecutorService pool = Executors.newFixedThreadPool(2);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final LruCache<String, Bitmap> cache = new LruCache<String, Bitmap>(24 * 1024 * 1024) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount();
        }
    };

    private Favorites favorites;
    private int filter = FILTER_ALL;
    private Adapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        final View fab = findViewById(R.id.fab);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, 0);
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) fab.getLayoutParams();
            lp.bottomMargin = bars.bottom + dp(20);
            fab.setLayoutParams(lp);
            RecyclerView g = findViewById(R.id.grid);
            g.setPadding(g.getPaddingLeft(), g.getPaddingTop(), g.getPaddingRight(), bars.bottom + dp(96));
            return WindowInsetsCompat.CONSUMED;
        });

        favorites = new Favorites(this);

        ChipGroup group = findViewById(R.id.filters);
        addChip(group, getString(R.string.all), FILTER_ALL, true);
        for (int i = 0; i < Art.STYLES.length; i++) addChip(group, Art.STYLES[i], i, false);
        addChip(group, "★ " + getString(R.string.favorites), FILTER_FAV, false);

        RecyclerView grid = findViewById(R.id.grid);
        grid.setLayoutManager(new GridLayoutManager(this, 2));
        adapter = new Adapter();
        grid.setAdapter(adapter);

        fab.setOnClickListener(v -> {
            Random r = new Random();
            open(new Art.Spec(r.nextInt(Art.STYLES.length), r.nextInt(Art.PALETTES.length), 10000 + r.nextInt(900000)));
        });

        reload();
    }

    @Override
    protected void onResume() {
        super.onResume();
        // favorites may have changed in the preview
        favorites = new Favorites(this);
        reload();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        pool.shutdownNow();
    }

    private void addChip(ChipGroup group, String text, final int value, boolean checked) {
        Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, group, false);
        chip.setText(text);
        chip.setId(View.generateViewId());
        chip.setChecked(checked);
        chip.setOnCheckedChangeListener((b, isChecked) -> {
            if (!isChecked) return;
            filter = value;
            reload();
        });
        group.addView(chip);
    }

    private void reload() {
        shown.clear();
        if (filter == FILTER_FAV) {
            shown.addAll(favorites.all());
        } else {
            for (Art.Spec s : Art.presets()) {
                if (filter == FILTER_ALL || s.style == filter) shown.add(s);
            }
        }
        adapter.notifyDataSetChanged();
        findViewById(R.id.empty).setVisibility(filter == FILTER_FAV && shown.isEmpty() ? View.VISIBLE : View.GONE);
        ((TextView) findViewById(R.id.count)).setText(getString(R.string.count, shown.size()));
    }

    private void open(Art.Spec s) {
        startActivity(new Intent(this, PreviewActivity.class).putExtra("key", s.key()));
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private class Holder extends RecyclerView.ViewHolder {
        final ImageView img, star;
        final TextView name;
        String key;

        Holder(View v) {
            super(v);
            img = v.findViewById(R.id.img);
            star = v.findViewById(R.id.star);
            name = v.findViewById(R.id.name);
        }
    }

    private class Adapter extends RecyclerView.Adapter<Holder> {
        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            final Holder h = new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_wall, parent, false));
            h.img.setOnClickListener(v -> {
                int pos = h.getAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) open(shown.get(pos));
            });
            h.star.setOnClickListener(v -> {
                int pos = h.getAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                boolean fav = favorites.toggle(shown.get(pos).key());
                v.animate().scaleX(1.25f).scaleY(1.25f).setDuration(110)
                        .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(110).start()).start();
                if (filter == FILTER_FAV && !fav) reload();
                else notifyItemChanged(pos);
            });
            return h;
        }

        @Override
        public void onBindViewHolder(@NonNull final Holder h, int position) {
            final Art.Spec s = shown.get(position);
            final String key = s.key();
            h.key = key;
            h.name.setText(s.name());
            h.star.setImageResource(favorites.has(key) ? R.drawable.ic_star : R.drawable.ic_star_border);
            Bitmap b = cache.get(key);
            if (b != null) {
                h.img.setImageBitmap(b);
                return;
            }
            h.img.setImageDrawable(null);
            pool.execute(() -> {
                final Bitmap made = Art.render(s, THUMB_W, THUMB_H);
                main.post(() -> {
                    cache.put(key, made);
                    if (key.equals(h.key)) {
                        h.img.setAlpha(0f);
                        h.img.setImageBitmap(made);
                        h.img.animate().alpha(1f).setDuration(180).start();
                    }
                });
            });
        }

        @Override
        public int getItemCount() {
            return shown.size();
        }
    }
}
