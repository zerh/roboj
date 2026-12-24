package roboj.device;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import roboj.platform.Later;
import roboj.platform.Playback;
import roboj.platform.Services;
import roboj.signal.Computed;
import roboj.signal.Effect;
import roboj.signal.Signal;

/**
 * Something that sounds, from {@link Audio#open} or from a {@code Video}. Its state are signals, so a
 * button or a {@code Slider} can follow it.
 *
 * <pre>
 * new Button(() -> song.playing().get() ? "Pause" : "Play", song::toggle)
 * new Slider(0, 1).bind(song.progress())
 * </pre>
 */
public final class Player {
    private static final long EVERY = 250;
    private static final List<Player> OPEN = new ArrayList<>();

    static {
        // The simulator's reload, or the next test: what was sounding belongs to the previous app.
        Services.onInstall(() -> {
            for (Player p : new ArrayList<>(OPEN)) p.close();
        });
    }

    private final Playback playback;
    private final Signal<Boolean> playing = Signal.signal(false);
    private final Signal<Double> progress = Signal.signal(0.0);
    private final Signal<Double> duration = Signal.signal(0.0);
    private final Computed<Double> position = Signal.computed(() -> progress.get() * duration.get());
    private final Effect seeks;
    /** The progress that the player itself said: another one means that someone moved it. */
    private double told;
    private double liveAt;
    private Runnable ended;
    private boolean closed, watching;

    /** Apps use {@link Audio#open} or {@code Video.player()}. */
    public Player(Function<Playback.Listener, Playback> open) {
        playback = open.apply(new Playback.Listener() {
            @Override
            public void playing(boolean on) {
                Services.onUi(() -> changed(on));
            }

            @Override
            public void ended() {
                Services.onUi(() -> {
                    if (closed) return;
                    changed(false);
                    tell(1);
                    if (ended != null) ended.run();
                });
            }

            @Override
            public void failed(String reason) {
                Services.onUi(() -> {
                    if (closed) return;
                    changed(false);
                    System.err.println("RoboJ: could not play it: " + reason);
                    Services.toast(roboj.platform.Words.say("No se pudo reproducir", "Could not play it"));
                });
            }
        });
        OPEN.add(this);
        seeks = Effect.of(() -> {
            double wanted = progress.get();
            if (wanted != told && duration.peek() > 0) seek(wanted * duration.peek());
        });
        watch();
    }

    // ---- controls ----

    public void play() {
        if (closed) return;
        if (progress.peek() >= 1) seek(0);
        playback.play();
        changed(true);
    }

    public void pause() {
        if (closed) return;
        playback.pause();
        changed(false);
    }

    public void toggle() {
        if (playing.peek()) pause();
        else play();
    }

    /** Goes to that second. */
    public void seek(double seconds) {
        if (closed) return;
        double to = Math.max(0, duration.peek() > 0 ? Math.min(duration.peek(), seconds) : seconds);
        playback.seek(to);
        if (duration.peek() > 0) tell(to / duration.peek());
    }

    /** From 0 to 1. */
    public Player volume(double level) {
        if (!closed) playback.volume(Math.max(0, Math.min(1, level)));
        return this;
    }

    /**
     * Goes on sounding when the person leaves the app or locks the phone, with controls on the lock
     * screen. The permissions are declared by themselves.
     */
    public Player background(NowPlaying info) {
        if (!closed) playback.background(info);
        return this;
    }

    public Player onEnd(Runnable action) {
        ended = action;
        return this;
    }

    /** Stops and frees it. */
    public void close() {
        if (closed) return;
        closed = true;
        OPEN.remove(this);
        seeks.dispose();
        playback.close();
        playing.set(false);
    }

    // ---- state ----

    public Signal<Boolean> playing() {
        return playing;
    }

    /** From 0 to 1. Changing it moves the sound to that point. */
    public Signal<Double> progress() {
        return progress;
    }

    /** In seconds. */
    public Computed<Double> position() {
        return position;
    }

    /** In seconds, or 0 while it is not known. */
    public Signal<Double> duration() {
        return duration;
    }

    private void changed(boolean on) {
        if (closed) return;
        playing.set(on);
        if (on) watch();
    }

    private void tell(double now) {
        told = now;
        progress.set(now);
    }

    /** Asks where it is, while it plays or until its duration is known. */
    private void watch() {
        if (watching) return;
        watching = true;
        liveAt = System.currentTimeMillis();
        look();
    }

    private void look() {
        if (closed) {
            watching = false;
            return;
        }
        double length = playback.duration();
        if (length > 0 && length != duration.peek()) duration.set(length);
        if (length > 0 && playing.peek()) tell(Math.max(0, Math.min(1, playback.position() / length)));
        boolean waiting = length <= 0 && System.currentTimeMillis() - liveAt < 20_000;
        if (playing.peek() || waiting) Later.run(EVERY, this::look);
        else watching = false;
    }
}
