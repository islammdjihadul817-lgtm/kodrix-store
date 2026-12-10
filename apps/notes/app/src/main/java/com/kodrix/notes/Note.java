package com.kodrix.notes;

import org.json.JSONException;
import org.json.JSONObject;

/** One note. Saved as JSON by NoteStore. */
public class Note {
    public static final int[] BACKGROUNDS = {R.color.note_bg_0, R.color.note_bg_1, R.color.note_bg_2,
            R.color.note_bg_3, R.color.note_bg_4, R.color.note_bg_5};
    public static final int[] FOREGROUNDS = {R.color.note_fg_0, R.color.note_fg_1, R.color.note_fg_2,
            R.color.note_fg_3, R.color.note_fg_4, R.color.note_fg_5};

    public long id;
    public String title = "";
    public String body = "";
    public int color;          // index into BACKGROUNDS
    public boolean favorite;
    public String folder = ""; // "" = no folder
    public long createdAt;
    public long updatedAt;

    public boolean isBlank() {
        return title.trim().isEmpty() && body.trim().isEmpty();
    }

    public boolean matches(String query) {
        String q = query.toLowerCase();
        return title.toLowerCase().contains(q) || body.toLowerCase().contains(q) || folder.toLowerCase().contains(q);
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject().put("id", id).put("title", title).put("body", body).put("color", color)
                .put("favorite", favorite).put("folder", folder)
                .put("createdAt", createdAt).put("updatedAt", updatedAt);
    }

    static Note fromJson(JSONObject o) {
        Note n = new Note();
        n.id = o.optLong("id");
        n.title = o.optString("title");
        n.body = o.optString("body");
        n.color = Math.max(0, Math.min(BACKGROUNDS.length - 1, o.optInt("color")));
        n.favorite = o.optBoolean("favorite");
        n.folder = o.optString("folder");
        n.createdAt = o.optLong("createdAt");
        n.updatedAt = o.optLong("updatedAt");
        return n;
    }
}
