package roboj.data;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Turns each row of a query into a value. */
interface RowReader<T> {
    T read(Object[] row);

    /** Decides once, from the columns, where each part of the value comes from. */
    static <T> RowReader<T> of(Class<T> type, List<String> columns) {
        return Values.simple(type) ? column(type, columns) : record(RecordType.of(type), columns);
    }

    @SuppressWarnings("unchecked")
    private static <T> RowReader<T> column(Class<T> type, List<String> columns) {
        if (columns.size() != 1) throw new DatabaseException("The query returns " + columns.size() + " columns. For a " + type.getSimpleName() + ", ask for only one, or use a record");
        return row -> (T) Values.fromSql(row[0], type, columns.get(0));
    }

    private static <T> RowReader<T> record(RecordType<T> type, List<String> columns) {
        List<String> plain = new ArrayList<>();
        for (String c : columns) plain.add(plain(c));
        int size = type.names().size();
        int[] from = new int[size];
        for (int i = 0; i < size; i++) {
            from[i] = plain.indexOf(plain(type.names().get(i)));
            if (from[i] < 0) throw new DatabaseException("The query has no column for \"" + type.names().get(i) + "\" of " + type.name() + ". It returns: " + String.join(", ", columns));
        }
        return row -> {
            Object[] values = new Object[size];
            for (int i = 0; i < size; i++) values[i] = Values.fromSql(row[from[i]], type.types().get(i), columns.get(from[i]));
            return type.create(values);
        };
    }

    /** {@code unit_price} and {@code unitPrice} are the same. */
    private static String plain(String name) {
        return name.replace("_", "").toLowerCase(Locale.ROOT);
    }
}
