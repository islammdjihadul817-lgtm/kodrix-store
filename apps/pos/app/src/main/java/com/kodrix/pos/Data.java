package com.kodrix.pos;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Products and finished sales, kept in SharedPreferences as JSON. */
public class Data {

    public static class Product {
        public long id;
        public String name = "";
        public String emoji = "☕";
        public double price;
    }

    public static class Line {
        public String name;
        public String emoji;
        public double price;
        public int qty;

        public double total() {
            return price * qty;
        }
    }

    public static class Sale {
        public long id;
        public int number;
        public long time;
        public final List<Line> lines = new ArrayList<>();
        public double discountPct;
        public double taxPct;
        public double paid;

        public double subtotal() {
            double s = 0;
            for (Line l : lines) s += l.total();
            return s;
        }

        public double discount() {
            return subtotal() * discountPct / 100.0;
        }

        public double tax() {
            return (subtotal() - discount()) * taxPct / 100.0;
        }

        public double total() {
            return Math.round((subtotal() - discount() + tax()) * 100.0) / 100.0;
        }

        public int items() {
            int n = 0;
            for (Line l : lines) n += l.qty;
            return n;
        }
    }

    private final SharedPreferences p;

    public Data(Context c) {
        p = c.getSharedPreferences("pos", Context.MODE_PRIVATE);
    }

    public SharedPreferences prefs() {
        return p;
    }

    public boolean hasProducts() {
        return p.contains("products");
    }

    public List<Product> products() {
        List<Product> list = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p.getString("products", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Product x = new Product();
                x.id = o.optLong("id");
                x.name = o.optString("name");
                x.emoji = o.optString("emoji", "☕");
                x.price = o.optDouble("price", 0);
                list.add(x);
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    public void saveProducts(List<Product> list) {
        JSONArray a = new JSONArray();
        try {
            for (Product x : list) {
                a.put(new JSONObject().put("id", x.id).put("name", x.name).put("emoji", x.emoji).put("price", x.price));
            }
        } catch (Exception ignored) {
        }
        p.edit().putString("products", a.toString()).apply();
    }

    public List<Sale> sales() {
        List<Sale> list = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p.getString("sales", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Sale s = new Sale();
                s.id = o.optLong("id");
                s.number = o.optInt("number");
                s.time = o.optLong("time");
                s.discountPct = o.optDouble("discount", 0);
                s.taxPct = o.optDouble("tax", 0);
                s.paid = o.optDouble("paid", 0);
                JSONArray ls = o.optJSONArray("lines");
                if (ls != null) {
                    for (int k = 0; k < ls.length(); k++) {
                        JSONObject l = ls.getJSONObject(k);
                        Line line = new Line();
                        line.name = l.optString("name");
                        line.emoji = l.optString("emoji");
                        line.price = l.optDouble("price", 0);
                        line.qty = l.optInt("qty");
                        s.lines.add(line);
                    }
                }
                list.add(s);
            }
        } catch (Exception ignored) {
        }
        return list;
    }

    /** Adds a sale and gives it the next receipt number. */
    public void addSale(Sale s) {
        int next = p.getInt("next_number", 1);
        s.number = next;
        try {
            JSONArray a = new JSONArray(p.getString("sales", "[]"));
            JSONArray ls = new JSONArray();
            for (Line l : s.lines) {
                ls.put(new JSONObject().put("name", l.name).put("emoji", l.emoji).put("price", l.price).put("qty", l.qty));
            }
            a.put(new JSONObject().put("id", s.id).put("number", s.number).put("time", s.time)
                    .put("discount", s.discountPct).put("tax", s.taxPct).put("paid", s.paid).put("lines", ls));
            while (a.length() > 2000) a.remove(0);
            p.edit().putString("sales", a.toString()).putInt("next_number", next + 1).apply();
        } catch (Exception ignored) {
        }
    }
}
