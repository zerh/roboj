package roboj.device;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import roboj.signal.Effect;
import roboj.signal.ListSignal;
import roboj.signal.Signal;
import roboj.platform.Services;

/**
 * Data that survives closing the app. It is private to the app but not encrypted: do not store
 * passwords.
 *
 * <pre>Signal&lt;String&gt; name = Storage.signal("name", "");</pre>
 */
public interface Storage {
    /** Null if it does not exist. */
    byte[] load(String name);

    /** With null {@code data}, deletes it. */
    void store(String name, byte[] data);

    // ---- direct use ----

    static byte[] read(String name) {
        return Services.platform().storage().load(name);
    }

    static void write(String name, byte[] data) {
        Services.platform().storage().store(name, data);
    }

    static void remove(String name) {
        write(name, null);
    }

    static String get(String name, String fallback) {
        byte[] data = read(name);
        return data == null ? fallback : new String(data, StandardCharsets.UTF_8);
    }

    static void put(String name, String value) {
        write(name, value.getBytes(StandardCharsets.UTF_8));
    }

    // ---- signals that save themselves ----

    private static <T> Signal<T> saved(String name, T fallback, Function<String, T> parse) {
        String text = get(name, null);
        Signal<T> s = Signal.signal(text == null ? fallback : parse.apply(text));
        boolean[] first = {true};
        Effect.of(() -> {
            T value = s.get();
            if (!first[0]) put(name, String.valueOf(value));
            first[0] = false;
        });
        return s;
    }

    static Signal<String> signal(String name, String fallback) {
        return saved(name, fallback, t -> t);
    }

    static Signal<Integer> signal(String name, int fallback) {
        return saved(name, fallback, Integer::valueOf);
    }

    static Signal<Double> signal(String name, double fallback) {
        return saved(name, fallback, Double::valueOf);
    }

    static Signal<Boolean> signal(String name, boolean fallback) {
        return saved(name, fallback, Boolean::valueOf);
    }

    /** A list that saves itself. Each element is converted to text and back. */
    static <T> ListSignal<T> list(String name, Function<T, String> encode, Function<String, T> decode) {
        ListSignal<T> list = Signal.listSignal();
        List<T> items = new ArrayList<>();
        for (String line : get(name, "").split("\n")) if (!line.isEmpty()) items.add(decode.apply(unescape(line.substring(1))));
        list.set(items);
        boolean[] first = {true};
        Effect.of(() -> {
            StringBuilder out = new StringBuilder();
            for (T item : list.get()) out.append('-').append(encode.apply(item).replace("\\", "\\\\").replace("\n", "\\n")).append('\n');
            if (!first[0]) put(name, out.toString());
            first[0] = false;
        });
        return list;
    }

    private static String unescape(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) c = s.charAt(++i) == 'n' ? '\n' : '\\';
            b.append(c);
        }
        return b.toString();
    }
}
