package roboj.platform;

import java.util.List;

/** Result of a query: the names of the columns and, for each row, its values in that order. */
public record Rows(List<String> columns, List<Object[]> values) {}
