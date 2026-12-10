package com.kodrix.todo;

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

/** Keeps every task in one JSON file in the app's private storage. */
public class TaskStore {
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private final File file;

    public TaskStore(Context context) {
        file = new File(context.getFilesDir(), "tasks.json");
    }

    public boolean exists() {
        return file.exists();
    }

    public List<Task> load() {
        List<Task> list = new ArrayList<>();
        if (!file.exists()) return list;
        try (InputStream in = new FileInputStream(file)) {
            byte[] bytes = new byte[(int) file.length()];
            int read = 0;
            while (read < bytes.length) {
                int n = in.read(bytes, read, bytes.length - read);
                if (n < 0) break;
                read += n;
            }
            JSONArray arr = new JSONArray(new String(bytes, 0, read, UTF8));
            for (int i = 0; i < arr.length(); i++) list.add(Task.fromJson(arr.getJSONObject(i)));
        } catch (Exception ignored) {
            // a broken file starts the list fresh instead of crashing
        }
        return list;
    }

    public void save(List<Task> tasks) {
        try {
            JSONArray arr = new JSONArray();
            for (Task t : tasks) arr.put(t.toJson());
            File tmp = new File(file.getPath() + ".tmp");
            try (OutputStream out = new FileOutputStream(tmp)) {
                out.write(arr.toString().getBytes(UTF8));
            }
            if (!tmp.renameTo(file)) {
                try (OutputStream out = new FileOutputStream(file)) {
                    out.write(arr.toString().getBytes(UTF8));
                }
            }
        } catch (Exception ignored) {
        }
    }
}
