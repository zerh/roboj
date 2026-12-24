package roboj.platform;

/**
 * An open database. It is used by one thread at a time. Arguments and results are {@link Long},
 * {@link Double}, {@link String}, {@code byte[]} or null, which are the types of SQLite. Whatever
 * SQLite rejects is a {@link RuntimeException} with its message.
 */
public interface SqlConnection {
    /** Runs one statement that returns no rows, and tells how many it changed. */
    int run(String sql, Object[] args);

    /** Runs one statement and returns all its rows. */
    Rows query(String sql, Object[] args);

    void close();
}
