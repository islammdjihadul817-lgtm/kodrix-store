package com.kodrix.notes;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Notes live in one JSON file; folder names in SharedPreferences (so empty folders stay). */
public class NoteStore {
    private static final Charset UTF8 = Charset.forName("UTF-8");
    private final File file;
    private final SharedPreferences prefs;

    public NoteStore(Context context) {
        file = new File(context.getFilesDir(), "notes.json");
        prefs = context.getSharedPreferences("notes", Context.MODE_PRIVATE);
    }

    public boolean exists() {
        return file.exists();
    }

    public List<Note> load() {
        List<Note> list = new ArrayList<>();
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
            for (int i = 0; i < arr.length(); i++) list.add(Note.fromJson(arr.getJSONObject(i)));
        } catch (Exception ignored) {
        }
        return list;
    }

    public void save(List<Note> notes) {
        try {
            JSONArray arr = new JSONArray();
            for (Note n : notes) arr.put(n.toJson());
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

    public Note get(long id) {
        for (Note n : load()) if (n.id == id) return n;
        return null;
    }

    /** Adds or replaces one note. */
    public void put(Note note) {
        List<Note> all = load();
        boolean replaced = false;
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id == note.id) {
                all.set(i, note);
                replaced = true;
                break;
            }
        }
        if (!replaced) all.add(note);
        save(all);
    }

    public void delete(long id) {
        List<Note> all = load();
        for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).id == id) all.remove(i);
        save(all);
    }

    public List<String> folders() {
        Set<String> set = new LinkedHashSet<>();
        try {
            JSONArray arr = new JSONArray(prefs.getString("folders", "[]"));
            for (int i = 0; i < arr.length(); i++) set.add(arr.getString(i));
        } catch (Exception ignored) {
        }
        for (Note n : load()) if (!n.folder.isEmpty()) set.add(n.folder);
        return new ArrayList<>(set);
    }

    public void addFolder(String name) {
        List<String> list = folders();
        if (!list.contains(name)) list.add(name);
        saveFolders(list);
    }

    public void deleteFolder(String name) {
        List<String> list = folders();
        list.remove(name);
        saveFolders(list);
        List<Note> all = load();
        for (Note n : all) if (n.folder.equals(name)) n.folder = "";
        save(all);
    }

    private void saveFolders(List<String> list) {
        JSONArray arr = new JSONArray();
        for (String s : list) arr.put(s);
        prefs.edit().putString("folders", arr.toString()).apply();
    }
}
