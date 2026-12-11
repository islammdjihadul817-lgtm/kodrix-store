package com.kodrix.wallpapers;

import android.Manifest;
import android.app.WallpaperManager;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.DisplayMetrics;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PreviewActivity extends AppCompatActivity {

    private static final int REQ_STORAGE = 7;

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private Art.Spec spec;
    private Bitmap current;
    private Favorites favorites;
    private ImageView img;
    private int screenW, screenH;
    private boolean chrome = true;
    private int renderToken = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_preview);
        final View top = findViewById(R.id.top), bottom = findViewById(R.id.bottom);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            top.setPadding(dp(12), bars.top + dp(8), dp(12), dp(8));
            bottom.setPadding(dp(16), dp(16), dp(16), bars.bottom + dp(16));
            return insets;
        });

        String key = savedInstanceState != null ? savedInstanceState.getString("key") : getIntent().getStringExtra("key");
        try {
            spec = Art.Spec.parse(key);
        } catch (Exception e) {
            spec = new Art.Spec(0, 0, 7);
        }
        favorites = new Favorites(this);

        DisplayMetrics dm = new DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(dm);
        screenW = Math.min(dm.widthPixels, dm.heightPixels);
        screenH = Math.max(dm.widthPixels, dm.heightPixels);

        img = findViewById(R.id.img);
        img.setOnClickListener(v -> toggleChrome());
        findViewById(R.id.back).setOnClickListener(v -> finish());
        findViewById(R.id.star).setOnClickListener(v -> {
            favorites.toggle(spec.key());
            updateStar();
            v.animate().scaleX(1.2f).scaleY(1.2f).setDuration(110)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(110).start()).start();
        });
        findViewById(R.id.btn_style).setOnClickListener(v -> {
            spec = new Art.Spec((spec.style + 1) % Art.STYLES.length, spec.palette, spec.seed);
            render();
        });
        findViewById(R.id.btn_colors).setOnClickListener(v -> {
            spec = new Art.Spec(spec.style, (spec.palette + 1) % Art.PALETTES.length, spec.seed);
            render();
        });
        findViewById(R.id.btn_shuffle).setOnClickListener(v -> {
            spec = new Art.Spec(spec.style, spec.palette, 10000 + new Random().nextInt(900000));
            render();
        });
        findViewById(R.id.btn_save).setOnClickListener(v -> save());
        findViewById(R.id.btn_set).setOnClickListener(v -> askWhere());

        render();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("key", spec.key());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }

    private void render() {
        ((TextView) findViewById(R.id.title)).setText(spec.name());
        updateStar();
        final Art.Spec s = spec;
        final int token = ++renderToken;
        busy(true);
        io.execute(() -> {
            final Bitmap b = Art.render(s, screenW, screenH);
            main.post(() -> {
                if (isFinishing() || token != renderToken) return;
                busy(false);
                current = b;
                img.setImageBitmap(b);
                img.setAlpha(0.4f);
                img.animate().alpha(1f).setDuration(220).start();
            });
        });
    }

    private void updateStar() {
        ((ImageButton) findViewById(R.id.star)).setImageResource(
                favorites.has(spec.key()) ? R.drawable.ic_star : R.drawable.ic_star_border);
    }

    private void toggleChrome() {
        chrome = !chrome;
        float a = chrome ? 1f : 0f;
        for (int id : new int[]{R.id.top, R.id.bottom}) {
            final View v = findViewById(id);
            if (chrome) v.setVisibility(View.VISIBLE);
            v.animate().alpha(a).setDuration(180).withEndAction(() -> {
                if (!chrome) v.setVisibility(View.INVISIBLE);
            }).start();
        }
    }

    private void busy(boolean on) {
        findViewById(R.id.busy).setVisibility(on ? View.VISIBLE : View.GONE);
        findViewById(R.id.btn_set).setEnabled(!on);
        findViewById(R.id.btn_save).setEnabled(!on);
    }

    // ---------------------------------------------------------------- set

    private void askWhere() {
        if (current == null) return;
        String[] items = Build.VERSION.SDK_INT >= 24
                ? new String[]{getString(R.string.home), getString(R.string.lock), getString(R.string.both)}
                : new String[]{getString(R.string.both)};
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.set_where)
                .setItems(items, (d, which) -> {
                    int flags;
                    if (which == 0) flags = WallpaperManager.FLAG_SYSTEM;
                    else if (which == 1) flags = WallpaperManager.FLAG_LOCK;
                    else flags = WallpaperManager.FLAG_SYSTEM | WallpaperManager.FLAG_LOCK;
                    apply(flags);
                })
                .show();
    }

    private void apply(final int flags) {
        final Bitmap b = current;
        busy(true);
        io.execute(() -> {
            boolean ok;
            try {
                WallpaperManager.getInstance(this).setBitmap(b, null, true, flags);
                ok = true;
            } catch (Exception e) {
                ok = false;
            }
            final boolean success = ok;
            main.post(() -> {
                if (isFinishing()) return;
                busy(false);
                Toast.makeText(this, success ? R.string.done_set : R.string.failed, Toast.LENGTH_SHORT).show();
            });
        });
    }

    // ---------------------------------------------------------------- save

    private void save() {
        if (current == null) return;
        if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE);
            return;
        }
        final Bitmap b = current;
        final String name = "KODRIX_" + spec.key() + ".png";
        busy(true);
        io.execute(() -> {
            boolean ok;
            try {
                write(b, name);
                ok = true;
            } catch (Exception e) {
                ok = false;
            }
            final boolean success = ok;
            main.post(() -> {
                if (isFinishing()) return;
                busy(false);
                Toast.makeText(this, success ? R.string.done_save : R.string.failed, Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void write(Bitmap b, String name) throws Exception {
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Wallpapers");
            cv.put(MediaStore.Images.Media.IS_PENDING, 1);
            Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) throw new IllegalStateException("insert failed");
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                if (out == null || !b.compress(Bitmap.CompressFormat.PNG, 100, out)) throw new IllegalStateException("write failed");
            }
            cv.clear();
            cv.put(MediaStore.Images.Media.IS_PENDING, 0);
            getContentResolver().update(uri, cv, null, null);
        } else {
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Wallpapers");
            if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("no folder");
            File f = new File(dir, name);
            try (FileOutputStream out = new FileOutputStream(f)) {
                b.compress(Bitmap.CompressFormat.PNG, 100, out);
            }
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DATA, f.getAbsolutePath());
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_STORAGE) return;
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) save();
        else Toast.makeText(this, R.string.need_storage, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
