package com.kodrix.focustimer;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Settings, timer state and finished focus sessions, all in SharedPreferences. */
public class Prefs {
    public static final int FOCUS = 0, SHORT = 1, LONG = 2;

    private final SharedPreferences p;

    public Prefs(Context c) {
        p = c.getSharedPreferences("focus", Context.MODE_PRIVATE);
    }

    // ---- settings
    public int minutes(int mode) {
        if (mode == SHORT) return p.getInt("short", 5);
        if (mode == LONG) return p.getInt("long", 15);
        return p.getInt("focus", 25);
    }

    public void setMinutes(int mode, int m) {
        p.edit().putInt(mode == SHORT ? "short" : mode == LONG ? "long" : "focus", m).apply();
    }

    public int rounds() { return p.getInt("rounds", 4); }
    public void setRounds(int r) { p.edit().putInt("rounds", r).apply(); }
    public boolean autoBreaks() { return p.getBoolean("auto_breaks", false); }
    public void setAutoBreaks(boolean b) { p.edit().putBoolean("auto_breaks", b).apply(); }
    public boolean autoFocus() { return p.getBoolean("auto_focus", false); }
    public void setAutoFocus(boolean b) { p.edit().putBoolean("auto_focus", b).apply(); }
    public boolean sound() { return p.getBoolean("sound", true); }
    public void setSound(boolean b) { p.edit().putBoolean("sound", b).apply(); }
    public boolean vibrate() { return p.getBoolean("vibrate", true); }
    public void setVibrate(boolean b) { p.edit().putBoolean("vibrate", b).apply(); }

    // ---- timer state (survives closing the app)
    public int mode() { return p.getInt("mode", FOCUS); }
    public boolean running() { return p.getBoolean("running", false); }
    public long endAt() { return p.getLong("end_at", 0); }
    public long remaining() { return p.getLong("remaining", -1); }
    public int done() { return p.getInt("done_in_cycle", 0); }
    public String task() { return p.getString("task", ""); }
    public void setTask(String t) { p.edit().putString("task", t).apply(); }

    public void saveState(int mode, boolean running, long endAt, long remaining, int doneInCycle) {
        p.edit().putInt("mode", mode).putBoolean("running", running).putLong("end_at", endAt)
                .putLong("remaining", remaining).putInt("done_in_cycle", doneInCycle).apply();
    }

    // ---- finished focus sessions: [[startMillis, minutes], ...]
    public void addSession(long when, int minutes) {
        try {
            JSONArray arr = new JSONArray(p.getString("sessions", "[]"));
            arr.put(new JSONArray().put(when).put(minutes));
            // keep about a year
            while (arr.length() > 3000) arr.remove(0);
            p.edit().putString("sessions", arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public List<long[]> sessions() {
        List<long[]> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(p.getString("sessions", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONArray s = arr.getJSONArray(i);
                list.add(new long[]{s.getLong(0), s.getLong(1)});
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    /** yyyymmdd for a time, so days are easy to compare. */
    public static int dayKey(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH);
    }
}
