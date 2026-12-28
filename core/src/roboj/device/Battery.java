package roboj.device;

import java.util.function.Consumer;
import roboj.platform.Services;
import roboj.signal.Signal;

/**
 * How much battery the phone has. It is read like a signal, so what shows it changes with it:
 *
 * <pre>new Text(() -&gt; Battery.percent() + "%")</pre>
 */
public interface Battery {
    /** {@code percent} is {@link #UNKNOWN} where the phone does not say it, as in the simulator of Xcode. */
    record Charge(int percent, boolean charging) {}

    int UNKNOWN = -1;

    /** Says it now and each time it changes, from any thread. */
    void follow(Consumer<Charge> changed);

    static int percent() {
        return now().percent();
    }

    /** Also when it is full and still plugged in. */
    static boolean charging() {
        return now().charging();
    }

    static Charge now() {
        return Now.of().get();
    }

    /** The one of the platform in use. It is not followed until someone asks. */
    final class Now {
        private static Signal<Charge> charge;

        static {
            Services.onInstall(() -> charge = null);
        }

        private Now() {}

        private static Signal<Charge> of() {
            if (charge == null) {
                Signal<Charge> mine = charge = Signal.signal(new Charge(UNKNOWN, false));
                Services.platform().battery().follow(c -> Services.onUi(() -> mine.set(c)));
            }
            return charge;
        }
    }
}
