package roboj.data;

import java.util.List;

/**
 * Turns each row of a query into an object.
 *
 * <pre>row -> new Product(row.getLong("id"), row.getString("name"))</pre>
 */
@FunctionalInterface
public interface RowMapper<T> {
    T map(ResultRow row);

    /** Called once per query, even if it returns no rows. It can reject columns that do not fit. */
    default void check(List<String> columns) {}

    /** The one for a record, by the names of its components, or for the type of a single column. */
    static <T> RowMapper<T> to(Class<T> type) {
        return Values.simple(type) ? new ColumnMapper<>(type) : new RecordMapper<>(RecordType.of(type));
    }
}
