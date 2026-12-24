package roboj.data;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.Temporal;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;

/** Java values as SQLite keeps them, and back. Dates and enums are text, and a boolean is 0 or 1. */
final class Values {
    private Values() {}

    private static final Map<Class<?>, Class<?>> BOXES = Map.of(
            int.class, Integer.class, long.class, Long.class, short.class, Short.class, byte.class, Byte.class,
            double.class, Double.class, float.class, Float.class, boolean.class, Boolean.class, char.class, Character.class);

    private static final Map<Class<?>, Function<Object, Object>> READERS = Map.ofEntries(
            Map.entry(Integer.class, v -> Math.toIntExact(whole(v))),
            Map.entry(Long.class, Values::whole),
            Map.entry(Short.class, v -> (short) whole(v)),
            Map.entry(Byte.class, v -> (byte) whole(v)),
            Map.entry(Double.class, v -> ((Number) v).doubleValue()),
            Map.entry(Float.class, v -> ((Number) v).floatValue()),
            Map.entry(Boolean.class, v -> whole(v) != 0),
            Map.entry(String.class, v -> v instanceof byte[] ? fail() : v.toString()),
            Map.entry(byte[].class, v -> (byte[]) v),
            Map.entry(LocalDate.class, v -> LocalDate.parse((String) v)),
            Map.entry(LocalTime.class, v -> LocalTime.parse((String) v)),
            // SQLite writes its own dates with a space: "2026-12-24 10:30:00".
            Map.entry(LocalDateTime.class, v -> LocalDateTime.parse(((String) v).replace(' ', 'T'))),
            Map.entry(Instant.class, v -> Instant.parse((String) v)));

    private static long whole(Object v) {
        if (v instanceof Double d && d != Math.rint(d)) throw new ArithmeticException();
        return ((Number) v).longValue();
    }

    private static Object fail() {
        throw new ClassCastException();
    }

    /** Whether a single column can be read as this type. */
    static boolean simple(Class<?> type) {
        return type.isPrimitive() || type.isEnum() || READERS.containsKey(type);
    }

    static Object toSql(Object v) {
        if (v == null || v instanceof String || v instanceof Long || v instanceof Double || v instanceof byte[]) return v;
        if (v instanceof Integer || v instanceof Short || v instanceof Byte) return ((Number) v).longValue();
        if (v instanceof Float f) return (double) f;
        if (v instanceof Boolean b) return b ? 1L : 0L;
        if (v instanceof Enum<?> e) return e.name();
        if (v instanceof Temporal || v instanceof Character) return v.toString();
        if (v instanceof Supplier<?> s) return toSql(s.get());
        throw new IllegalArgumentException("A " + v.getClass().getSimpleName() + " cannot be saved in a database. Use text, numbers, boolean, byte[], dates or enums");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static Object fromSql(Object v, Class<?> type, String column) {
        if (v == null) {
            if (type.isPrimitive()) throw new DatabaseException("The column " + column + " is empty (NULL) in some row, and " + type + " cannot be. Use " + BOXES.get(type).getSimpleName());
            return null;
        }
        Class<?> target = BOXES.getOrDefault(type, type);
        try {
            if (target.isEnum()) return Enum.valueOf((Class) target, (String) v);
            Function<Object, Object> reader = READERS.get(target);
            if (reader != null) return reader.apply(v);
        } catch (RuntimeException e) {
            throw new DatabaseException("The column " + column + " has " + show(v) + ", which is not a valid " + type.getSimpleName(), e);
        }
        throw new DatabaseException("The column " + column + " cannot be read as " + type.getSimpleName() + ". Use text, numbers, boolean, byte[], dates or enums");
    }

    private static String show(Object v) {
        return v instanceof String s ? "\"" + s + "\"" : v instanceof byte[] b ? b.length + " bytes" : v.toString();
    }
}
