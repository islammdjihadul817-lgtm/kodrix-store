package com.kodrix.todo;

import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.timepicker.MaterialTimePicker;
import com.google.android.material.timepicker.TimeFormat;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class MainActivity extends AppCompatActivity {

    private static final int ALL = 0, TODAY = 1, UPCOMING = 2, DONE = 3;

    private TaskStore store;
    private final List<Task> tasks = new ArrayList<>();
    private List<Task> shown = new ArrayList<>();
    private int filter = ALL;

    private TaskAdapter adapter;
    private View emptyView;
    private TextView emptyBody;
    private TextView summary;
    private LinearProgressIndicator progress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        store = new TaskStore(this);
        boolean firstRun = !store.exists();
        tasks.addAll(store.load());
        if (firstRun) addExamples();

        ((TextView) findViewById(R.id.date)).setText(
                new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(new Date()));
        summary = findViewById(R.id.summary);
        progress = findViewById(R.id.progress);
        emptyView = findViewById(R.id.empty);
        emptyBody = findViewById(R.id.empty_body);

        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TaskAdapter();
        list.setAdapter(adapter);
        attachSwipeToDelete(list);

        final ExtendedFloatingActionButton fab = findViewById(R.id.fab);
        fab.setOnClickListener(v -> openEditor(null));
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (dy > 6) fab.shrink();
                else if (dy < -6) fab.extend();
            }
        });

        buildFilters();
        refresh();
    }

    // ---------------------------------------------------------------- list

    private void buildFilters() {
        ChipGroup group = findViewById(R.id.filters);
        int[] labels = {R.string.filter_all, R.string.filter_today, R.string.filter_upcoming, R.string.filter_done};
        for (int i = 0; i < labels.length; i++) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, group, false);
            chip.setText(labels[i]);
            chip.setId(View.generateViewId());
            final int f = i;
            chip.setOnClickListener(v -> {
                filter = f;
                refresh();
            });
            group.addView(chip);
            if (i == filter) chip.setChecked(true);
        }
    }

    private void refresh() {
        List<Task> next = new ArrayList<>();
        long todayEnd = endOfDay(System.currentTimeMillis());
        for (Task t : tasks) {
            boolean keep;
            switch (filter) {
                case TODAY: keep = t.due != 0 && t.due <= todayEnd && (!t.done || isToday(t.doneAt)); break;
                case UPCOMING: keep = !t.done && t.due > todayEnd; break;
                case DONE: keep = t.done; break;
                default: keep = true;
            }
            if (keep) next.add(t.copy());
        }
        Collections.sort(next, filter == DONE ? BY_DONE_AT : BY_IMPORTANCE);
        adapter.submit(next);

        int[] bodies = {R.string.empty_all, R.string.empty_today, R.string.empty_upcoming, R.string.empty_done};
        emptyBody.setText(bodies[filter]);
        emptyView.setVisibility(next.isEmpty() ? View.VISIBLE : View.GONE);

        int done = 0;
        for (Task t : tasks) if (t.done) done++;
        summary.setText(tasks.isEmpty() ? "No tasks yet"
                : done + " of " + tasks.size() + " done" + (done == tasks.size() ? " · nice work" : ""));
        progress.setProgressCompat(tasks.isEmpty() ? 0 : done * 100 / tasks.size(), true);
    }

    /** Open tasks first, then by due date (no date last), then higher priority, then newest. */
    private static final Comparator<Task> BY_IMPORTANCE = (a, b) -> {
        if (a.done != b.done) return a.done ? 1 : -1;
        if (a.due != b.due) {
            if (a.due == 0) return 1;
            if (b.due == 0) return -1;
            return a.due < b.due ? -1 : 1;
        }
        if (a.priority != b.priority) return b.priority - a.priority;
        return Long.compare(b.createdAt, a.createdAt);
    };

    private static final Comparator<Task> BY_DONE_AT = (a, b) -> Long.compare(b.doneAt, a.doneAt);

    private Task find(long id) {
        for (Task t : tasks) if (t.id == id) return t;
        return null;
    }

    private void toggleDone(long id, boolean done) {
        Task t = find(id);
        if (t == null || t.done == done) return;
        t.done = done;
        t.doneAt = done ? System.currentTimeMillis() : 0;
        store.save(tasks);
        refresh();
    }

    private void attachSwipeToDelete(RecyclerView list) {
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT | ItemTouchHelper.RIGHT) {
            @Override
            public boolean onMove(@NonNull RecyclerView rv, @NonNull RecyclerView.ViewHolder vh, @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder vh, int direction) {
                int pos = vh.getAdapterPosition();
                if (pos < 0 || pos >= shown.size()) return;
                delete(shown.get(pos).id);
            }
        }).attachToRecyclerView(list);
    }

    private void delete(long id) {
        final Task t = find(id);
        if (t == null) return;
        final int index = tasks.indexOf(t);
        tasks.remove(t);
        store.save(tasks);
        refresh();
        Snackbar.make(findViewById(R.id.main), R.string.deleted, Snackbar.LENGTH_LONG)
                .setAnchorView(R.id.fab)
                .setAction(R.string.undo, v -> {
                    tasks.add(Math.min(index, tasks.size()), t);
                    store.save(tasks);
                    refresh();
                })
                .show();
    }

    // ---------------------------------------------------------------- editor

    private void openEditor(final Task existing) {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        View view = LayoutInflater.from(this).inflate(R.layout.sheet_task, null);
        sheet.setContentView(view);
        sheet.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);
        sheet.getBehavior().setSkipCollapsed(true);

        final Task draft = existing == null ? new Task() : existing.copy();
        final TextInputLayout titleLayout = view.findViewById(R.id.title_layout);
        final TextInputEditText title = view.findViewById(R.id.input_title);
        final TextInputEditText note = view.findViewById(R.id.input_note);
        final MaterialButtonToggleGroup priority = view.findViewById(R.id.priority_group);
        final Button dateButton = view.findViewById(R.id.btn_date);
        final Button timeButton = view.findViewById(R.id.btn_time);

        ((TextView) view.findViewById(R.id.sheet_title)).setText(existing == null ? R.string.new_task : R.string.edit_task);
        title.setText(draft.title);
        note.setText(draft.note);
        priority.check(draft.priority == Task.HIGH ? R.id.prio_high : draft.priority == Task.LOW ? R.id.prio_low : R.id.prio_med);

        final Runnable showDue = () -> {
            dateButton.setText(draft.due == 0 ? getString(R.string.pick_date) : dayLabel(draft.due));
            timeButton.setText(draft.due != 0 && draft.hasTime ? timeLabel(draft.due) : getString(R.string.pick_time));
        };
        showDue.run();

        dateButton.setOnClickListener(v -> {
            long start = draft.due == 0 ? System.currentTimeMillis() : draft.due;
            MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                    .setSelection(localDayToUtc(start))
                    .build();
            picker.addOnPositiveButtonClickListener(utc -> {
                Calendar picked = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
                picked.setTimeInMillis(utc);
                Calendar c = Calendar.getInstance();
                if (draft.due != 0 && draft.hasTime) c.setTimeInMillis(draft.due);
                else {
                    c.set(Calendar.HOUR_OF_DAY, 23);
                    c.set(Calendar.MINUTE, 59);
                }
                c.set(picked.get(Calendar.YEAR), picked.get(Calendar.MONTH), picked.get(Calendar.DAY_OF_MONTH));
                c.set(Calendar.SECOND, 0);
                c.set(Calendar.MILLISECOND, 0);
                draft.due = c.getTimeInMillis();
                showDue.run();
            });
            picker.show(getSupportFragmentManager(), "date");
        });

        timeButton.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            if (draft.due != 0) c.setTimeInMillis(draft.due);
            MaterialTimePicker picker = new MaterialTimePicker.Builder()
                    .setTimeFormat(DateFormat.is24HourFormat(this) ? TimeFormat.CLOCK_24H : TimeFormat.CLOCK_12H)
                    .setHour(draft.hasTime ? c.get(Calendar.HOUR_OF_DAY) : 9)
                    .setMinute(draft.hasTime ? c.get(Calendar.MINUTE) : 0)
                    .build();
            picker.addOnPositiveButtonClickListener(x -> {
                Calendar d = Calendar.getInstance();
                if (draft.due != 0) d.setTimeInMillis(draft.due);
                d.set(Calendar.HOUR_OF_DAY, picker.getHour());
                d.set(Calendar.MINUTE, picker.getMinute());
                d.set(Calendar.SECOND, 0);
                d.set(Calendar.MILLISECOND, 0);
                draft.due = d.getTimeInMillis();
                draft.hasTime = true;
                showDue.run();
            });
            picker.show(getSupportFragmentManager(), "time");
        });

        view.findViewById(R.id.btn_clear_due).setOnClickListener(v -> {
            draft.due = 0;
            draft.hasTime = false;
            showDue.run();
        });

        view.findViewById(R.id.btn_save).setOnClickListener(v -> {
            String name = String.valueOf(title.getText()).trim();
            if (name.isEmpty()) {
                titleLayout.setError(getString(R.string.title_required));
                return;
            }
            draft.title = name;
            draft.note = String.valueOf(note.getText()).trim();
            int checked = priority.getCheckedButtonId();
            draft.priority = checked == R.id.prio_high ? Task.HIGH : checked == R.id.prio_low ? Task.LOW : Task.MEDIUM;
            if (existing == null) {
                draft.id = System.currentTimeMillis();
                draft.createdAt = draft.id;
                tasks.add(draft);
            } else {
                Task t = find(existing.id);
                if (t != null) tasks.set(tasks.indexOf(t), draft);
            }
            store.save(tasks);
            refresh();
            sheet.dismiss();
        });

        View deleteButton = view.findViewById(R.id.btn_delete);
        deleteButton.setVisibility(existing == null ? View.GONE : View.VISIBLE);
        deleteButton.setOnClickListener(v -> {
            sheet.dismiss();
            if (existing != null) delete(existing.id);
        });

        if (existing == null) title.requestFocus();
        sheet.show();
    }

    // ---------------------------------------------------------------- adapter

    private class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.Holder> {

        TaskAdapter() {
            setHasStableIds(true);
        }

        void submit(final List<Task> next) {
            final List<Task> old = shown;
            DiffUtil.DiffResult diff = DiffUtil.calculateDiff(new DiffUtil.Callback() {
                @Override
                public int getOldListSize() {
                    return old.size();
                }

                @Override
                public int getNewListSize() {
                    return next.size();
                }

                @Override
                public boolean areItemsTheSame(int o, int n) {
                    return old.get(o).id == next.get(n).id;
                }

                @Override
                public boolean areContentsTheSame(int o, int n) {
                    return old.get(o).sameContent(next.get(n));
                }
            });
            shown = next;
            diff.dispatchUpdatesTo(this);
        }

        class Holder extends RecyclerView.ViewHolder {
            final MaterialCheckBox check;
            final TextView title, note, due, priority;

            Holder(View v) {
                super(v);
                check = v.findViewById(R.id.check);
                title = v.findViewById(R.id.title);
                note = v.findViewById(R.id.note);
                due = v.findViewById(R.id.due);
                priority = v.findViewById(R.id.priority);
            }
        }

        @Override
        public long getItemId(int position) {
            return shown.get(position).id;
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_task, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull final Holder h, int position) {
            final Task t = shown.get(position);
            h.title.setText(t.title);
            if (t.done) h.title.setPaintFlags(h.title.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            else h.title.setPaintFlags(h.title.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
            h.title.setTextColor(color(t.done ? R.color.c_onSurfaceVariant : R.color.c_onSurface));
            h.itemView.setAlpha(t.done ? 0.65f : 1f);

            h.note.setText(t.note);
            h.note.setVisibility(t.note.isEmpty() ? View.GONE : View.VISIBLE);

            if (t.due == 0) {
                h.due.setVisibility(View.GONE);
            } else {
                h.due.setVisibility(View.VISIBLE);
                String label = dayLabel(t.due) + (t.hasTime ? " · " + timeLabel(t.due) : "");
                boolean overdue = !t.done && isOverdue(t);
                h.due.setText(overdue ? label + " · overdue" : label);
                h.due.setTextColor(color(overdue ? R.color.c_error : R.color.c_onSurfaceVariant));
            }

            int bg = t.priority == Task.HIGH ? R.color.prio_high_bg : t.priority == Task.LOW ? R.color.prio_low_bg : R.color.prio_med_bg;
            int fg = t.priority == Task.HIGH ? R.color.prio_high_fg : t.priority == Task.LOW ? R.color.prio_low_fg : R.color.prio_med_fg;
            h.priority.setText(t.priority == Task.HIGH ? R.string.high : t.priority == Task.LOW ? R.string.low : R.string.medium);
            GradientDrawable badge = new GradientDrawable();
            badge.setCornerRadius(8 * getResources().getDisplayMetrics().density);
            badge.setColor(color(bg));
            h.priority.setBackground(badge);
            h.priority.setTextColor(color(fg));

            h.check.setOnCheckedChangeListener(null);
            h.check.setChecked(t.done);
            h.check.setOnCheckedChangeListener((b, checked) -> {
                h.itemView.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90)
                        .withEndAction(() -> h.itemView.animate().scaleX(1f).scaleY(1f).setDuration(120).start())
                        .start();
                h.itemView.postDelayed(() -> toggleDone(t.id, checked), 180);
            });
            h.itemView.setOnClickListener(v -> {
                Task real = find(t.id);
                if (real != null) openEditor(real);
            });
        }

        @Override
        public int getItemCount() {
            return shown.size();
        }
    }

    // ---------------------------------------------------------------- dates

    private String dayLabel(long millis) {
        Calendar today = Calendar.getInstance();
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        int diff = daysBetween(today, c);
        if (diff == 0) return "Today";
        if (diff == 1) return "Tomorrow";
        if (diff == -1) return "Yesterday";
        String pattern = c.get(Calendar.YEAR) == today.get(Calendar.YEAR) ? "EEE, d MMM" : "d MMM yyyy";
        return new SimpleDateFormat(pattern, Locale.getDefault()).format(new Date(millis));
    }

    private String timeLabel(long millis) {
        return DateFormat.getTimeFormat(this).format(new Date(millis));
    }

    private static int daysBetween(Calendar a, Calendar b) {
        Calendar x = (Calendar) a.clone();
        Calendar y = (Calendar) b.clone();
        for (Calendar c : new Calendar[]{x, y}) {
            c.set(Calendar.HOUR_OF_DAY, 12);
            c.set(Calendar.MINUTE, 0);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
        }
        return (int) Math.round((y.getTimeInMillis() - x.getTimeInMillis()) / 86400000.0);
    }

    private static boolean isToday(long millis) {
        if (millis == 0) return false;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        return daysBetween(Calendar.getInstance(), c) == 0;
    }

    private static boolean isOverdue(Task t) {
        long now = System.currentTimeMillis();
        return t.hasTime ? t.due < now : endOfDay(t.due) < now;
    }

    private static long endOfDay(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        c.set(Calendar.HOUR_OF_DAY, 23);
        c.set(Calendar.MINUTE, 59);
        c.set(Calendar.SECOND, 59);
        c.set(Calendar.MILLISECOND, 999);
        return c.getTimeInMillis();
    }

    /** The date picker works in UTC midnights. */
    private static long localDayToUtc(long millis) {
        Calendar local = Calendar.getInstance();
        local.setTimeInMillis(millis);
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.clear();
        utc.set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH));
        return utc.getTimeInMillis();
    }

    private int color(int res) {
        return ContextCompat.getColor(this, res);
    }

    private void addExamples() {
        long now = System.currentTimeMillis();
        String[][] examples = {
                {"Tap a task to edit it", "Change the name, add a note, set a due date and a priority."},
                {"Tick the box when you're done", ""},
                {"Swipe a task left or right to delete it", "You can undo right after."},
        };
        for (int i = 0; i < examples.length; i++) {
            Task t = new Task();
            t.id = now + i;
            t.createdAt = now - i;
            t.title = examples[i][0];
            t.note = examples[i][1];
            t.priority = i == 0 ? Task.HIGH : Task.MEDIUM;
            t.due = i == 0 ? endOfDay(now) : 0;
            tasks.add(t);
        }
        store.save(tasks);
    }
}
