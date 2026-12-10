package com.kodrix.habits;

import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private HabitStore store;
    private final List<Habit> habits = new ArrayList<>();
    private HabitAdapter adapter;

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

        store = new HabitStore(this);
        boolean first = !store.exists();
        habits.addAll(store.load());
        if (first) addExamples();

        ((TextView) findViewById(R.id.date)).setText(
                new SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(new Date()));

        RecyclerView list = findViewById(R.id.list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HabitAdapter();
        list.setAdapter(adapter);

        final ExtendedFloatingActionButton fab = findViewById(R.id.fab);
        fab.setOnClickListener(v -> openEditor(null));
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (dy > 6) fab.shrink();
                else if (dy < -6) fab.extend();
            }
        });
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        adapter.notifyDataSetChanged();   // the day may have changed while away
        refreshSummary();
    }

    private void refresh() {
        adapter.notifyDataSetChanged();
        findViewById(R.id.empty).setVisibility(habits.isEmpty() ? View.VISIBLE : View.GONE);
        refreshSummary();
    }

    private void refreshSummary() {
        long today = Habit.today();
        int done = 0;
        for (Habit h : habits) if (h.doneOn(today)) done++;
        TextView summary = findViewById(R.id.summary);
        if (habits.isEmpty()) summary.setText("No habits yet");
        else if (done == habits.size()) summary.setText("All " + done + " done today · great job");
        else summary.setText(done + " of " + habits.size() + " done today");
        ((LinearProgressIndicator) findViewById(R.id.progress))
                .setProgressCompat(habits.isEmpty() ? 0 : done * 100 / habits.size(), true);
    }

    private void toggle(Habit h, long day) {
        h.toggle(day);
        store.save(habits);
        int pos = habits.indexOf(h);
        if (pos >= 0) adapter.notifyItemChanged(pos);
        refreshSummary();
    }

    private int colorOf(Habit h) {
        return ContextCompat.getColor(this, Habit.COLORS[h.color]);
    }

    // ---------------------------------------------------------------- list

    private class HabitAdapter extends RecyclerView.Adapter<HabitAdapter.Holder> {

        class Holder extends RecyclerView.ViewHolder {
            final TextView emoji, name, streak;
            final MaterialButton check;
            final LinearLayout week;
            final TextView[] dayLabels = new TextView[7];
            final TextView[] dayDots = new TextView[7];

            Holder(View v) {
                super(v);
                emoji = v.findViewById(R.id.emoji);
                name = v.findViewById(R.id.name);
                streak = v.findViewById(R.id.streak);
                check = v.findViewById(R.id.check);
                week = v.findViewById(R.id.week);
                for (int i = 0; i < 7; i++) {
                    LinearLayout col = new LinearLayout(v.getContext());
                    col.setOrientation(LinearLayout.VERTICAL);
                    col.setGravity(Gravity.CENTER_HORIZONTAL);
                    col.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    TextView label = new TextView(v.getContext());
                    label.setTextAppearance(R.style.TextAppearance_App_LabelSmall);
                    label.setTextColor(ContextCompat.getColor(v.getContext(), R.color.c_onSurfaceVariant));
                    TextView dot = new TextView(v.getContext());
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(32));
                    lp.topMargin = dp(6);
                    dot.setLayoutParams(lp);
                    dot.setGravity(Gravity.CENTER);
                    dot.setTextAppearance(R.style.TextAppearance_App_LabelMedium);
                    col.addView(label);
                    col.addView(dot);
                    week.addView(col);
                    dayLabels[i] = label;
                    dayDots[i] = dot;
                }
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_habit, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull final Holder h, int position) {
            final Habit habit = habits.get(position);
            final int c = colorOf(habit);
            long today = Habit.today();

            h.emoji.setText(habit.emoji);
            GradientDrawable bg = new GradientDrawable();
            bg.setCornerRadius(dp(14));
            bg.setColor(ColorUtils.setAlphaComponent(c, 40));
            h.emoji.setBackground(bg);
            h.name.setText(habit.name);
            int streak = habit.currentStreak();
            h.streak.setText(streak == 0 ? "Start your streak today" : "🔥 " + streak + " day" + (streak == 1 ? "" : "s") + " in a row");
            h.streak.setTextColor(streak == 0 ? ContextCompat.getColor(MainActivity.this, R.color.c_onSurfaceVariant) : c);

            boolean doneToday = habit.doneOn(today);
            h.check.setBackgroundTintList(ColorStateList.valueOf(doneToday ? c : ColorUtils.setAlphaComponent(c, 30)));
            h.check.setIconTint(ColorStateList.valueOf(doneToday ? onColor(c) : c));
            h.check.setOnClickListener(v -> {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                v.animate().scaleX(1.15f).scaleY(1.15f).setDuration(110)
                        .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(130).start()).start();
                toggle(habit, today);
            });

            for (int i = 0; i < 7; i++) {
                final long day = today - 6 + i;
                LocalDate date = LocalDate.ofEpochDay(day);
                h.dayLabels[i].setText(date.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.getDefault()).substring(0, 1));
                TextView dot = h.dayDots[i];
                boolean done = habit.doneOn(day);
                GradientDrawable d = new GradientDrawable();
                d.setShape(GradientDrawable.OVAL);
                if (done) {
                    d.setColor(c);
                } else {
                    d.setColor(0);
                    d.setStroke(dp(day == today ? 2 : 1), day == today ? c : ColorUtils.setAlphaComponent(c, 90));
                }
                dot.setBackground(d);
                dot.setText(String.valueOf(date.getDayOfMonth()));
                dot.setTextColor(done ? onColor(c) : ContextCompat.getColor(MainActivity.this, R.color.c_onSurfaceVariant));
                dot.setOnClickListener(v -> toggle(habit, day));
            }

            h.itemView.setOnClickListener(v -> showDetail(habit));
        }

        @Override
        public int getItemCount() {
            return habits.size();
        }
    }

    // ---------------------------------------------------------------- detail

    private void showDetail(final Habit habit) {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = LayoutInflater.from(this).inflate(R.layout.sheet_detail, null);
        int c = colorOf(habit);
        TextView emoji = v.findViewById(R.id.d_emoji);
        emoji.setText(habit.emoji);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        bg.setColor(ColorUtils.setAlphaComponent(c, 40));
        emoji.setBackground(bg);
        ((TextView) v.findViewById(R.id.d_name)).setText(habit.name);

        GridLayout stats = v.findViewById(R.id.d_stats);
        addStat(stats, String.valueOf(habit.currentStreak()), getString(R.string.current_streak), c);
        addStat(stats, String.valueOf(habit.bestStreak()), getString(R.string.best_streak), c);
        addStat(stats, String.valueOf(habit.days.size()), getString(R.string.total), c);
        addStat(stats, habit.rate30() + "%", getString(R.string.rate), c);

        ((HeatmapView) v.findViewById(R.id.d_heatmap)).setData(habit.days, c);
        v.findViewById(R.id.d_edit).setOnClickListener(x -> {
            sheet.dismiss();
            openEditor(habit);
        });
        sheet.setContentView(v);
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        sheet.show();
    }

    private void addStat(GridLayout grid, String value, String label, int color) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundResource(R.drawable.bg_card);
        box.setPadding(dp(16), dp(14), dp(16), dp(14));
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        box.setLayoutParams(lp);
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextAppearance(R.style.TextAppearance_App_HeadlineSmall);
        v.setTextColor(color);
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextAppearance(R.style.TextAppearance_App_BodySmall);
        l.setTextColor(ContextCompat.getColor(this, R.color.c_onSurfaceVariant));
        box.addView(v);
        box.addView(l);
        grid.addView(box);
    }

    // ---------------------------------------------------------------- editor

    private void openEditor(final Habit existing) {
        final BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = LayoutInflater.from(this).inflate(R.layout.sheet_edit, null);
        sheet.setContentView(v);
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        sheet.getBehavior().setSkipCollapsed(true);

        final String[] emoji = {existing == null ? Habit.EMOJI[0] : existing.emoji};
        final int[] color = {existing == null ? habits.size() % Habit.COLORS.length : existing.color};

        ((TextView) v.findViewById(R.id.sheet_title)).setText(existing == null ? R.string.new_habit : R.string.edit_habit);
        final TextInputLayout nameLayout = v.findViewById(R.id.name_layout);
        final TextInputEditText name = v.findViewById(R.id.input_name);
        if (existing != null) name.setText(existing.name);

        final GridLayout grid = v.findViewById(R.id.emoji_grid);
        final LinearLayout colors = v.findViewById(R.id.colors);
        final Runnable[] redraw = new Runnable[1];
        redraw[0] = () -> {
            int c = ContextCompat.getColor(this, Habit.COLORS[color[0]]);
            grid.removeAllViews();
            for (final String e : Habit.EMOJI) {
                TextView t = new TextView(this);
                t.setText(e);
                t.setTextSize(22);
                t.setGravity(Gravity.CENTER);
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                        GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
                lp.width = 0;
                lp.height = dp(48);
                lp.setMargins(dp(3), dp(3), dp(3), dp(3));
                t.setLayoutParams(lp);
                GradientDrawable d = new GradientDrawable();
                d.setCornerRadius(dp(14));
                boolean on = e.equals(emoji[0]);
                d.setColor(on ? ColorUtils.setAlphaComponent(c, 60) : ContextCompat.getColor(this, R.color.c_sc));
                if (on) d.setStroke(dp(2), c);
                t.setBackground(d);
                t.setOnClickListener(x -> {
                    emoji[0] = e;
                    redraw[0].run();
                });
                grid.addView(t);
            }
            colors.removeAllViews();
            for (int i = 0; i < Habit.COLORS.length; i++) {
                View sw = new View(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1f);
                lp.setMargins(dp(5), 0, dp(5), 0);
                sw.setLayoutParams(lp);
                GradientDrawable d = new GradientDrawable();
                d.setShape(GradientDrawable.OVAL);
                d.setColor(ContextCompat.getColor(this, Habit.COLORS[i]));
                if (i == color[0]) d.setStroke(dp(4), ContextCompat.getColor(this, R.color.c_onSurface));
                sw.setBackground(d);
                final int index = i;
                sw.setOnClickListener(x -> {
                    color[0] = index;
                    redraw[0].run();
                });
                colors.addView(sw);
            }
        };
        redraw[0].run();

        v.findViewById(R.id.btn_save).setOnClickListener(x -> {
            String n = String.valueOf(name.getText()).trim();
            if (n.isEmpty()) {
                nameLayout.setError(getString(R.string.name_required));
                return;
            }
            Habit h = existing;
            if (h == null) {
                h = new Habit();
                h.id = System.currentTimeMillis();
                h.createdAt = h.id;
                habits.add(h);
            }
            h.name = n;
            h.emoji = emoji[0];
            h.color = color[0];
            store.save(habits);
            refresh();
            sheet.dismiss();
        });

        View delete = v.findViewById(R.id.btn_delete);
        delete.setVisibility(existing == null ? View.GONE : View.VISIBLE);
        delete.setOnClickListener(x -> new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_title)
                .setMessage(R.string.delete_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    habits.remove(existing);
                    store.save(habits);
                    refresh();
                    sheet.dismiss();
                })
                .show());

        if (existing == null) name.requestFocus();
        sheet.show();
    }

    // ---------------------------------------------------------------- helpers

    private static int onColor(int c) {
        return ColorUtils.calculateLuminance(c) > 0.5 ? 0xFF111111 : 0xFFFFFFFF;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void addExamples() {
        long now = System.currentTimeMillis();
        long today = Habit.today();
        String[] names = {"Read 10 pages", "Drink 8 glasses of water", "Walk 20 minutes"};
        String[] emoji = {"📚", "💧", "🏃"};
        int[][] past = {{1, 2, 3, 5}, {1, 2}, {2, 4, 6}};
        for (int i = 0; i < names.length; i++) {
            Habit h = new Habit();
            h.id = now + i;
            h.createdAt = now - 10L * 24 * 3600 * 1000;
            h.name = names[i];
            h.emoji = emoji[i];
            h.color = i;
            for (int d : past[i]) h.days.add(today - d);
            habits.add(h);
        }
        store.save(habits);
    }
}
