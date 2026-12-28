package roboj.bluetooth;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import roboj.platform.Services;
import roboj.platform.Words;
import roboj.plugin.Plugins;

/**
 * Devices with Bluetooth of low energy: bands, sensors, lamps, locks. The permission is asked for by itself.
 *
 * <pre>
 * private Scan scan;
 *
 * protected void onMount() { scan = Bluetooth.scan("180d", devices::add); }
 * protected void onUnmount() { scan.stop(); }
 * </pre>
 *
 * It is not for headphones, nor for the printers and modules of the old Bluetooth, which work in another way.
 */
public final class Bluetooth {
    private Bluetooth() {}

    /** A search that is going on. It uses battery: stop it when the device appears, or when nobody is looking. */
    public interface Scan {
        void stop();
    }

    /** All the devices that are near. {@code found} is called once for each one. */
    public static Scan scan(Consumer<Device> found) {
        return look(null, found, Bluetooth::explain);
    }

    /** Only those that have that service. It is better: it finds them sooner, and the person does not see the ones of the neighbors. */
    public static Scan scan(String service, Consumer<Device> found) {
        return scan(service, found, Bluetooth::explain);
    }

    /** The app takes care of what happens if there is no Bluetooth. Without {@code problem}, RoboJ tells the person. */
    public static Scan scan(String service, Consumer<Device> found, Consumer<Problem> problem) {
        return look(Uuids.of(service), found, problem);
    }

    private static Scan look(UUID service, Consumer<Device> found, Consumer<Problem> problem) {
        Search search = new Search(found);
        radio().prepare(why -> Services.onUi(() -> {
            if (why != null) problem.accept(why);
            else search.begin(service);
        }));
        return search;
    }

    static Radio radio() {
        return Plugins.get(Radio.class);
    }

    private static void explain(Problem why) {
        switch (why) {
            case DENIED -> Services.<Void>answer(Words.say("el Bluetooth", "Bluetooth"), v -> {}).denied();
            case OFF -> Services.toast(Words.say("Enciende el Bluetooth para buscar aparatos", "Turn on Bluetooth to look for devices"));
            case MISSING -> Services.toast(Words.say("Este teléfono no tiene Bluetooth", "This phone has no Bluetooth"));
        }
    }

    private static final class Search implements Scan {
        private final Consumer<Device> found;
        private final Map<String, Device> seen = new HashMap<>();
        private Runnable end;
        private boolean stopped;

        Search(Consumer<Device> found) {
            this.found = found;
        }

        void begin(UUID service) {
            if (stopped) return;
            end = radio().scan(service, (id, name, strength) -> Services.onUi(() -> see(id, name, strength)));
            // It can be stopped by the first one that it finds.
            if (stopped) end.run();
        }

        private void see(String id, String name, int strength) {
            if (stopped) return;
            Device known = seen.get(id);
            if (known != null) {
                known.update(name, strength);
                return;
            }
            Device next = new Device(id, name, strength);
            seen.put(id, next);
            found.accept(next);
        }

        @Override
        public void stop() {
            if (stopped) return;
            stopped = true;
            if (end != null) end.run();
        }
    }
}
