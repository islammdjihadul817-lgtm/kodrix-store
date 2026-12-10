package com.kodrix.todo;

import org.json.JSONException;
import org.json.JSONObject;

/** One task. Saved as JSON by TaskStore. */
public class Task {
    public static final int LOW = 0, MEDIUM = 1, HIGH = 2;

    public long id;
    public String title = "";
    public String note = "";
    public int priority = MEDIUM;
    public long due;          // 0 = no due date
    public boolean hasTime;   // false = only a day was picked
    public boolean done;
    public long doneAt;
    public long createdAt;

    public Task copy() {
        Task t = new Task();
        t.id = id;
        t.title = title;
        t.note = note;
        t.priority = priority;
        t.due = due;
        t.hasTime = hasTime;
        t.done = done;
        t.doneAt = doneAt;
        t.createdAt = createdAt;
        return t;
    }

    public boolean sameContent(Task o) {
        return title.equals(o.title) && note.equals(o.note) && priority == o.priority && due == o.due
                && hasTime == o.hasTime && done == o.done;
    }

    JSONObject toJson() throws JSONException {
        return new JSONObject()
                .put("id", id).put("title", title).put("note", note).put("priority", priority)
                .put("due", due).put("hasTime", hasTime).put("done", done)
                .put("doneAt", doneAt).put("createdAt", createdAt);
    }

    static Task fromJson(JSONObject o) {
        Task t = new Task();
        t.id = o.optLong("id");
        t.title = o.optString("title");
        t.note = o.optString("note");
        t.priority = o.optInt("priority", MEDIUM);
        t.due = o.optLong("due");
        t.hasTime = o.optBoolean("hasTime");
        t.done = o.optBoolean("done");
        t.doneAt = o.optLong("doneAt");
        t.createdAt = o.optLong("createdAt");
        return t;
    }
}
