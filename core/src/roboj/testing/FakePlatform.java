package roboj.testing;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import roboj.device.Answer;
import roboj.device.Camera;
import roboj.device.Clipboard;
import roboj.device.Gallery;
import roboj.device.Links;
import roboj.device.Location;
import roboj.device.Notifications;
import roboj.device.Photo;
import roboj.device.Position;
import roboj.device.Share;
import roboj.device.Storage;
import roboj.device.Vibration;
import roboj.platform.Bitmap;
import roboj.platform.Editable;
import roboj.platform.Images;
import roboj.platform.Platform;
import roboj.platform.Resources;
import roboj.platform.TextInput;
import roboj.platform.Texts;
import roboj.platform.Window;
import roboj.ui.Tasks;

/**
 * Teléfono de mentira para probar apps sin pantalla. Cada letra mide la mitad del tamaño de la
 * fuente. Cambia sus campos para decidir qué responde y léelos para comprobar qué se le pidió.
 */
public class FakePlatform implements Platform {
    public boolean ios = true;
    /** Servicios cuyo permiso niega el usuario: "camera", "notifications" o "location". */
    public final Set<String> denied = new HashSet<>();
    /** Lo que devuelven la cámara y la galería; nulo si el usuario cancela. */
    public Photo nextPhoto = new Photo(new byte[] {1});
    public Position position = new Position(18.4861, -69.9312, 5);
    public final Map<String, byte[]> stored = new HashMap<>();
    public final Map<String, byte[]> files = new HashMap<>();
    public final List<String> notifications = new ArrayList<>(), opened = new ArrayList<>(), shared = new ArrayList<>();
    public String clipboard;
    public int vibrations, settingsOpened, frames;
    /** Campo que se edita con el control nativo, si {@link #nativeText} es verdadero. */
    public Editable editing;
    public boolean nativeText;

    private final Thread owner = Thread.currentThread();
    private final Queue<Runnable> waiting = new ConcurrentLinkedQueue<>();

    /** Espera el trabajo en segundo plano y atiende sus respuestas, en el hilo de la prueba. */
    public void finishBackgroundWork() {
        do {
            Tasks.awaitIdle();
            for (Runnable r; (r = waiting.poll()) != null; ) r.run();
        } while (Tasks.busy() || !waiting.isEmpty());
    }

    private <T> void answer(String service, Answer<T> a, T value) {
        if (denied.contains(service)) a.denied();
        else if (value == null) a.cancelled();
        else a.ok(value);
    }

    @Override public Kind kind() { return Kind.DESKTOP; }
    @Override public boolean cupertino() { return ios; }
    @Override public void openSettings() { settingsOpened++; }
    @Override public Texts texts() { return (t, f) -> t.length() * f.size() / 2; }
    @Override public Resources resources() { return files::get; }
    @Override public Camera camera() { return a -> answer("camera", a, nextPhoto); }
    @Override public Gallery gallery() { return a -> answer("gallery", a, nextPhoto); }
    @Override public Location location() { return a -> answer("location", a, position); }
    @Override public Share share() { return (text, photo) -> shared.add(text != null ? text : "foto"); }
    @Override public Vibration vibration() { return () -> vibrations++; }

    @Override
    public Links links() {
        return url -> opened.add(url);
    }

    @Override
    public Window window() {
        return new Window() {
            @Override public void requestFrame() { frames++; }

            @Override
            public void run(Runnable task) {
                if (Thread.currentThread() == owner) task.run();
                else waiting.add(task);
            }
        };
    }

    /** Los dos primeros bytes de los datos son el ancho y el alto. */
    @Override
    public Images images() {
        return (data, max) -> data.length < 2 ? null : new Bitmap() {
            @Override public int width() { return data[0]; }
            @Override public int height() { return data[1]; }
        };
    }

    @Override
    public TextInput textInput() {
        return new TextInput() {
            @Override
            public boolean begin(Editable field) {
                editing = nativeText ? field : null;
                return nativeText;
            }

            @Override public void update(Editable field) {}
            @Override public void end() { editing = null; }
        };
    }

    @Override
    public Notifications notifications() {
        return new Notifications() {
            @Override
            public void post(String title, String body, long delay, Answer<Void> a) {
                if (denied.contains("notifications")) {
                    a.denied();
                    return;
                }
                notifications.add(title + ": " + body + (delay > 0 ? " (en " + delay / 1000 + " s)" : ""));
                a.ok(null);
            }

            @Override
            public void clearScheduled() {
                notifications.removeIf(n -> n.endsWith(" s)"));
            }
        };
    }

    @Override
    public Storage storage() {
        return new Storage() {
            @Override public byte[] load(String name) { return stored.get(name); }

            @Override
            public void store(String name, byte[] data) {
                if (data == null) stored.remove(name);
                else stored.put(name, data);
            }
        };
    }

    @Override
    public Clipboard clipboard() {
        return new Clipboard() {
            @Override public String read() { return clipboard; }
            @Override public void write(String text) { clipboard = text; }
        };
    }
}
