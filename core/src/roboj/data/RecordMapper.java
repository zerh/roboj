package roboj.data;

import java.util.List;

/** Each component of the record takes the column with its name. */
record RecordMapper<T>(RecordType<T> type) implements RowMapper<T> {
    @Override
    public void check(List<String> columns) {
        for (String name : type.names()) {
            if (SqlRow.find(columns, name) < 0) throw new DatabaseException("The query has no column for \"" + name + "\" of " + type.name() + ". It returns: " + String.join(", ", columns));
        }
    }

    @Override
    public T map(ResultRow row) {
        Object[] values = new Object[type.names().size()];
        for (int i = 0; i < values.length; i++) values[i] = row.get(type.names().get(i), type.types().get(i));
        return type.create(values);
    }
}
