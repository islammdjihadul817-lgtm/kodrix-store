package com.kodrix.invoice;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** One invoice with its lines. */
public class Invoice {

    public static class Item {
        public String description = "";
        public double qty = 1;
        public double price;

        public double amount() {
            return qty * price;
        }
    }

    public long id;
    public String number = "";
    public String customer = "";
    public String email = "";
    public String address = "";
    public long issued;
    public long due;
    public final List<Item> items = new ArrayList<>();
    public double discountPct;
    public double taxPct;
    public String notes = "";
    public boolean paid;
    public long paidAt;

    public double subtotal() {
        double s = 0;
        for (Item i : items) s += i.amount();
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

    public boolean overdue() {
        return !paid && due > 0 && due < System.currentTimeMillis() - 86_400_000L;
    }

    JSONObject toJson() throws JSONException {
        JSONArray a = new JSONArray();
        for (Item i : items) a.put(new JSONObject().put("d", i.description).put("q", i.qty).put("p", i.price));
        return new JSONObject().put("id", id).put("number", number).put("customer", customer).put("email", email)
                .put("address", address).put("issued", issued).put("due", due).put("items", a)
                .put("discount", discountPct).put("tax", taxPct).put("notes", notes).put("paid", paid)
                .put("paidAt", paidAt);
    }

    static Invoice fromJson(JSONObject o) {
        Invoice v = new Invoice();
        v.id = o.optLong("id");
        v.number = o.optString("number");
        v.customer = o.optString("customer");
        v.email = o.optString("email");
        v.address = o.optString("address");
        v.issued = o.optLong("issued");
        v.due = o.optLong("due");
        v.discountPct = o.optDouble("discount", 0);
        v.taxPct = o.optDouble("tax", 0);
        v.notes = o.optString("notes");
        v.paid = o.optBoolean("paid");
        v.paidAt = o.optLong("paidAt");
        JSONArray a = o.optJSONArray("items");
        if (a != null) {
            for (int k = 0; k < a.length(); k++) {
                JSONObject x = a.optJSONObject(k);
                if (x == null) continue;
                Item i = new Item();
                i.description = x.optString("d");
                i.qty = x.optDouble("q", 1);
                i.price = x.optDouble("p", 0);
                v.items.add(i);
            }
        }
        return v;
    }
}
