package roboj.device;

import java.util.function.Consumer;
import roboj.platform.Services;
import roboj.platform.Words;

/** Location while the app is in use. The permission is requested by itself. */
public interface Location {
    void locate(Answer<Position> answer);

    /** {@code answer.ok} each time the phone moves, until it is stopped. */
    Watch follow(Answer<Position> answer);

    /** Location that is being followed. */
    interface Watch {
        /** Stops following. The GPS uses battery: call it when the location is no longer on screen. */
        void stop();
    }

    /** Where the phone is, once. */
    static void get(Consumer<Position> done) {
        Services.platform().location().locate(Services.answer(what(), done));
    }

    /**
     * Where the phone is, now and each time it moves.
     *
     * <pre>
     * private Location.Watch watch;
     *
     * protected void onMount() { watch = Location.watch(here::set); }
     * protected void onUnmount() { watch.stop(); }
     * </pre>
     */
    static Watch watch(Consumer<Position> moved) {
        boolean[] stopped = {false};
        // What was already on its way when it stopped is not delivered.
        Watch watch = Services.platform().location().follow(Services.answer(what(), p -> {
            if (!stopped[0]) moved.accept(p);
        }));
        return () -> {
            if (stopped[0]) return;
            stopped[0] = true;
            watch.stop();
        };
    }

    private static String what() {
        return Words.say("tu ubicación", "your location");
    }
}
