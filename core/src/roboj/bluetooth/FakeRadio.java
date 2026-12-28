package roboj.bluetooth;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import roboj.plugin.Plugins;

/**
 * The one that {@code roboj test} uses. The test says which devices are near:
 *
 * <pre>
 * FakeDevice band = new FakeDevice("Band").with("180d", "2a37", (byte) 0, (byte) 72);
 * FakeRadio.now().add(band);
 * app.tap("Band");
 * band.says("180d", "2a37", (byte) 0, (byte) 90);
 * assert app.shows("90");
 * </pre>
 */
public class FakeRadio implements Radio {
    private record Looking(UUID service, Sight sight) {
        void see(FakeDevice d) {
            if (d.has(service)) sight.seen(d.id(), d.name(), d.strength);
        }
    }

    private final List<FakeDevice> near = new ArrayList<>();
    private final List<Looking> looking = new ArrayList<>();
    /** Why it cannot be used, or null. */
    public Problem problem;

    public static FakeRadio now() {
        return (FakeRadio) Plugins.get(Radio.class);
    }

    /** Someone brings it near the phone. */
    public void add(FakeDevice device) {
        near.add(device);
        for (Looking l : List.copyOf(looking)) l.see(device);
    }

    /** Or takes it away. */
    public void remove(FakeDevice device) {
        near.remove(device);
        device.leave();
    }

    public List<FakeDevice> devices() {
        return List.copyOf(near);
    }

    public boolean isScanning() {
        return !looking.isEmpty();
    }

    @Override
    public void prepare(Consumer<Problem> done) {
        done.accept(problem);
    }

    @Override
    public Runnable scan(UUID service, Sight sight) {
        Looking mine = new Looking(service, sight);
        looking.add(mine);
        for (FakeDevice d : List.copyOf(near)) mine.see(d);
        return () -> looking.remove(mine);
    }

    @Override
    public Engine connect(String id, Events events) {
        for (FakeDevice d : near) if (d.id().equals(id)) return d.connect(events);
        events.lost("it is not near");
        return new FakeDevice("").connect(new Nobody());
    }

    /** Whom nobody listens to. */
    private static final class Nobody implements Events {
        @Override public void ready() {}
        @Override public void lost(String why) {}
        @Override public void done(byte[] data) {}
        @Override public void failed(String why) {}
        @Override public void heard(UUID service, UUID value, byte[] data) {}
    }
}
