package @SLUG@;

import android.os.Build;
import roboj.android.AndroidHost;

/** {@code host} has the Activity, asks for permissions and puts views in the screen. */
public final class Android@TYPE@ implements @TYPE@ {
    public Android@TYPE@(AndroidHost host) {}

    @Override
    public String model() {
        return Build.MODEL;
    }
}
