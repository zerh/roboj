package roboj.android;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import roboj.plugin.NativeBox;

/** What a plugin gets from the app on Android. Its class has a constructor that receives it. */
public interface AndroidHost {
    interface OnResult {
        /** {@code data} can be null. */
        void result(boolean ok, Intent data);
    }

    interface OnPermission {
        void granted(boolean yes);
    }

    Activity activity();

    /** Puts a view where a {@code NativeView} of the app is, and moves it with it. */
    NativeBox embed(View view);

    /** Asks for it if the app does not have it yet. {@code permission} is written {@code android.permission.CAMERA}. */
    void permission(String permission, OnPermission done);

    /** Opens another app or screen and waits for its answer. False if nobody can open it. */
    boolean start(Intent intent, OnResult done);
}
