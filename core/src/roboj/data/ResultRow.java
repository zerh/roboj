package roboj.data;

import java.util.List;

/**
 * One row of a query. The columns are found by name, without telling {@code unitPrice} from
 * {@code unit_price}. It only lives while it is being read: do not keep it.
 */
public interface ResultRow {
    /** Any of the types that a {@link Database} knows. Null if the column is empty. */
    <T> T get(String column, Class<T> type);

    /** Null if the column is empty. */
    default String getString(String column) {
        return get(column, String.class);
    }

    /** If the column can be empty, use {@code get(column, Integer.class)}. */
    default int getInt(String column) {
        return get(column, int.class);
    }

    default long getLong(String column) {
        return get(column, long.class);
    }

    default double getDouble(String column) {
        return get(column, double.class);
    }

    default boolean getBoolean(String column) {
        return get(column, boolean.class);
    }

    /** Null if the column is empty. */
    default byte[] getBytes(String column) {
        return get(column, byte[].class);
    }

    /** The names of the columns, in the order of the query. */
    List<String> columns();
}
