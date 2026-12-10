package com.kodrix.expenses;

import org.json.JSONException;
import org.json.JSONObject;

/** One income or expense. */
public class Tx {
    public static final int EXPENSE = 0, INCOME = 1;

    public static final String[] EXPENSE_CATS = {"Food", "Transport", "Shopping", "Bills", "Health", "Fun", "Education", "Other"};
    public static final String[] EXPENSE_ICONS = {"🍔", "🚌", "🛍️", "🧾", "💊", "🎬", "📚", "📦"};
    public static final String[] INCOME_CATS = {"Salary", "Business", "Gift", "Other"};
    public static final String[] INCOME_ICONS = {"💼", "📈", "🎁", "💰"};
    /** One color per expense category, used by the chart and icons. */
    public static final int[] CAT_COLORS = {0xFFF97316, 0xFF3B82F6, 0xFFEC4899, 0xFFEAB308,
            0xFF10B981, 0xFF8B5CF6, 0xFF06B6D4, 0xFF94A3B8};

    public long id;
    public int type = EXPENSE;
    public double amount;
    public String category = "Food";
    public String note = "";
    public long date;

    public String icon() {
        String[] cats = type == INCOME ? INCOME_CATS : EXPENSE_CATS;
        String[] icons = type == INCOME ? INCOME_ICONS : EXPENSE_ICONS;
        for (int i = 0; i < cats.length; i++) if (cats[i].equals(category)) return icons[i];
        return type == INCOME ? "💰" : "📦";
    }

    public int color() {
        if (type == INCOME) return 0xFF10B981;
        for (int i = 0; i < EXPENSE_CATS.length; i++) if (EXPENSE_CATS[i].equals(category)) return CAT_COLORS[i];
        return CAT_COLORS[CAT_COLORS.length - 1];
    }

    public Tx copy() {
        Tx t = new Tx();
        t.id = id;
        t.type = type;
        t.amount = amount;
        t.category = category;
        t.note = note;
        t.date = date;
        return t;
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject().put("id", id).put("type", type).put("amount", amount)
                .put("category", category).put("note", note).put("date", date);
    }

    static Tx fromJson(JSONObject o) {
        Tx t = new Tx();
        t.id = o.optLong("id");
        t.type = o.optInt("type");
        t.amount = o.optDouble("amount", 0);
        t.category = o.optString("category", "Other");
        t.note = o.optString("note");
        t.date = o.optLong("date");
        return t;
    }
}
