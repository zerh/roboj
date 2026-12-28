package roboj.platform;

import roboj.device.Background;
import roboj.device.Battery;
import roboj.device.Camera;
import roboj.device.Clipboard;
import roboj.device.Gallery;
import roboj.device.Links;
import roboj.device.Location;
import roboj.device.Notifications;
import roboj.device.Share;
import roboj.device.Vibration;

/**
 * Everything RoboJ needs from a system. There is one implementation for Android, one for iOS, one
 * for the desktop and a fake one for tests. The rest of RoboJ only knows this interface.
 */
public interface Platform {
    enum Kind { DESKTOP, ANDROID, IOS }

    Kind kind();

    /** If true, scrolling bounces and screens slide as on iOS. */
    boolean cupertino();

    /** If true, the person asked the system for less motion: CSS animations do not play. */
    boolean reduceMotion();

    /** The name that identifies the app, such as {@code com.mycompany.myapp}. */
    String appId();

    /** Opens the app's settings, to change permissions. */
    void openSettings();

    // Interface
    Window window();
    Texts texts();
    Images images();
    Resources resources();
    TextInput textInput();

    // Data
    Disk disk();
    /** For what can be downloaded again: the system deletes it when it needs the space. */
    Disk cache();
    SqlEngine databases();

    // Phone
    Camera camera();
    Gallery gallery();
    Notifications notifications();
    Location location();
    Share share();
    Links links();
    Clipboard clipboard();
    Vibration vibration();
    Media media();
    Background background();
    Battery battery();
}
