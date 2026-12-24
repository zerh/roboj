package roboj.data;

import java.util.List;

/** For queries of a single column. */
record ColumnMapper<T>(Class<T> type) implements RowMapper<T> {
    @Override
    public void check(List<String> columns) {
        if (columns.size() != 1) throw new DatabaseException("The query returns " + columns.size() + " columns. For a " + type.getSimpleName() + ", ask for only one, or use a record");
    }

    @Override
    public T map(ResultRow row) {
        return row.get(row.columns().get(0), type);
    }
}
