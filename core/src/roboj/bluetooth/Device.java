package roboj.bluetooth;

import java.util.function.Consumer;
import roboj.platform.Services;
import roboj.signal.Signal;

/** A device that is near. Two of them are the same if they have the same {@link #id}. */
public final class Device {
    private final String id;
    private final Signal<String> name;
    private final Signal<Integer> strength;

    Device(String id, String name, int strength) {
        this.id = id;
        this.name = Signal.signal(name == null ? "" : name);
        this.strength = Signal.signal(strength);
    }

    void update(String nextName, int nextStrength) {
        if (nextName != null && !nextName.isEmpty()) name.set(nextName);
        strength.set(nextStrength);
    }

    /**
     * To know it again another day, on the same phone: another phone gives it another one. An iPhone does not
     * tell the address that is printed on the device.
     */
    public String id() {
        return id;
    }

    /** An empty text if it does not say it. It is read like a signal, because it can arrive later. */
    public String name() {
        return name.get();
    }

    /** How well it is heard, in dBm: -40 is beside the phone, and -90 is far. It is read like a signal. */
    public int strength() {
        return strength.get();
    }

    /** {@code connected} is called when it can be used. If it does not work, the person is told. */
    public void connect(Consumer<Link> connected) {
        connect(connected, Services::toast);
    }

    public void connect(Consumer<Link> connected, Consumer<String> failed) {
        connect(id, connected, failed);
    }

    /** With an {@link #id} that was kept, without looking for it. */
    public static void connect(String id, Consumer<Link> connected, Consumer<String> failed) {
        Bluetooth.radio().prepare(why -> Services.onUi(() -> {
            if (why == null) new Link(id, connected, failed).open();
            else failed.accept(Link.said(why));
        }));
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Device d && d.id.equals(id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return name.peek().isEmpty() ? id : name.peek();
    }
}
