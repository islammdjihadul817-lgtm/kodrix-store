package com.kodrix.wallpapers;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.List;

/** Favorite wallpaper keys, newest first. */
public final class Favorites {
    private final SharedPreferences prefs;
    private final List<String> keys = new ArrayList<>();

    public Favorites(Context c) {
        prefs = c.getSharedPreferences("wallpapers", Context.MODE_PRIVATE);
        try {
            JSONArray a = new JSONArray(prefs.getString("favorites", "[]"));
            for (int i = 0; i < a.length(); i++) keys.add(a.getString(i));
        } catch (Exception ignored) {
        }
    }

    public boolean has(String key) {
        return keys.contains(key);
    }

    /** @return true if it is now a favorite */
    public boolean toggle(String key) {
        boolean now;
        if (keys.remove(key)) now = false;
        else {
            keys.add(0, key);
            now = true;
        }
        JSONArray a = new JSONArray();
        for (String k : keys) a.put(k);
        prefs.edit().putString("favorites", a.toString()).apply();
        return now;
    }

    public List<Art.Spec> all() {
        List<Art.Spec> out = new ArrayList<>();
        for (String k : keys) {
            try {
                out.add(Art.Spec.parse(k));
            } catch (Exception ignored) {
            }
        }
        return out;
    }
}
