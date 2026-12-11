package com.kodrix.currency;

import android.content.SharedPreferences;

import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Scanner;

/**
 * Exchange rates from the free, no-key endpoint of ExchangeRate-API (https://www.exchangerate-api.com).
 * Rates are kept on the phone so the app works offline with the last ones it got.
 */
public class Rates {
    public static final String SOURCE_URL = "https://www.exchangerate-api.com";
    private static final String API = "https://open.er-api.com/v6/latest/USD";

    private final SharedPreferences prefs;
    private final Map<String, Double> perUsd = new HashMap<>();
    private long updated;   // seconds

    public Rates(SharedPreferences prefs) {
        this.prefs = prefs;
        parse(prefs.getString("rates_json", null));
    }

    public boolean has() {
        return !perUsd.isEmpty();
    }

    public long updatedMillis() {
        return updated * 1000L;
    }

    public boolean stale() {
        return !has() || System.currentTimeMillis() - updatedMillis() > 6L * 3600 * 1000;
    }

    public boolean knows(String code) {
        return perUsd.containsKey(code);
    }

    /** Converts with USD in the middle. Returns NaN when a currency is unknown. */
    public double convert(double amount, String from, String to) {
        Double f = perUsd.get(from), t = perUsd.get(to);
        if (f == null || t == null || f == 0) return Double.NaN;
        return amount / f * t;
    }

    /** Downloads new rates. Call off the main thread. */
    public void download() throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(API).openConnection();
        try {
            c.setConnectTimeout(10000);
            c.setReadTimeout(15000);
            if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
            String body;
            try (InputStream in = c.getInputStream(); Scanner s = new Scanner(in, "UTF-8")) {
                body = s.useDelimiter("\\A").hasNext() ? s.next() : "";
            }
            JSONObject o = new JSONObject(body);
            if (!"success".equals(o.optString("result"))) throw new Exception("No rates");
            synchronized (this) {
                parse(body);
            }
            prefs.edit().putString("rates_json", body).apply();
        } finally {
            c.disconnect();
        }
    }

    private void parse(String json) {
        if (json == null) return;
        try {
            JSONObject o = new JSONObject(json);
            JSONObject r = o.getJSONObject("rates");
            Map<String, Double> m = new HashMap<>();
            Iterator<String> keys = r.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                m.put(k, r.getDouble(k));
            }
            perUsd.clear();
            perUsd.putAll(m);
            updated = o.optLong("time_last_update_unix", System.currentTimeMillis() / 1000);
        } catch (Exception ignored) {
        }
    }
}
