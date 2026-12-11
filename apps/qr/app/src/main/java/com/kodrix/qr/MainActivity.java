package com.kodrix.qr;

import android.Manifest;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputLayout;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_STORAGE = 9;
    private static final int[] COLORS = {0xFF111827, 0xFF0E7490, 0xFF1D4ED8, 0xFF7C3AED, 0xFFBE123C, 0xFF15803D, 0xFFC2410C};
    private static final int[] CREATE_KINDS = {Codes.TEXT, Codes.URL, Codes.WIFI, Codes.PHONE, Codes.EMAIL};

    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());

    private History history;
    private HistoryAdapter adapter;
    private int tab = 0;

    // create page
    private int createKind = Codes.TEXT;
    private int color = COLORS[0];
    private Bitmap made;
    private String madeText = "";
    private final Runnable regen = this::regenerate;
    private ObjectAnimator scanLine;

    private final ActivityResultLauncher<ScanOptions> scanner = registerForActivityResult(new ScanContract(), result -> {
        if (result.getContents() != null) found(result.getContents(), result.getFormatName());
    });

    private final ActivityResultLauncher<String> photoPicker = registerForActivityResult(
            new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) readPhoto(uri);
            });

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

        history = new History(this);

        ChipGroup tabs = findViewById(R.id.tabs);
        int[] names = {R.string.tab_scan, R.string.tab_create, R.string.tab_history};
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, tabs, false);
            chip.setText(names[i]);
            chip.setId(View.generateViewId());
            chip.setChecked(i == 0);
            chip.setOnCheckedChangeListener((b, checked) -> {
                if (checked) showTab(index);
            });
            tabs.addView(chip);
        }

        setupScan();
        setupCreate();
        setupHistory();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (scanLine != null && tab == 0) scanLine.start();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (scanLine != null) scanLine.cancel();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdownNow();
    }

    private void showTab(int index) {
        tab = index;
        findViewById(R.id.page_scan).setVisibility(index == 0 ? View.VISIBLE : View.GONE);
        findViewById(R.id.page_create).setVisibility(index == 1 ? View.VISIBLE : View.GONE);
        findViewById(R.id.page_history).setVisibility(index == 2 ? View.VISIBLE : View.GONE);
        if (index == 0) scanLine.start();
        else scanLine.cancel();
        if (index == 2) refreshHistory();
    }

    // ---------------------------------------------------------------- scan

    private void setupScan() {
        final View line = findViewById(R.id.scan_line);
        scanLine = ObjectAnimator.ofFloat(line, View.TRANSLATION_Y, 0f, dp(134));
        scanLine.setDuration(1600);
        scanLine.setRepeatMode(ValueAnimator.REVERSE);
        scanLine.setRepeatCount(ValueAnimator.INFINITE);

        findViewById(R.id.btn_scan).setOnClickListener(v -> {
            ScanOptions o = new ScanOptions();
            o.setDesiredBarcodeFormats(ScanOptions.ALL_CODE_TYPES);
            o.setPrompt(getString(R.string.scan_prompt));
            o.setBeepEnabled(false);
            o.setOrientationLocked(false);
            scanner.launch(o);
        });
        findViewById(R.id.btn_photo).setOnClickListener(v -> photoPicker.launch("image/*"));
    }

    private void readPhoto(final Uri uri) {
        io.execute(() -> {
            String[] res = null;
            try {
                Bitmap b = loadScaled(uri, 1600);
                if (b != null) res = Codes.read(b);
            } catch (Exception ignored) {
            }
            final String[] found = res;
            main.post(() -> {
                if (isFinishing()) return;
                if (found == null) Toast.makeText(this, R.string.not_found, Toast.LENGTH_SHORT).show();
                else found(found[0], found[1]);
            });
        });
    }

    private Bitmap loadScaled(Uri uri, int max) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, o);
        }
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / sample > max) sample *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = sample;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            return BitmapFactory.decodeStream(in, null, o2);
        }
    }

    private void found(String text, String format) {
        history.add(text, format == null ? "QR_CODE" : format, false);
        refreshHistory();
        showResult(text, format, false, System.currentTimeMillis());
    }

    private void showResult(final String text, String format, boolean created, long time) {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = LayoutInflater.from(this).inflate(R.layout.sheet_result, null);
        final int kind = Codes.kindOf(text);
        ((ImageView) v.findViewById(R.id.icon)).setImageResource(Codes.KIND_ICONS[kind]);
        ((TextView) v.findViewById(R.id.kind)).setText(Codes.KIND_NAMES[kind]);
        String fmt = format == null ? "" : prettyFormat(format) + " · ";
        ((TextView) v.findViewById(R.id.meta)).setText(fmt + getString(created ? R.string.created : R.string.scanned)
                + " " + DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS));
        ((TextView) v.findViewById(R.id.text)).setText(Codes.pretty(text));

        TextView open = v.findViewById(R.id.btn_open);
        String label = openLabel(kind);
        if (label == null) open.setVisibility(View.GONE);
        else open.setText(label);
        open.setOnClickListener(b -> {
            open(text, kind);
            sheet.dismiss();
        });
        v.findViewById(R.id.btn_copy).setOnClickListener(b -> {
            copy(kind == Codes.WIFI ? Codes.wifiField(text.trim(), "P") : Codes.pretty(text));
            sheet.dismiss();
        });
        v.findViewById(R.id.btn_share).setOnClickListener(b -> {
            startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, Codes.pretty(text)), null));
            sheet.dismiss();
        });
        sheet.setContentView(v);
        sheet.show();
    }

    private static String prettyFormat(String f) {
        if (f.equals("QR_CODE")) return "QR code";
        return f.replace('_', ' ');
    }

    private String openLabel(int kind) {
        switch (kind) {
            case Codes.URL: return "Open link";
            case Codes.WIFI: return "Copy password & open Wi‑Fi";
            case Codes.PHONE: return "Call";
            case Codes.EMAIL: return "Write email";
            case Codes.PRODUCT: return "Search the web";
            default: return null;
        }
    }

    private void open(String text, int kind) {
        String t = text.trim();
        Intent i;
        switch (kind) {
            case Codes.URL:
                i = new Intent(Intent.ACTION_VIEW, Uri.parse(t.matches("(?i)^https?://.*") ? t : "https://" + t));
                break;
            case Codes.WIFI:
                String pass = Codes.wifiField(t, "P");
                if (!pass.isEmpty()) copy(pass);
                i = new Intent(Settings.ACTION_WIFI_SETTINGS);
                break;
            case Codes.PHONE:
                i = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(Codes.pretty(t))));
                break;
            case Codes.EMAIL:
                String to = Codes.pretty(t).split("\n")[0];
                i = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + to));
                break;
            default:
                i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(t)));
                break;
        }
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show();
        }
    }

    // ---------------------------------------------------------------- create

    private void setupCreate() {
        ChipGroup types = findViewById(R.id.types);
        for (final int k : CREATE_KINDS) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, types, false);
            chip.setText(Codes.KIND_NAMES[k]);
            chip.setId(View.generateViewId());
            chip.setChecked(k == createKind);
            chip.setOnCheckedChangeListener((b, checked) -> {
                if (!checked) return;
                createKind = k;
                applyKind();
            });
            types.addView(chip);
        }

        TextWatcher w = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                main.removeCallbacks(regen);
                main.postDelayed(regen, 220);
            }
        };
        ((EditText) findViewById(R.id.in_main)).addTextChangedListener(w);
        ((EditText) findViewById(R.id.in_pass)).addTextChangedListener(w);

        buildSwatches();
        findViewById(R.id.btn_share).setOnClickListener(v -> shareCode());
        findViewById(R.id.btn_save).setOnClickListener(v -> saveCode());
        applyKind();
    }

    private void applyKind() {
        TextInputLayout box = findViewById(R.id.box_main);
        EditText in = findViewById(R.id.in_main);
        findViewById(R.id.box_pass).setVisibility(createKind == Codes.WIFI ? View.VISIBLE : View.GONE);
        switch (createKind) {
            case Codes.URL:
                box.setHint(getString(R.string.hint_link));
                in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
                break;
            case Codes.WIFI:
                box.setHint(getString(R.string.hint_ssid));
                in.setInputType(InputType.TYPE_CLASS_TEXT);
                break;
            case Codes.PHONE:
                box.setHint(getString(R.string.hint_phone));
                in.setInputType(InputType.TYPE_CLASS_PHONE);
                break;
            case Codes.EMAIL:
                box.setHint(getString(R.string.hint_email));
                in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
                break;
            default:
                box.setHint(getString(R.string.hint_text));
                in.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
                break;
        }
        regenerate();
    }

    private String content() {
        String main = ((EditText) findViewById(R.id.in_main)).getText().toString().trim();
        if (main.isEmpty()) return "";
        switch (createKind) {
            case Codes.URL:
                return main.matches("(?i)^[a-z][a-z0-9+.-]*://.*") ? main : "https://" + main;
            case Codes.WIFI:
                return Codes.wifi(main, ((EditText) findViewById(R.id.in_pass)).getText().toString());
            case Codes.PHONE:
                return "tel:" + main.replaceAll("[^0-9+]", "");
            case Codes.EMAIL:
                return "mailto:" + main;
            default:
                return main;
        }
    }

    private void regenerate() {
        final String text = content();
        final int col = color;
        ImageView img = findViewById(R.id.qr_img);
        TextView empty = findViewById(R.id.qr_empty);
        if (text.isEmpty()) {
            made = null;
            madeText = "";
            img.setImageDrawable(null);
            empty.setVisibility(View.VISIBLE);
            setCreateButtons(false);
            return;
        }
        io.execute(() -> {
            final Bitmap b = Codes.draw(text, 900, col);
            main.post(() -> {
                if (isFinishing() || !text.equals(content()) || col != color) return;
                made = b;
                madeText = b == null ? "" : text;
                ImageView iv = findViewById(R.id.qr_img);
                iv.setImageBitmap(b);
                findViewById(R.id.qr_empty).setVisibility(b == null ? View.VISIBLE : View.GONE);
                setCreateButtons(b != null);
            });
        });
    }

    private void setCreateButtons(boolean on) {
        findViewById(R.id.btn_share).setEnabled(on);
        findViewById(R.id.btn_save).setEnabled(on);
    }

    private void buildSwatches() {
        LinearLayout box = findViewById(R.id.colors);
        box.removeAllViews();
        for (final int c : COLORS) {
            View v = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(36), dp(36));
            lp.setMarginEnd(dp(10));
            v.setLayoutParams(lp);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            d.setColor(c);
            if (c == color) d.setStroke(dp(3), ContextCompat.getColor(this, R.color.c_primaryContainer));
            v.setBackground(d);
            v.setScaleX(c == color ? 1.12f : 1f);
            v.setScaleY(c == color ? 1.12f : 1f);
            v.setOnClickListener(x -> {
                color = c;
                buildSwatches();
                regenerate();
            });
            box.addView(v);
        }
    }

    private void shareCode() {
        if (made == null) return;
        final Bitmap b = made;
        final String text = madeText;
        io.execute(() -> {
            Uri uri = null;
            try {
                File dir = new File(getCacheDir(), "codes");
                if (!dir.exists()) dir.mkdirs();
                File f = new File(dir, "qr-code.png");
                try (FileOutputStream out = new FileOutputStream(f)) {
                    b.compress(Bitmap.CompressFormat.PNG, 100, out);
                }
                uri = FileProvider.getUriForFile(this, "com.kodrix.qr.files", f);
            } catch (Exception ignored) {
            }
            final Uri u = uri;
            main.post(() -> {
                if (isFinishing()) return;
                if (u == null) {
                    Toast.makeText(this, R.string.failed, Toast.LENGTH_SHORT).show();
                    return;
                }
                history.add(text, "QR_CODE", true);
                Intent i = new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, u)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                i.setClipData(ClipData.newRawUri("qr", u));
                startActivity(Intent.createChooser(i, null));
            });
        });
    }

    private void saveCode() {
        if (made == null) return;
        if (Build.VERSION.SDK_INT < 29 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, REQ_STORAGE);
            return;
        }
        final Bitmap b = made;
        final String text = madeText;
        io.execute(() -> {
            boolean ok;
            try {
                writeImage(b, "QR_" + System.currentTimeMillis() + ".png");
                ok = true;
            } catch (Exception e) {
                ok = false;
            }
            final boolean success = ok;
            main.post(() -> {
                if (isFinishing()) return;
                if (success) history.add(text, "QR_CODE", true);
                Toast.makeText(this, success ? R.string.saved : R.string.failed, Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void writeImage(Bitmap b, String name) throws Exception {
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues cv = new ContentValues();
            cv.put(MediaStore.Images.Media.DISPLAY_NAME, name);
            cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
            cv.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/QR Codes");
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
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "QR Codes");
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
        if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) saveCode();
        else Toast.makeText(this, R.string.need_storage, Toast.LENGTH_SHORT).show();
    }

    // ---------------------------------------------------------------- history

    private void setupHistory() {
        RecyclerView list = findViewById(R.id.history);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HistoryAdapter();
        list.setAdapter(adapter);
        findViewById(R.id.btn_clear).setOnClickListener(v -> new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.clear_q)
                .setMessage(R.string.clear_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.clear, (d, w) -> {
                    history.clear();
                    refreshHistory();
                })
                .show());
        refreshHistory();
    }

    private void refreshHistory() {
        adapter.notifyDataSetChanged();
        boolean empty = history.items.isEmpty();
        findViewById(R.id.history_empty).setVisibility(empty ? View.VISIBLE : View.GONE);
        findViewById(R.id.history_bar).setVisibility(empty ? View.GONE : View.VISIBLE);
        int n = history.items.size();
        ((TextView) findViewById(R.id.history_count)).setText(n + (n == 1 ? " code" : " codes"));
    }

    private class Holder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView text, meta;

        Holder(View v) {
            super(v);
            icon = v.findViewById(R.id.icon);
            text = v.findViewById(R.id.text);
            meta = v.findViewById(R.id.meta);
        }
    }

    private class HistoryAdapter extends RecyclerView.Adapter<Holder> {
        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            final Holder h = new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_history, parent, false));
            h.itemView.setOnClickListener(v -> {
                int pos = h.getAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                History.Item it = history.items.get(pos);
                showResult(it.text, it.format, it.created, it.time);
            });
            h.itemView.findViewById(R.id.delete).setOnClickListener(v -> {
                final int pos = h.getAdapterPosition();
                if (pos == RecyclerView.NO_POSITION) return;
                final History.Item removed = history.remove(pos);
                notifyItemRemoved(pos);
                refreshCountsOnly();
                Snackbar.make(findViewById(R.id.main), R.string.deleted, Snackbar.LENGTH_LONG)
                        .setAction(R.string.undo, x -> {
                            history.insert(pos, removed);
                            refreshHistory();
                        }).show();
            });
            return h;
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            History.Item it = history.items.get(position);
            int kind = Codes.kindOf(it.text);
            h.icon.setImageResource(Codes.KIND_ICONS[kind]);
            h.text.setText(Codes.pretty(it.text).replace('\n', ' '));
            h.meta.setText(Codes.KIND_NAMES[kind] + " · " + getString(it.created ? R.string.created : R.string.scanned) + " · "
                    + DateUtils.getRelativeTimeSpanString(it.time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS));
        }

        @Override
        public int getItemCount() {
            return history.items.size();
        }
    }

    private void refreshCountsOnly() {
        boolean empty = history.items.isEmpty();
        findViewById(R.id.history_empty).setVisibility(empty ? View.VISIBLE : View.GONE);
        findViewById(R.id.history_bar).setVisibility(empty ? View.GONE : View.VISIBLE);
        int n = history.items.size();
        ((TextView) findViewById(R.id.history_count)).setText(n + (n == 1 ? " code" : " codes"));
    }

    // ---------------------------------------------------------------- helpers

    private void copy(String text) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("code", text));
        Toast.makeText(this, R.string.copied, Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
