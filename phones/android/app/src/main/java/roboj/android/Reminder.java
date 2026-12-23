package roboj.android;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import @ID@.R;

/** Muestra las notificaciones, también las programadas cuando la app está cerrada. */
public final class Reminder extends BroadcastReceiver {
    private static final String CHANNEL = "roboj";

    @Override
    public void onReceive(Context c, Intent i) {
        show(c, i.getIntExtra("id", 0), i.getStringExtra("title"), i.getStringExtra("body"));
    }

    private static SharedPreferences counter(Context c) {
        return c.getSharedPreferences("roboj-avisos", Context.MODE_PRIVATE);
    }

    private static int nextId(Context c) {
        int id = counter(c).getInt("next", 1);
        counter(c).edit().putInt("next", id + 1).apply();
        return id;
    }

    static void post(Context c, String title, String body, long delay) {
        int id = nextId(c);
        if (delay <= 0) {
            show(c, id, title, body);
            return;
        }
        Intent i = new Intent(c, Reminder.class).putExtra("id", id).putExtra("title", title).putExtra("body", body);
        PendingIntent p = PendingIntent.getBroadcast(c, id, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        // Sin hora exacta: Android puede atrasarla un poco, a cambio de no pedir otro permiso.
        c.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + delay, p);
    }

    static void clear(Context c) {
        int next = counter(c).getInt("next", 1);
        AlarmManager alarms = c.getSystemService(AlarmManager.class);
        for (int id = counter(c).getInt("from", 1); id < next; id++) {
            PendingIntent p = PendingIntent.getBroadcast(c, id, new Intent(c, Reminder.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_NO_CREATE);
            if (p != null) {
                alarms.cancel(p);
                p.cancel();
            }
        }
        counter(c).edit().putInt("from", next).apply();
    }

    private static void show(Context c, int id, String title, String body) {
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        CharSequence app = c.getApplicationInfo().loadLabel(c.getPackageManager());
        manager.createNotificationChannel(new NotificationChannel(CHANNEL, app, NotificationManager.IMPORTANCE_DEFAULT));
        Intent open = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.roboj_notification)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_IMMUTABLE))
                .build();
        manager.notify(id, n);
    }
}
