package roboj.data;

import java.io.UncheckedIOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import roboj.platform.Services;
import roboj.platform.Words;
import roboj.signal.Effect;
import roboj.signal.ListSignal;
import roboj.signal.Signal;

/**
 * Small values that survive closing the app, such as its settings. They are private to it but not
 * encrypted: do not store passwords. For documents and photos there is {@link Files}, and for many
 * records, {@link Database}.
 *
 * <pre>Signal&lt;String&gt; name = Storage.signal("name", "");</pre>
 */
public final class Storage {
    private Storage() {}

    // ---- direct use ----

    public static String get(String name, String fallback) {
        byte[] data = Services.platform().disk().read(path(name));
        return data == null ? fallback : new String(data, StandardCharsets.UTF_8);
    }

    public static void put(String name, String value) {
        try {
            Services.platform().disk().write(path(name), value.getBytes(StandardCharsets.UTF_8));
        } catch (UncheckedIOException e) {
            // It happens while a signal changes, where nobody could catch it.
            Services.toast(Words.say("No se pudo guardar. ¿Queda espacio en el teléfono?", "Could not save. Is the phone out of space?"));
        }
    }

    public static void remove(String name) {
        Services.platform().disk().delete(path(name));
    }

    private static String path(String name) {
        try {
            return "storage/" + URLEncoder.encode(name, "UTF-8").replace("*", "%2A").replace(".", "%2E");
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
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

    public static Signal<String> signal(String name, String fallback) {
        return saved(name, fallback, t -> t);
    }

    public static Signal<Integer> signal(String name, int fallback) {
        return saved(name, fallback, Integer::valueOf);
    }

    public static Signal<Double> signal(String name, double fallback) {
        return saved(name, fallback, Double::valueOf);
    }

    public static Signal<Boolean> signal(String name, boolean fallback) {
        return saved(name, fallback, Boolean::valueOf);
    }

    /** A list that saves itself. Each element is converted to text and back. */
    public static <T> ListSignal<T> list(String name, Function<T, String> encode, Function<String, T> decode) {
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
