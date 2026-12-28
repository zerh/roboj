package roboj.plugin;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * What the app gets from its plugins. A plugin has a contract, which is an interface in plain Java,
 * and an implementation for each place where the app runs. The app only knows the contract:
 *
 * <pre>Plugins.get(Biometrics.class).confirm("Open your account", ok -&gt; { if (ok) open(); });</pre>
 *
 * {@code roboj add} brings them, and RoboJ connects the implementation of each phone. In a test,
 * {@link #offer} puts yours.
 */
public final class Plugins {
    private static final Map<Class<?>, Supplier<?>> OFFERS = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Object> MADE = new ConcurrentHashMap<>();

    private Plugins() {}

    /** The same object each time. Fails if nobody implements it here: see {@link #has}. */
    public static <T> T get(Class<T> contract) {
        Object made = MADE.get(contract);
        if (made == null) {
            Supplier<?> offer = OFFERS.get(contract);
            if (offer == null) throw new IllegalStateException("No plugin implements " + contract.getName() + " here. Add it with \"roboj add\"; in a test, use Plugins.offer(...)");
            // Not computeIfAbsent: making one can ask for another.
            made = offer.get();
            Object before = MADE.putIfAbsent(contract, made);
            if (before != null) made = before;
        }
        return contract.cast(made);
    }

    /** Whether there is one here. A plugin can work on only one of the phones. */
    public static boolean has(Class<?> contract) {
        return OFFERS.containsKey(contract);
    }

    /** Says who implements a contract, instead of whoever did it before. It is made the first time that someone asks. */
    public static <T> void offer(Class<T> contract, Supplier<? extends T> implementation) {
        OFFERS.put(contract, implementation);
        MADE.remove(contract);
    }

    /** Without any. */
    public static void clear() {
        OFFERS.clear();
        MADE.clear();
    }
}
