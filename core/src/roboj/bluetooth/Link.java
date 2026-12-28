package roboj.bluetooth;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.function.Consumer;
import roboj.platform.Later;
import roboj.platform.Services;
import roboj.platform.Words;

/**
 * A connection with a device. It has services, and each one has values that are read, written or listened to:
 *
 * <pre>
 * device.connect(link -&gt; {
 *     link.listen("180d", "2a37", data -&gt; beats.set(data[1] &amp; 0xFF));
 *     link.onLost(() -&gt; toast("The band went away"));
 * });
 * </pre>
 *
 * What is asked for waits for its turn, because phones only do one thing at a time. Close it when it is not needed:
 * many devices only talk to one phone.
 */
public final class Link {
    /** Android often fails the first time, without a reason. */
    private static final int TRIES = 3, BETWEEN = 600, CONNECTING = 15_000, ANSWERING = 10_000;

    private record Value(UUID service, UUID value) {}

    /** Something that was asked for. */
    private record Order(String what, Consumer<Radio.Engine> action, Consumer<byte[]> done) {}

    private final String id;
    private final Consumer<Link> connected;
    private final Consumer<String> failed;
    private final Queue<Order> waiting = new ArrayDeque<>();
    private final Map<Value, Consumer<byte[]>> listeners = new HashMap<>();
    private Consumer<String> onProblem = Services::toast;
    private Runnable onLost = () -> {};
    private Radio.Engine engine;
    /** What it answered before there was an engine. */
    private final Queue<Runnable> early = new ArrayDeque<>();
    private Order current;
    private int tries;
    private boolean ready, closed;

    Link(String id, Consumer<Link> connected, Consumer<String> failed) {
        this.id = id;
        this.connected = connected;
        this.failed = failed;
    }

    // ---- what the app asks for ----

    public void read(String service, String value, Consumer<byte[]> done) {
        Value v = value(service, value);
        ask(new Order(value, e -> e.read(v.service, v.value), done));
    }

    public void write(String service, String value, byte[] data) {
        write(service, value, data, () -> {});
    }

    /** {@code done} is called when the device has it. */
    public void write(String service, String value, byte[] data, Runnable done) {
        Value v = value(service, value);
        byte[] copy = data.clone();
        ask(new Order(value, e -> e.write(v.service, v.value, copy), x -> done.run()));
    }

    /** {@code changed} is called each time that the device says it. */
    public void listen(String service, String value, Consumer<byte[]> changed) {
        Value v = value(service, value);
        listeners.put(v, changed);
        ask(new Order(value, e -> e.listen(v.service, v.value), x -> {}));
    }

    /** The device went far or was turned off. It is not called after {@link #close}. */
    public Link onLost(Runnable action) {
        onLost = action;
        return this;
    }

    /** Something that was asked for did not work. Without this, the person is told. */
    public Link onProblem(Consumer<String> action) {
        onProblem = action;
        return this;
    }

    public boolean isOpen() {
        return ready && !closed;
    }

    public void close() {
        if (closed) return;
        closed = true;
        waiting.clear();
        current = null;
        if (engine != null) engine.close();
    }

    private static Value value(String service, String value) {
        return new Value(Uuids.of(service), Uuids.of(value));
    }

    // ---- connecting ----

    void open() {
        int mine = ++tries;
        Later.run(CONNECTING, () -> {
            if (!ready && !closed && tries == mine) end(Words.say("no responde", "it does not answer"));
        });
        engine = null;
        Radio.Engine next = Bluetooth.radio().connect(id, new Radio.Events() {
            @Override public void ready() { on(mine, Link.this::begin); }
            @Override public void lost(String why) { on(mine, () -> retry(mine, why)); }
            @Override public void done(byte[] data) { on(mine, () -> finish(data)); }
            @Override public void failed(String why) { on(mine, () -> problem(why)); }
            @Override public void heard(UUID service, UUID value, byte[] data) { on(mine, () -> tell(new Value(service, value), data)); }
        });
        engine = next;
        for (Runnable r; (r = early.poll()) != null; ) if (!closed && mine == tries) r.run();
    }

    /** What arrives late, from another try or after closing, does not matter. */
    private void on(int attempt, Runnable what) {
        Services.onUi(() -> {
            if (closed || attempt != tries) return;
            if (engine == null) early.add(what);
            else what.run();
        });
    }

    private void begin() {
        if (ready) return;
        ready = true;
        connected.accept(this);
        next();
    }

    private void retry(int attempt, String why) {
        if (ready || attempt == TRIES) {
            end(why);
        } else {
            engine.close();
            // Another number, so that what is left of this one is not heard.
            tries++;
            Later.run(BETWEEN, () -> {
                if (closed) return;
                tries = attempt;
                open();
            });
        }
    }

    private void end(String why) {
        if (engine != null) engine.close();
        boolean was = ready;
        closed = true;
        waiting.clear();
        current = null;
        if (was) onLost.run();
        else failed.accept(Words.say("No se pudo conectar: ", "Could not connect: ") + why);
    }

    static String said(Problem why) {
        return switch (why) {
            case OFF -> Words.say("El Bluetooth está apagado", "Bluetooth is off");
            case DENIED -> Words.say("La app no tiene permiso para usar el Bluetooth", "The app is not allowed to use Bluetooth");
            case MISSING -> Words.say("Este teléfono no tiene Bluetooth", "This phone has no Bluetooth");
        };
    }

    // ---- one thing at a time ----

    private void ask(Order order) {
        if (closed) return;
        waiting.add(order);
        next();
    }

    private void next() {
        if (!ready || closed || current != null || waiting.isEmpty()) return;
        Order mine = current = waiting.poll();
        Later.run(ANSWERING, () -> {
            if (!closed && current == mine) problem(Words.say("no responde", "it does not answer"));
        });
        mine.action.accept(engine);
    }

    private void finish(byte[] data) {
        if (current == null) return;
        Order done = current;
        current = null;
        done.done.accept(data);
        next();
    }

    private void problem(String why) {
        if (current == null) return;
        Order wrong = current;
        current = null;
        onProblem.accept(wrong.what + ": " + why);
        next();
    }

    private void tell(Value value, byte[] data) {
        Consumer<byte[]> who = listeners.get(value);
        if (who != null) who.accept(data);
    }
}
