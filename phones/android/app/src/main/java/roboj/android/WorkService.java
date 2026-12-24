package roboj.android;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;
import java.util.concurrent.atomic.AtomicBoolean;

/** While it is on, Android gives the app about a minute after the person leaves, instead of freezing it. */
public final class WorkService extends Service {
    private static int working;

    /** What it returns ends it. */
    static synchronized Runnable begin(Context c) {
        try {
            if (working++ == 0) c.startService(new Intent(c, WorkService.class));
        } catch (IllegalStateException e) {
            // Already outside of the app: the work goes on while the system allows it.
        }
        AtomicBoolean ended = new AtomicBoolean();
        return () -> {
            if (!ended.getAndSet(true)) end(c);
        };
    }

    private static synchronized void end(Context c) {
        if (--working == 0) c.stopService(new Intent(c, WorkService.class));
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int id) {
        return START_NOT_STICKY;
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
