package roboj.data;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import roboj.platform.Rows;

/** A {@link ResultRow} over the values that arrived from SQLite. */
final class SqlRow implements ResultRow {
    /** Where each name was found, shared by all the rows of a query. */
    private final Map<String, Integer> places;
    private final List<String> columns;
    private final Object[] values;

    private SqlRow(List<String> columns, Map<String, Integer> places, Object[] values) {
        this.columns = columns;
        this.places = places;
        this.values = values;
    }

    static <T> List<T> map(Rows rows, RowMapper<T> mapper) {
        List<String> columns = List.copyOf(rows.columns());
        mapper.check(columns);
        Map<String, Integer> places = new HashMap<>();
        List<T> out = new ArrayList<>(rows.values().size());
        for (Object[] values : rows.values()) out.add(mapper.map(new SqlRow(columns, places, values)));
        return out;
    }

    /** Position of a column, or -1. If two have the same name, as in a JOIN, the first one. */
    static int find(List<String> columns, String name) {
        for (int i = 0; i < columns.size(); i++) if (plain(columns.get(i)).equals(plain(name))) return i;
        return -1;
    }

    private static String plain(String name) {
        return name.replace("_", "").toLowerCase(Locale.ROOT);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T get(String column, Class<T> type) {
        int at = places.computeIfAbsent(column, c -> find(columns, c));
        if (at < 0) throw new DatabaseException("The query has no column \"" + column + "\". It returns: " + String.join(", ", columns));
        return (T) Values.fromSql(values[at], type, columns.get(at));
    }

    @Override
    public List<String> columns() {
        return columns;
    }
}
