package com.kodrix.habits;

import android.content.Context;

import org.json.JSONArray;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.List;

/** All habits in one JSON file. */
public class HabitStore {
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private final File file;

    public HabitStore(Context c) {
        file = new File(c.getFilesDir(), "habits.json");
    }

    public boolean exists() {
        return file.exists();
    }

    public List<Habit> load() {
        List<Habit> list = new ArrayList<>();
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
            for (int i = 0; i < arr.length(); i++) list.add(Habit.fromJson(arr.getJSONObject(i)));
        } catch (Exception ignored) {
        }
        return list;
    }

    public void save(List<Habit> habits) {
        try {
            JSONArray arr = new JSONArray();
            for (Habit h : habits) arr.put(h.toJson());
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
}
