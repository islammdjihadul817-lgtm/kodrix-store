package com.kodrix.focustimer;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

/** Fires when the timer ends while the app is in the background. */
public class TimerDoneReceiver extends BroadcastReceiver {
    public static final String CHANNEL = "timer";
    public static final String EXTRA_WAS_FOCUS = "was_focus";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (MainActivity.visible) return;   // the open app handles it itself
        boolean wasFocus = intent.getBooleanExtra(EXTRA_WAS_FOCUS, true);
        show(context, wasFocus);
    }

    static void show(Context context, boolean wasFocus) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, context.getString(R.string.channel),
                    NotificationManager.IMPORTANCE_HIGH);
            context.getSystemService(NotificationManager.class).createNotificationChannel(ch);
        }
        Intent open = new Intent(context, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        NotificationCompat.Builder b = new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_timer)
                .setContentTitle(context.getString(R.string.app_name))
                .setContentText(context.getString(wasFocus ? R.string.notif_focus_done : R.string.notif_break_done))
                .setColor(ContextCompat.getColor(context, R.color.c_primary))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setContentIntent(pi)
                .setAutoCancel(true);
        try {
            NotificationManagerCompat.from(context).notify(1, b.build());
        } catch (SecurityException ignored) {
        }
    }
}
