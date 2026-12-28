package roboj.testing;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import roboj.device.Answer;
import roboj.device.Background;
import roboj.device.Battery;
import roboj.device.Camera;
import roboj.device.Clipboard;
import roboj.device.Gallery;
import roboj.device.Links;
import roboj.device.Location;
import roboj.device.Notifications;
import roboj.device.Photo;
import roboj.device.Position;
import roboj.device.Share;
import roboj.device.Vibration;
import roboj.platform.Bitmap;
import roboj.jvm.JvmSqlEngine;
import roboj.platform.Disk;
import roboj.platform.Editable;
import roboj.platform.Images;
import roboj.platform.Media;
import roboj.platform.Playback;
import roboj.platform.VideoBox;
import roboj.platform.Platform;
import roboj.platform.Resources;
import roboj.platform.SqlEngine;
import roboj.platform.TextInput;
import roboj.platform.Texts;
import roboj.platform.Window;
import roboj.ui.Tasks;

/**
 * Fake phone to test apps without a screen. Each letter is half as wide as the font size. Change
 * its fields to decide how it answers, and read them to check what it was asked.
 */
public class FakePlatform implements Platform {
    public boolean ios = true;
    /** The person asked the phone for less motion. */
    public boolean reduceMotion;
    /** What the app asked with {@code Theme.dark}, or null if it follows the phone. */
    public Boolean appearance;
    /** Services whose permission the user denies: "camera", "notifications" or "location". */
    public final Set<String> denied = new HashSet<>();
    /** What the servers answer: those of {@code responses.http}, and the ones that the test adds. */
    public final Responses responses = new Responses();
    /** What the camera and the gallery return; null if the user cancels. */
    public Photo nextPhoto = new Photo(new byte[] {1});
    public Position position = new Position(18.4861, -69.9312, 5);
    /** What the app saved, by path: {@code files/photo.jpg} or {@code storage/name}. */
    public final Map<String, byte[]> stored = new TreeMap<>();
    public final Map<String, byte[]> files = new HashMap<>();
    public final List<String> notifications = new ArrayList<>(), opened = new ArrayList<>(), shared = new ArrayList<>();
    public String clipboard;
    public int vibrations, settingsOpened, frames;
    /** Field being edited with the native control, if {@link #nativeText} is true. */
    public Editable editing;
    public boolean nativeText;

    private final List<Answer<Position>> following = new ArrayList<>();
    private final Disk disk = new MemoryDisk(stored);
    private final Disk cache = new MemoryDisk(new HashMap<>());
    private final SqlEngine databases = new JvmSqlEngine(null);
    private final Thread owner = Thread.currentThread();
    private final Queue<Runnable> waiting = new ConcurrentLinkedQueue<>();

    /** Waits for background work and handles its answers, on the test's thread. */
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
    @Override public boolean reduceMotion() { return reduceMotion; }
    @Override public void openSettings() { settingsOpened++; }
    @Override public Texts texts() { return (t, f) -> t.length() * f.size() / 2; }
    @Override public Resources resources() { return files::get; }
    @Override public Camera camera() { return a -> answer("camera", a, nextPhoto); }
    @Override public Gallery gallery() { return a -> answer("gallery", a, nextPhoto); }
    @Override public Share share() { return (text, photo) -> shared.add(text != null ? text : "photo"); }
    /** What the app opened to play, from first to last. */
    public final List<FakePlayback> players = new ArrayList<>();
    /** The short sounds. */
    public final List<String> sounds = new ArrayList<>();
    /** How many times it asked for time to finish something, and how many are still working. */
    public int backgroundWork, stillWorking;

    @Override
    public Media media() {
        return new Media() {
            @Override
            public Playback audio(String source, Playback.Listener listener) {
                FakePlayback p = new FakePlayback(source, listener);
                players.add(p);
                return p;
            }

            @Override
            public VideoBox video(String source, Playback.Listener listener) {
                FakePlayback p = (FakePlayback) audio(source, listener);
                return new VideoBox() {
                    @Override public Playback playback() { return p; }
                    @Override public void place(float x, float y, float w, float h, float left, float top, float right, float bottom) { p.visible = new float[] {left, top, right, bottom}; }
                    @Override public void hide() { p.visible = null; }
                };
            }

            @Override
            public void sound(String source) {
                sounds.add(source);
            }
        };
    }

    /** What the phone says of its battery. Change it with {@link #charge}. */
    private Battery.Charge battery = new Battery.Charge(80, false);
    private final List<Consumer<Battery.Charge>> batteryFollowers = new ArrayList<>();

    @Override
    public Battery battery() {
        return changed -> {
            batteryFollowers.add(changed);
            changed.accept(battery);
        };
    }

    public void charge(int percent, boolean charging) {
        battery = new Battery.Charge(percent, charging);
        batteryFollowers.forEach(f -> f.accept(battery));
    }

    @Override
    public Background background() {
        return name -> {
            backgroundWork++;
            stillWorking++;
            return () -> stillWorking--;
        };
    }

    @Override public Vibration vibration() { return () -> vibrations++; }

    @Override
    public Location location() {
        return new Location() {
            @Override
            public void locate(Answer<Position> a) {
                answer("location", a, position);
            }

            @Override
            public Watch follow(Answer<Position> a) {
                if (!denied.contains("location")) following.add(a);
                locate(a);
                return () -> following.remove(a);
            }
        };
    }

    /** The person moves: whoever follows the location finds out. */
    public void moveTo(double latitude, double longitude) {
        position = new Position(latitude, longitude, 5);
        for (Answer<Position> a : List.copyOf(following)) a.ok(position);
    }

    /** Whether the app is still using the GPS. */
    public boolean followingLocation() {
        return !following.isEmpty();
    }

    @Override
    public Links links() {
        return url -> opened.add(url);
    }

    @Override
    public Window window() {
        return new Window() {
            @Override public void appearance(Boolean dark) { appearance = dark; }
            @Override public void requestFrame() { frames++; }
            @Override public boolean isUiThread() { return Thread.currentThread() == owner; }

            @Override
            public void run(Runnable task) {
                if (isUiThread()) task.run();
                else waiting.add(task);
            }
        };
    }

    /** The first two bytes of the data are the width and the height. */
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
                notifications.add(title + ": " + body + (delay > 0 ? " (in " + delay / 1000 + " s)" : ""));
                a.ok(null);
            }

            @Override
            public void clearScheduled() {
                notifications.removeIf(n -> n.endsWith(" s)"));
            }
        };
    }

    @Override public Disk disk() { return disk; }
    @Override public Disk cache() { return cache; }
    @Override public String appId() { return "com.example.test"; }
    @Override public SqlEngine databases() { return databases; }

    @Override
    public Clipboard clipboard() {
        return new Clipboard() {
            @Override public String read() { return clipboard; }
            @Override public void write(String text) { clipboard = text; }
        };
    }
}
