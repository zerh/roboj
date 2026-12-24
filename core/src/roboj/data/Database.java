package roboj.data;

import java.util.List;
import roboj.signal.Computed;

/**
 * A database in the app, with the SQLite that the phone already has. You write the SQL, and the
 * rows arrive as your records.
 *
 * <pre>
 * static final Database db = Database.open("shop")
 *     .version(1, "CREATE TABLE product (id INTEGER PRIMARY KEY, name TEXT, stock INTEGER)");
 *
 * db.run("UPDATE product SET stock = ? WHERE id = ?", 5, 1);
 * List&lt;Product&gt; low = db.query(Product.class, "SELECT * FROM product WHERE stock &lt; ?", 5);
 * </pre>
 *
 * It can be used from any thread. Arguments can be text, numbers, {@code boolean}, {@code byte[]},
 * dates of {@code java.time}, enums or null.
 */
public interface Database {
    /** The database with that name. It is not opened, or created, until it is first used. */
    static Database open(String name) {
        return new LocalDatabase(DatabaseFile.named(name));
    }

    /** Deletes a whole database. Nothing happens if it does not exist. */
    static void delete(String name) {
        DatabaseFile.named(name).delete();
    }

    /**
     * What to run to go from the previous version to this one. The first is 1 and none can be
     * skipped. Each phone runs only those it is missing, and each one runs whole or not at all.
     * Do not change one that is already published: add another.
     */
    Database version(int number, String... sql);

    /** Runs a statement and tells how many rows it changed. */
    int run(String sql, Object... args);

    /** Runs an {@code INSERT} and returns the id of the new row. */
    long insert(String sql, Object... args);

    /**
     * Returns the rows as records, matching each component with the column of the same name:
     * {@code unitPrice} also matches {@code unit_price}. For one column, ask for its type:
     * {@code query(String.class, "SELECT name FROM product")}.
     */
    default <T> List<T> query(Class<T> type, String sql, Object... args) {
        return query(RowMapper.to(type), sql, args);
    }

    /** Returns what {@code mapper} makes of each row. For classes that are not records, or to decide it yourself. */
    <T> List<T> query(RowMapper<T> mapper, String sql, Object... args);

    /** The first row, or null if there is none. */
    default <T> T first(Class<T> type, String sql, Object... args) {
        return first(RowMapper.to(type), sql, args);
    }

    default <T> T first(RowMapper<T> mapper, String sql, Object... args) {
        List<T> all = query(mapper, sql, args);
        return all.isEmpty() ? null : all.get(0);
    }

    /**
     * A query that repeats itself when this app changes the database. If an argument is a signal,
     * also when the signal changes.
     */
    default <T> Computed<List<T>> live(Class<T> type, String sql, Object... args) {
        return live(RowMapper.to(type), sql, args);
    }

    <T> Computed<List<T>> live(RowMapper<T> mapper, String sql, Object... args);

    /** Runs everything or, if something fails, leaves the database as it was. */
    void transaction(Runnable work);
}
