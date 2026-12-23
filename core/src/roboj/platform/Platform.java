package roboj.platform;

import roboj.device.Camera;
import roboj.device.Clipboard;
import roboj.device.Gallery;
import roboj.device.Links;
import roboj.device.Location;
import roboj.device.Notifications;
import roboj.device.Share;
import roboj.device.Storage;
import roboj.device.Vibration;

/**
 * Todo lo que RoboJ necesita de un sistema. Hay una implementación para Android, otra para iOS,
 * otra para el escritorio y una de mentira para pruebas. El resto de RoboJ solo conoce esta
 * interfaz.
 */
public interface Platform {
    enum Kind { DESKTOP, ANDROID, IOS }

    Kind kind();

    /** Si es verdadero, el scroll rebota y las pantallas se deslizan como en iOS. */
    boolean cupertino();

    /** Abre los ajustes de la app, para cambiar permisos. */
    void openSettings();

    // Interfaz
    Window window();
    Texts texts();
    Images images();
    Resources resources();
    TextInput textInput();

    // Teléfono
    Camera camera();
    Gallery gallery();
    Notifications notifications();
    Location location();
    Storage storage();
    Share share();
    Links links();
    Clipboard clipboard();
    Vibration vibration();
}
