package com.kodrix.inventory;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** One item on the shelf, with its last stock changes. */
public class Product {
    public static final String[] UNITS = {"pcs", "box", "pack", "kg", "L", "m"};

    public long id;
    public String name = "";
    public String sku = "";
    public String category = "";
    public int qty;
    public String unit = "pcs";
    public double cost;
    public double price;
    public int low = 5;
    public String note = "";
    /** {time, change} newest first, at most 30 */
    public final List<long[]> moves = new ArrayList<>();

    public boolean isLow() {
        return qty <= low;
    }

    public void adjust(int delta) {
        qty = Math.max(0, qty + delta);
        moves.add(0, new long[]{System.currentTimeMillis(), delta});
        while (moves.size() > 30) moves.remove(moves.size() - 1);
    }

    public boolean matches(String q) {
        String s = q.toLowerCase();
        return name.toLowerCase().contains(s) || sku.toLowerCase().contains(s) || category.toLowerCase().contains(s);
    }

    JSONObject toJson() throws JSONException {
        JSONArray m = new JSONArray();
        for (long[] x : moves) m.put(new JSONArray().put(x[0]).put(x[1]));
        return new JSONObject().put("id", id).put("name", name).put("sku", sku).put("category", category)
                .put("qty", qty).put("unit", unit).put("cost", cost).put("price", price).put("low", low)
                .put("note", note).put("moves", m);
    }

    static Product fromJson(JSONObject o) {
        Product p = new Product();
        p.id = o.optLong("id");
        p.name = o.optString("name");
        p.sku = o.optString("sku");
        p.category = o.optString("category");
        p.qty = o.optInt("qty");
        p.unit = o.optString("unit", "pcs");
        p.cost = o.optDouble("cost", 0);
        p.price = o.optDouble("price", 0);
        p.low = o.optInt("low", 5);
        p.note = o.optString("note");
        JSONArray m = o.optJSONArray("moves");
        if (m != null) {
            for (int i = 0; i < m.length(); i++) {
                JSONArray x = m.optJSONArray(i);
                if (x != null) p.moves.add(new long[]{x.optLong(0), x.optLong(1)});
            }
        }
        return p;
    }
}
