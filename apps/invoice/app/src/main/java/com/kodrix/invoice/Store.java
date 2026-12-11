package com.kodrix.invoice;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Invoices in one JSON file; business details in SharedPreferences. */
public class Store {
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private final File file;
    public final SharedPreferences prefs;

    public Store(Context c) {
        file = new File(c.getFilesDir(), "invoices.json");
        prefs = c.getSharedPreferences("business", Context.MODE_PRIVATE);
    }

    public boolean exists() {
        return file.exists();
    }

    public List<Invoice> load() {
        List<Invoice> list = new ArrayList<>();
        if (!file.exists()) return list;
        try (InputStream in = new FileInputStream(file)) {
            byte[] b = new byte[(int) file.length()];
            int read = 0;
            while (read < b.length) {
                int n = in.read(b, read, b.length - read);
                if (n < 0) break;
                read += n;
            }
            JSONArray arr = new JSONArray(new String(b, 0, read, UTF8));
            for (int i = 0; i < arr.length(); i++) list.add(Invoice.fromJson(arr.getJSONObject(i)));
        } catch (Exception ignored) {
        }
        return list;
    }

    public void save(List<Invoice> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Invoice v : list) arr.put(v.toJson());
            byte[] data = arr.toString().getBytes(UTF8);
            File tmp = new File(file.getPath() + ".tmp");
            try (OutputStream out = new FileOutputStream(tmp)) {
                out.write(data);
            }
            if (!tmp.renameTo(file)) {
                try (OutputStream out = new FileOutputStream(file)) {
                    out.write(data);
                }
            }
        } catch (Exception ignored) {
        }
    }

    public Invoice get(long id) {
        for (Invoice v : load()) if (v.id == id) return v;
        return null;
    }

    public void put(Invoice inv) {
        List<Invoice> all = load();
        boolean found = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id == inv.id) {
                all.set(i, inv);
                found = true;
            }
        }
        if (!found) all.add(inv);
        save(all);
    }

    public void delete(long id) {
        List<Invoice> all = load();
        for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).id == id) all.remove(i);
        save(all);
    }

    /** INV-0001, INV-0002, … */
    public String nextNumber() {
        int n = prefs.getInt("next", 1);
        prefs.edit().putInt("next", n + 1).apply();
        return String.format(Locale.US, "INV-%04d", n);
    }

    public String currency() {
        return prefs.getString("currency", "৳");
    }

    public String money(double v) {
        return currency() + new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.US)).format(v);
    }

    public String business(String key, String fallback) {
        return prefs.getString(key, fallback);
    }
}
