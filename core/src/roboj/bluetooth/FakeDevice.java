package roboj.bluetooth;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** A device that is not there, for {@link FakeRadio}. What the app writes is what it reads later. */
public final class FakeDevice {
    private final String name;
    /** By {@code service/value}. */
    private final Map<String, byte[]> values = new HashMap<>();
    private final Set<UUID> services = new HashSet<>();
    private Connection connection;
    /** How many times it does not let the phone connect, as real ones do. */
    public int refusals;
    public int strength = -50;

    public FakeDevice(String name) {
        this.name = name;
    }

    /** It has this value, which starts like this. */
    public FakeDevice with(String service, String value, byte... data) {
        services.add(Uuids.of(service));
        values.put(key(Uuids.of(service), Uuids.of(value)), data);
        return this;
    }

    /** The value changes, and the app knows it if it listens. */
    public void says(String service, String value, byte... data) {
        UUID s = Uuids.of(service), v = Uuids.of(value);
        with(service, value, data);
        if (connection != null && connection.listened.contains(key(s, v))) connection.events.heard(s, v, data);
    }

    /** What it has now, or null if it does not have that value. */
    public byte[] value(String service, String value) {
        return values.get(key(Uuids.of(service), Uuids.of(value)));
    }

    public boolean isConnected() {
        return connection != null;
    }

    /** As if it had been turned off. */
    public void leave() {
        Connection was = connection;
        connection = null;
        if (was != null) was.events.lost("");
    }

    public String name() {
        return name;
    }

    String id() {
        return "fake:" + name;
    }

    boolean has(UUID service) {
        return service == null || services.contains(service);
    }

    private static String key(UUID service, UUID value) {
        return service + "/" + value;
    }

    Radio.Engine connect(Radio.Events events) {
        if (refusals > 0) {
            refusals--;
            events.lost("133");
            return new Connection(events);
        }
        connection = new Connection(events);
        events.ready();
        return connection;
    }

    private final class Connection implements Radio.Engine {
        private final Radio.Events events;
        private final Set<String> listened = new HashSet<>();

        Connection(Radio.Events events) {
            this.events = events;
        }

        private boolean missing(String key) {
            if (values.containsKey(key)) return false;
            events.failed("the device does not have it");
            return true;
        }

        @Override
        public void read(UUID service, UUID value) {
            if (!missing(key(service, value))) events.done(values.get(key(service, value)));
        }

        @Override
        public void write(UUID service, UUID value, byte[] data) {
            if (missing(key(service, value))) return;
            values.put(key(service, value), data);
            events.done(null);
        }

        @Override
        public void listen(UUID service, UUID value) {
            if (missing(key(service, value))) return;
            listened.add(key(service, value));
            events.done(null);
        }

        @Override
        public void close() {
            if (connection == this) connection = null;
        }
    }
}
