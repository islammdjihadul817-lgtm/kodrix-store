package com.kodrix.habits;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

/** One habit and the days it was done (stored as epoch days). */
public class Habit {
    public static final int[] COLORS = {R.color.h0, R.color.h1, R.color.h2, R.color.h3, R.color.h4, R.color.h5};
    public static final String[] EMOJI = {"📚", "🏃", "💧", "🧘", "🥗", "😴", "✍️", "🎸", "💪", "🧹", "🌱", "🕌",
            "💊", "🚭", "📵", "💰", "🧠", "☀️"};

    public long id;
    public String name = "";
    public String emoji = EMOJI[0];
    public int color;
    public long createdAt;
    public final TreeSet<Long> days = new TreeSet<>();

    public static long today() {
        return LocalDate.now().toEpochDay();
    }

    public boolean doneOn(long day) {
        return days.contains(day);
    }

    public void toggle(long day) {
        if (!days.remove(day)) days.add(day);
    }

    /** Days in a row up to today. If today isn't done yet, counting starts from yesterday. */
    public int currentStreak() {
        long d = today();
        if (!days.contains(d)) d--;
        int n = 0;
        while (days.contains(d)) {
            n++;
            d--;
        }
        return n;
    }

    public int bestStreak() {
        int best = 0, run = 0;
        long prev = Long.MIN_VALUE;
        for (long d : days) {
            run = d == prev + 1 ? run + 1 : 1;
            best = Math.max(best, run);
            prev = d;
        }
        return best;
    }

    /** Percent of the last 30 days that were done (or since the habit was made, if newer). */
    public int rate30() {
        long today = today();
        long start = Math.max(today - 29, createdDay());
        long span = today - start + 1;
        int done = 0;
        for (long d = start; d <= today; d++) if (days.contains(d)) done++;
        return span <= 0 ? 0 : (int) Math.round(done * 100.0 / span);
    }

    private long createdDay() {
        return java.time.Instant.ofEpochMilli(createdAt).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toEpochDay();
    }

    JSONObject toJson() throws JSONException {
        JSONArray d = new JSONArray();
        for (long day : days) d.put(day);
        return new JSONObject().put("id", id).put("name", name).put("emoji", emoji).put("color", color)
                .put("createdAt", createdAt).put("days", d);
    }

    static Habit fromJson(JSONObject o) {
        Habit h = new Habit();
        h.id = o.optLong("id");
        h.name = o.optString("name");
        h.emoji = o.optString("emoji", EMOJI[0]);
        h.color = Math.max(0, Math.min(COLORS.length - 1, o.optInt("color")));
        h.createdAt = o.optLong("createdAt");
        JSONArray d = o.optJSONArray("days");
        if (d != null) for (int i = 0; i < d.length(); i++) h.days.add(d.optLong(i));
        return h;
    }

    static List<Long> sorted(TreeSet<Long> set) {
        List<Long> l = new ArrayList<>(set);
        Collections.sort(l);
        return l;
    }
}
