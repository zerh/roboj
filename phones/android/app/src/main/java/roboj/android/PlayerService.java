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

/** Keeps the app alive while it sounds, which Android only allows with a notification: the one with the controls. */
public final class PlayerService extends Service {
    private static final String CHANNEL = "roboj-player", TOGGLE = "toggle";
    private static final int ID = 0x7FF0B0;
    private static AndroidPlayback current;

    static void show(Context c, AndroidPlayback p) {
        if (!p.playing() && current != p) return;
        current = p;
        try {
            if (p.playing()) c.startForegroundService(new Intent(c, PlayerService.class));
            else c.startService(new Intent(c, PlayerService.class));
        } catch (IllegalStateException e) {
            // Android does not let it start from outside of the app: it sounds until the system decides.
        }
    }

    static void hide(Context c, AndroidPlayback p) {
        if (current != p) return;
        current = null;
        c.stopService(new Intent(c, PlayerService.class));
        c.getSystemService(NotificationManager.class).cancel(ID);
    }

    /** Whether something sounds that must go on when the app is closed with the back button. */
    static boolean active() {
        return current != null && current.playing();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int id) {
        if (current == null) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (intent != null && TOGGLE.equals(intent.getAction())) {
            current.outside(!current.playing()); // It comes back here with the new state.
            return START_NOT_STICKY;
        }
        Notification n = notification();
        if (current.playing()) {
            if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else startForeground(ID, n);
        } else {
            stopForeground(STOP_FOREGROUND_DETACH);
            getSystemService(NotificationManager.class).notify(ID, n);
        }
        return START_NOT_STICKY;
    }

    private Notification notification() {
        getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL, Words.say("Reproducción", "Playback"), NotificationManager.IMPORTANCE_LOW));
        boolean on = current.playing();
        PendingIntent toggle = PendingIntent.getService(this, 1, new Intent(this, PlayerService.class).setAction(TOGGLE), PendingIntent.FLAG_IMMUTABLE);
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE);
        Notification.Action button = new Notification.Action.Builder(Icon.createWithResource(this, on ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play),
                on ? Words.say("Pausar", "Pause") : Words.say("Reproducir", "Play"), toggle).build();
        return new Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.roboj_notification).setContentTitle(current.info().title()).setContentText(current.info().artist())
                .setContentIntent(open).setOngoing(on).setVisibility(Notification.VISIBILITY_PUBLIC).addAction(button)
                .setStyle(new Notification.MediaStyle().setMediaSession(current.token()).setShowActionsInCompactView(0)).build();
    }

    /** The person threw the app away: nobody is left to handle what sounds. */
    @Override
    public void onTaskRemoved(Intent root) {
        if (current != null) current.close();
        stopSelf();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
