package roboj.android;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.os.IBinder;
import roboj.platform.Words;
import @ID@.R;

/**
 * Keeps the app alive while it sounds, which Android only allows with a notification: the one with the controls.
 *
 * <p>Android closes an app that promises such a notification and is slow to show it, or that stops before showing
 * it. So it is only promised when there is no other way, from outside of the app, and then it is always shown.
 */
public final class PlayerService extends Service {
    private static final String CHANNEL = "roboj-player", TOGGLE = "toggle";
    private static final int ID = 0x7FF0B0;
    private static AndroidPlayback current;
    private static PlayerService running;
    private static boolean promised;

    static void show(Context c, AndroidPlayback p) {
        if (!p.playing() && current != p) return;
        current = p;
        if (running != null) running.refresh();
        else if (p.playing()) start(c);
        else manager(c).notify(ID, notification(c));
    }

    static void hide(Context c, AndroidPlayback p) {
        if (current != p) return;
        current = null;
        // If it has not started yet, it will see that there is nothing to do.
        if (running != null && !promised) running.leave();
        manager(c).cancel(ID);
    }

    /** Whether something sounds that must go on when the app is closed with the back button. */
    static boolean active() {
        return current != null && current.playing();
    }

    private static void start(Context c) {
        Intent service = new Intent(c, PlayerService.class);
        try {
            c.startService(service);
        } catch (IllegalStateException outside) {
            try {
                c.startForegroundService(service);
                promised = true;
            } catch (IllegalStateException e) {
                // Android does not let it start from outside of the app: it sounds until the system decides.
            }
        }
    }

    @Override
    public void onCreate() {
        running = this;
    }

    @Override
    public void onDestroy() {
        if (running == this) running = null;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int id) {
        if (current != null && intent != null && TOGGLE.equals(intent.getAction())) current.outside(!current.playing()); // It calls refresh.
        else refresh();
        return START_NOT_STICKY;
    }

    /** What is seen, as the sound is now. */
    private void refresh() {
        running = this;
        boolean on = active();
        try {
            if (on || promised) {
                Notification n = current == null ? builder(this).build() : notification(this);
                if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
                else startForeground(ID, n);
                promised = false;
            }
        } catch (IllegalStateException e) {
            // From outside of the app, the same as in start.
        }
        if (current == null) {
            leave();
        } else if (!on) {
            stopForeground(STOP_FOREGROUND_DETACH);
            manager(this).notify(ID, notification(this));
        }
    }

    private void leave() {
        running = null;
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    private static NotificationManager manager(Context c) {
        return c.getSystemService(NotificationManager.class);
    }

    private static Notification.Builder builder(Context c) {
        manager(c).createNotificationChannel(new NotificationChannel(CHANNEL, Words.say("Reproducción", "Playback"), NotificationManager.IMPORTANCE_LOW));
        return new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.roboj_notification);
    }

    private static Notification notification(Context c) {
        boolean on = current.playing();
        PendingIntent toggle = PendingIntent.getService(c, 1, new Intent(c, PlayerService.class).setAction(TOGGLE), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE);
        Notification.Action button = new Notification.Action.Builder(Icon.createWithResource(c, on ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play),
                on ? Words.say("Pausar", "Pause") : Words.say("Reproducir", "Play"), toggle).build();
        return builder(c).setContentTitle(current.info().title()).setContentText(current.info().artist())
                .setContentIntent(open).setOngoing(on).setVisibility(Notification.VISIBILITY_PUBLIC).addAction(button)
                .setStyle(new Notification.MediaStyle().setMediaSession(current.token()).setShowActionsInCompactView(0)).build();
    }

    /** The person threw the app away: nobody is left to handle what sounds. */
    @Override
    public void onTaskRemoved(Intent root) {
        if (current != null) current.close();
        else leave();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
