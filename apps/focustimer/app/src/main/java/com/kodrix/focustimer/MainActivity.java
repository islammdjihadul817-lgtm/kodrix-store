package com.kodrix.focustimer;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.slider.Slider;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MainActivity extends AppCompatActivity {

    /** True while the app is on screen; the alarm receiver stays quiet then. */
    static boolean visible = false;

    private Prefs prefs;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private int mode;
    private boolean running;
    private long endAt;          // when the running timer ends (wall clock)
    private long remaining;      // ms left while paused
    private int doneInCycle;     // focus sessions finished toward the long break

    private RingView ring;
    private TextView time, hint;
    private LinearLayout dots;
    private MaterialButton playButton;
    private ChipGroup modes;
    private final Chip[] modeChips = new Chip[3];

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            long left = endAt - System.currentTimeMillis();
            if (left <= 0) {
                finishPhase(true);
            } else {
                render(left);
                handler.postDelayed(this, 200);
            }
        }
    };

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

        prefs = new Prefs(this);
        ring = findViewById(R.id.ring);
        time = findViewById(R.id.time);
        hint = findViewById(R.id.hint);
        dots = findViewById(R.id.dots);
        playButton = findViewById(R.id.btn_play);
        modes = findViewById(R.id.modes);

        buildModeChips();

        EditText task = findViewById(R.id.task);
        task.setText(prefs.task());
        task.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int c) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                prefs.setTask(s.toString());
            }
        });

        playButton.setOnClickListener(v -> {
            if (running) pause();
            else start();
            v.animate().scaleX(0.9f).scaleY(0.9f).setDuration(80)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(120).start()).start();
        });
        findViewById(R.id.btn_reset).setOnClickListener(v -> reset());
        findViewById(R.id.btn_skip).setOnClickListener(v -> finishPhase(false));
        findViewById(R.id.btn_settings).setOnClickListener(v -> showSettings());

        askNotificationPermission();
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
        // load the saved state; the timer may have ended while the app was closed
        mode = prefs.mode();
        running = prefs.running();
        endAt = prefs.endAt();
        remaining = prefs.remaining();
        doneInCycle = prefs.done();
        if (remaining < 0) remaining = full(mode);
        if (running && endAt <= System.currentTimeMillis()) {
            finishPhase(true, false);
        }
        applyMode();
        if (running) handler.post(tick);
        else render(remaining);
        refreshStats();
    }

    @Override
    protected void onPause() {
        super.onPause();
        visible = false;
        handler.removeCallbacks(tick);
        saveState();
    }

    // ---------------------------------------------------------------- timer

    private long full(int m) {
        return prefs.minutes(m) * 60_000L;
    }

    private void start() {
        if (remaining <= 0) remaining = full(mode);
        endAt = System.currentTimeMillis() + remaining;
        running = true;
        scheduleAlarm();
        saveState();
        updatePlayButton();
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        handler.post(tick);
    }

    private void pause() {
        remaining = Math.max(0, endAt - System.currentTimeMillis());
        running = false;
        cancelAlarm();
        saveState();
        updatePlayButton();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        handler.removeCallbacks(tick);
        render(remaining);
    }

    private void reset() {
        running = false;
        cancelAlarm();
        handler.removeCallbacks(tick);
        remaining = full(mode);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        saveState();
        updatePlayButton();
        render(remaining);
    }

    private void finishPhase(boolean completed) {
        finishPhase(completed, true);
    }

    /** Moves to the next phase. completed = the time ran out (not skipped). */
    private void finishPhase(boolean completed, boolean alert) {
        boolean wasFocus = mode == Prefs.FOCUS;
        cancelAlarm();
        handler.removeCallbacks(tick);
        if (wasFocus && completed) {
            long finishedAt = running ? endAt : System.currentTimeMillis();
            prefs.addSession(finishedAt, prefs.minutes(Prefs.FOCUS));
        }
        int next;
        if (wasFocus) {
            if (completed) doneInCycle++;
            next = doneInCycle >= prefs.rounds() ? Prefs.LONG : Prefs.SHORT;
        } else {
            if (mode == Prefs.LONG) doneInCycle = 0;
            next = Prefs.FOCUS;
        }
        if (completed && alert && visible) alert();

        boolean autoStart = completed && (wasFocus ? prefs.autoBreaks() : prefs.autoFocus());
        mode = next;
        remaining = full(mode);
        running = false;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        saveState();
        if (ring != null) {
            applyMode();
            render(remaining);
            refreshStats();
        }
        if (autoStart && visible) start();
    }

    private void saveState() {
        prefs.saveState(mode, running, endAt, remaining, doneInCycle);
    }

    private void scheduleAlarm() {
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, alarmIntent());
    }

    private void cancelAlarm() {
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(alarmIntent());
    }

    private PendingIntent alarmIntent() {
        Intent i = new Intent(this, TimerDoneReceiver.class);
        i.putExtra(TimerDoneReceiver.EXTRA_WAS_FOCUS, mode == Prefs.FOCUS);
        return PendingIntent.getBroadcast(this, 7, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private void alert() {
        if (prefs.sound()) {
            try {
                Ringtone r = RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION));
                if (r != null) r.play();
            } catch (Exception ignored) {
            }
        }
        if (prefs.vibrate()) {
            Vibrator vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vib != null && vib.hasVibrator()) {
                vib.vibrate(VibrationEffect.createWaveform(new long[]{0, 250, 150, 250, 150, 400}, -1));
            }
        }
    }

    // ---------------------------------------------------------------- UI

    private void buildModeChips() {
        int[] labels = {R.string.mode_focus, R.string.mode_short, R.string.mode_long};
        for (int i = 0; i < 3; i++) {
            Chip chip = (Chip) LayoutInflater.from(this).inflate(R.layout.item_chip, modes, false);
            chip.setText(labels[i]);
            chip.setId(View.generateViewId());
            final int m = i;
            chip.setOnClickListener(v -> {
                if (mode == m) return;
                running = false;
                cancelAlarm();
                handler.removeCallbacks(tick);
                mode = m;
                remaining = full(mode);
                saveState();
                applyMode();
                render(remaining);
            });
            modes.addView(chip);
            modeChips[i] = chip;
        }
    }

    private int modeColor() {
        return ContextCompat.getColor(this, mode == Prefs.SHORT ? R.color.mode_short
                : mode == Prefs.LONG ? R.color.mode_long : R.color.mode_focus);
    }

    private void applyMode() {
        modeChips[mode].setChecked(true);
        int c = modeColor();
        int track = ColorUtils.setAlphaComponent(c, 40);
        ring.setColors(track, c);
        hint.setText(mode == Prefs.FOCUS ? R.string.hint_focus : R.string.hint_break);
        playButton.setBackgroundTintList(ColorStateList.valueOf(c));
        int onColor = ColorUtils.calculateLuminance(c) > 0.5 ? 0xFF1A1A1A : 0xFFFFFFFF;
        playButton.setIconTint(ColorStateList.valueOf(onColor));
        updatePlayButton();
        drawDots();
    }

    private void updatePlayButton() {
        playButton.setIconResource(running ? R.drawable.ic_pause : R.drawable.ic_play);
        playButton.setContentDescription(getString(running ? R.string.pause : R.string.start));
    }

    private void drawDots() {
        dots.removeAllViews();
        int rounds = prefs.rounds();
        int size = dp(8);
        int filled = Math.min(doneInCycle, rounds);
        for (int i = 0; i < rounds; i++) {
            View dot = new View(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(dp(3), 0, dp(3), 0);
            dot.setLayoutParams(lp);
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            int c = modeColor();
            d.setColor(i < filled ? c : ColorUtils.setAlphaComponent(c, 50));
            dot.setBackground(d);
            dots.addView(dot);
        }
    }

    private void render(long leftMs) {
        long total = full(mode);
        long secs = (leftMs + 999) / 1000;
        time.setText(String.format(Locale.US, "%02d:%02d", secs / 60, secs % 60));
        ring.setValue(total == 0 ? 0 : (float) leftMs / total);
    }

    private void refreshStats() {
        List<long[]> sessions = prefs.sessions();
        int today = Prefs.dayKey(System.currentTimeMillis());
        int minutesToday = 0, countToday = 0;
        Set<Integer> days = new HashSet<>();
        for (long[] s : sessions) {
            int k = Prefs.dayKey(s[0]);
            days.add(k);
            if (k == today) {
                minutesToday += (int) s[1];
                countToday++;
            }
        }
        ((TextView) findViewById(R.id.stat_minutes)).setText(formatMinutes(minutesToday));
        ((TextView) findViewById(R.id.stat_sessions)).setText(String.valueOf(countToday));

        // streak: days in a row with at least one session, ending today (or yesterday)
        Calendar c = Calendar.getInstance();
        if (!days.contains(today)) c.add(Calendar.DAY_OF_MONTH, -1);
        int streak = 0;
        while (days.contains(Prefs.dayKey(c.getTimeInMillis()))) {
            streak++;
            c.add(Calendar.DAY_OF_MONTH, -1);
        }
        ((TextView) findViewById(R.id.stat_streak)).setText(String.valueOf(streak));

        int[] week = new int[7];
        String[] labels = new String[7];
        SimpleDateFormat dayName = new SimpleDateFormat("EEE", Locale.getDefault());
        Calendar d = Calendar.getInstance();
        d.add(Calendar.DAY_OF_MONTH, -6);
        for (int i = 0; i < 7; i++) {
            int key = Prefs.dayKey(d.getTimeInMillis());
            labels[i] = dayName.format(new Date(d.getTimeInMillis()));
            for (long[] s : sessions) if (Prefs.dayKey(s[0]) == key) week[i] += (int) s[1];
            d.add(Calendar.DAY_OF_MONTH, 1);
        }
        ((WeekChartView) findViewById(R.id.chart)).setData(week, labels);
    }

    private static String formatMinutes(int m) {
        return m < 60 ? m + "m" : (m / 60) + "h " + (m % 60) + "m";
    }

    // ---------------------------------------------------------------- settings

    private void showSettings() {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        View v = LayoutInflater.from(this).inflate(R.layout.sheet_settings, null);
        sheet.setContentView(v);
        sheet.getBehavior().setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_EXPANDED);

        bindSlider(v, R.id.slider_focus, R.id.label_focus, R.string.focus_length, prefs.minutes(Prefs.FOCUS), " min",
                val -> prefs.setMinutes(Prefs.FOCUS, val));
        bindSlider(v, R.id.slider_short, R.id.label_short, R.string.short_length, prefs.minutes(Prefs.SHORT), " min",
                val -> prefs.setMinutes(Prefs.SHORT, val));
        bindSlider(v, R.id.slider_long, R.id.label_long, R.string.long_length, prefs.minutes(Prefs.LONG), " min",
                val -> prefs.setMinutes(Prefs.LONG, val));
        bindSlider(v, R.id.slider_rounds, R.id.label_rounds, R.string.rounds, prefs.rounds(), "",
                prefs::setRounds);

        bindSwitch(v, R.id.sw_auto_breaks, prefs.autoBreaks(), prefs::setAutoBreaks);
        bindSwitch(v, R.id.sw_auto_focus, prefs.autoFocus(), prefs::setAutoFocus);
        bindSwitch(v, R.id.sw_sound, prefs.sound(), prefs::setSound);
        bindSwitch(v, R.id.sw_vibrate, prefs.vibrate(), prefs::setVibrate);

        v.findViewById(R.id.btn_done).setOnClickListener(x -> sheet.dismiss());
        sheet.setOnDismissListener(d -> {
            // new lengths apply right away when the timer isn't running
            if (!running) {
                remaining = full(mode);
                saveState();
                render(remaining);
            }
            drawDots();
        });
        sheet.show();
    }

    private interface IntSetter {
        void set(int value);
    }

    private interface BoolSetter {
        void set(boolean value);
    }

    private void bindSlider(View root, int sliderId, int labelId, int title, int value, String unit, IntSetter setter) {
        Slider slider = root.findViewById(sliderId);
        TextView label = root.findViewById(labelId);
        float v = Math.max(slider.getValueFrom(), Math.min(slider.getValueTo(), value));
        float step = slider.getStepSize();
        v = slider.getValueFrom() + Math.round((v - slider.getValueFrom()) / step) * step;
        slider.setValue(v);
        label.setText(getString(title) + ": " + Math.round(v) + unit);
        slider.addOnChangeListener((s, val, fromUser) -> {
            label.setText(getString(title) + ": " + Math.round(val) + unit);
            setter.set(Math.round(val));
        });
    }

    private void bindSwitch(View root, int id, boolean value, BoolSetter setter) {
        MaterialSwitch sw = root.findViewById(id);
        sw.setChecked(value);
        sw.setOnCheckedChangeListener((b, checked) -> setter.set(checked));
    }

    private void askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
