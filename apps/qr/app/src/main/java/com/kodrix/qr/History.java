package com.kodrix.qr;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Scanned and created codes, newest first, kept on the phone. */
public final class History {

    public static final class Item {
        public String text, format;
        public boolean created;
        public long time;

        Item(String text, String format, boolean created, long time) {
            this.text = text;
            this.format = format;
            this.created = created;
            this.time = time;
        }
    }

    private static final int MAX = 300;
    private final SharedPreferences prefs;
    public final List<Item> items = new ArrayList<>();

    public History(Context c) {
        prefs = c.getSharedPreferences("qr", Context.MODE_PRIVATE);
        try {
            JSONArray a = new JSONArray(prefs.getString("history", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                items.add(new Item(o.getString("t"), o.optString("f", "QR_CODE"), o.optBoolean("c"), o.optLong("at")));
            }
        } catch (Exception ignored) {
        }
    }

    public void add(String text, String format, boolean created) {
        // same text again moves to the top instead of repeating
        for (int i = items.size() - 1; i >= 0; i--) {
            if (items.get(i).text.equals(text) && items.get(i).created == created) items.remove(i);
        }
        items.add(0, new Item(text, format, created, System.currentTimeMillis()));
        while (items.size() > MAX) items.remove(items.size() - 1);
        save();
    }

    public void insert(int index, Item item) {
        items.add(Math.min(index, items.size()), item);
        save();
    }

    public Item remove(int index) {
        Item it = items.remove(index);
        save();
        return it;
    }

    public void clear() {
        items.clear();
        save();
    }

    private void save() {
        JSONArray a = new JSONArray();
        try {
            for (Item it : items) {
                a.put(new JSONObject().put("t", it.text).put("f", it.format).put("c", it.created).put("at", it.time));
            }
        } catch (Exception ignored) {
        }
        prefs.edit().putString("history", a.toString()).apply();
    }
}
