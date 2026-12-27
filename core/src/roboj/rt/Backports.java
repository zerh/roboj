package roboj.rt;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Methods from Java 11 to 25 missing in the phones' runtime. When building for Android and iOS,
 * calls to the originals are switched to these; the desktop does not use them. For instance
 * methods, the first parameter is the object.
 */
public final class Backports {
    private Backports() {}

    /** Classes whose method of the same name is replaced. */
    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.METHOD)
    public @interface Replaces {
        Class<?>[] value();
        boolean isStatic() default false;
    }

    // ---- String ----

    private static int start(String s) {
        int i = 0;
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++;
        return i;
    }

    private static int end(String s) {
        int i = s.length();
        while (i > 0 && Character.isWhitespace(s.charAt(i - 1))) i--;
        return i;
    }

    @Replaces(String.class)
    public static boolean isBlank(String s) {
        return start(s) == s.length();
    }

    @Replaces(String.class)
    public static String strip(String s) {
        int from = start(s);
        return from == s.length() ? "" : s.substring(from, end(s));
    }

    @Replaces(String.class)
    public static String stripLeading(String s) {
        return s.substring(start(s));
    }

    @Replaces(String.class)
    public static String stripTrailing(String s) {
        return s.substring(0, end(s));
    }

    @Replaces(String.class)
    public static String repeat(String s, int count) {
        if (count < 0) throw new IllegalArgumentException("count is negative: " + count);
        StringBuilder b = new StringBuilder(s.length() * count);
        for (int i = 0; i < count; i++) b.append(s);
        return b.toString();
    }

    @Replaces(String.class)
    public static Stream<String> lines(String s) {
        List<String> out = new ArrayList<>();
        int from = 0;
        while (from < s.length()) {
            int i = from;
            while (i < s.length() && s.charAt(i) != '\n' && s.charAt(i) != '\r') i++;
            out.add(s.substring(from, i));
            if (i + 1 < s.length() && s.charAt(i) == '\r' && s.charAt(i + 1) == '\n') i++;
            from = i + 1;
        }
        return out.stream();
    }

    @Replaces(String.class)
    public static String formatted(String s, Object[] args) {
        return String.format(s, args);
    }

    @Replaces({StringBuilder.class, CharSequence.class})
    public static boolean isEmpty(CharSequence s) {
        return s.length() == 0;
    }

    // ---- collections ----

    @Replaces(Stream.class)
    public static <T> List<T> toList(Stream<T> s) {
        List<T> out = s.collect(Collectors.toCollection(ArrayList::new));
        return Collections.unmodifiableList(out);
    }

    private static void requireSome(List<?> list) {
        if (list.isEmpty()) throw new NoSuchElementException();
    }

    @Replaces({List.class, ArrayList.class})
    public static Object getFirst(List<?> list) {
        requireSome(list);
        return list.get(0);
    }

    @Replaces({List.class, ArrayList.class})
    public static Object getLast(List<?> list) {
        requireSome(list);
        return list.get(list.size() - 1);
    }

    @Replaces({List.class, ArrayList.class})
    public static Object removeFirst(List<?> list) {
        requireSome(list);
        return list.remove(0);
    }

    @Replaces({List.class, ArrayList.class})
    public static Object removeLast(List<?> list) {
        requireSome(list);
        return list.remove(list.size() - 1);
    }

    @Replaces({List.class, ArrayList.class})
    public static void addFirst(List<Object> list, Object item) {
        list.add(0, item);
    }

    @Replaces({List.class, ArrayList.class})
    public static void addLast(List<Object> list, Object item) {
        list.add(item);
    }

    // ---- dates ----

    /** The one of MobiVM writes "PM \u251cMinute: 5\u2524 \u251cHour: 1\u2524". The old formats do it well, and their styles are in the same order. */
    @Replaces(value = DateTimeFormatter.class, isStatic = true)
    public static DateTimeFormatter ofLocalizedTime(FormatStyle style) {
        return like(DateFormat.getTimeInstance(style.ordinal()));
    }

    @Replaces(value = DateTimeFormatter.class, isStatic = true)
    public static DateTimeFormatter ofLocalizedDate(FormatStyle style) {
        return like(DateFormat.getDateInstance(style.ordinal()));
    }

    private static DateTimeFormatter like(DateFormat format) {
        return DateTimeFormatter.ofPattern(((SimpleDateFormat) format).toPattern());
    }

    // ---- others ----

    @Replaces(value = Character.class, isStatic = true)
    public static String toString(int codePoint) {
        return new String(Character.toChars(codePoint));
    }

    @Replaces(Optional.class)
    public static Object orElseThrow(Optional<?> o) {
        if (!o.isPresent()) throw new NoSuchElementException("No value present");
        return o.get();
    }

    @Replaces(Optional.class)
    public static boolean isEmpty(Optional<?> o) {
        return !o.isPresent();
    }

    @Replaces(Optional.class)
    public static void ifPresentOrElse(Optional<Object> o, Consumer<Object> some, Runnable none) {
        if (o.isPresent()) some.accept(o.get());
        else none.run();
    }

    @Replaces(Optional.class)
    public static Optional<?> or(Optional<?> o, Supplier<? extends Optional<?>> other) {
        return o.isPresent() ? o : other.get();
    }

    @Replaces(Optional.class)
    public static Stream<?> stream(Optional<?> o) {
        return o.isPresent() ? Stream.of(o.get()) : Stream.empty();
    }

    @Replaces(value = Predicate.class, isStatic = true)
    public static <T> Predicate<T> not(Predicate<? super T> p) {
        return x -> !p.test(x);
    }

    @Replaces(InputStream.class)
    public static byte[] readAllBytes(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
        return out.toByteArray();
    }

    @Replaces(value = Math.class, isStatic = true)
    public static int clamp(long value, int min, int max) {
        if (min > max) throw new IllegalArgumentException(min + " > " + max);
        return (int) Math.min(max, Math.max(value, min));
    }

    @Replaces(value = Math.class, isStatic = true)
    public static long clamp(long value, long min, long max) {
        if (min > max) throw new IllegalArgumentException(min + " > " + max);
        return Math.min(max, Math.max(value, min));
    }

    @Replaces(value = Math.class, isStatic = true)
    public static double clamp(double value, double min, double max) {
        if (!(min <= max)) throw new IllegalArgumentException(min + " > " + max);
        return Math.min(max, Math.max(value, min));
    }

    @Replaces(value = Math.class, isStatic = true)
    public static float clamp(float value, float min, float max) {
        if (!(min <= max)) throw new IllegalArgumentException(min + " > " + max);
        return Math.min(max, Math.max(value, min));
    }
}
