package roboj.data;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import roboj.platform.Rows;
import roboj.platform.Services;
import roboj.platform.SqlConnection;
import roboj.signal.Signal;

/**
 * The file of a database: one connection shared by all who open it by the same name, used by one
 * thread at a time.
 */
final class DatabaseFile {
    private static final Map<String, DatabaseFile> ALL = new HashMap<>();

    static {
        // Another phone: in the simulator's reload, or in the next test.
        Services.onInstall(() -> {
            synchronized (ALL) {
                for (DatabaseFile f : ALL.values()) f.exclusively(() -> {
                    f.close();
                    return null;
                });
            }
        });
    }

    static DatabaseFile named(String name) {
        if (!name.matches("[\\w-]+")) throw new IllegalArgumentException("\"" + name + "\" is not a valid name for a database. Use letters, numbers, - and _");
        synchronized (ALL) {
            return ALL.computeIfAbsent(name, DatabaseFile::new);
        }
    }

    private final String name;
    private final ReentrantLock lock = new ReentrantLock();
    private final Signal<Integer> changes = Signal.signal(0);
    private SqlConnection connection;
    private int openings;
    private boolean inTransaction, pending;

    private DatabaseFile(String name) {
        this.name = name;
    }

    String name() {
        return name;
    }

    // ---- turns ----

    /** Runs {@code work} while no other thread uses the file, and then tells the interface if it changed. */
    <T> T exclusively(Supplier<T> work) {
        boolean tell = false;
        lock.lock();
        try {
            return work.get();
        } finally {
            if (lock.getHoldCount() == 1) {
                tell = pending;
                pending = false;
            }
            lock.unlock();
            if (tell) Services.onUi(() -> changes.update(n -> n + 1));
        }
    }

    /** The data changed: live queries must be repeated. */
    void changed() {
        pending = true;
    }

    /** Makes whoever is reading repeat itself when the data changes. */
    void follow() {
        changes.get();
    }

    // ---- connection ----

    /** Opens the file if needed. The number is different each time it is really opened. */
    int opening() {
        if (connection == null) {
            try {
                connection = Services.platform().databases().open(name);
            } catch (RuntimeException e) {
                throw new DatabaseException("Could not open the database \"" + name + "\": " + e.getMessage(), e);
            }
            openings++;
        }
        return openings;
    }

    private void close() {
        if (connection == null) return;
        connection.close();
        connection = null;
        changed();
    }

    void delete() {
        exclusively(() -> {
            if (inTransaction) throw new IllegalStateException("\"" + name + "\" cannot be deleted inside its own transaction");
            close();
            Services.platform().databases().delete(name);
            return null;
        });
    }

    // ---- statements ----

    int run(Statement s, Object... values) {
        try {
            return connection.run(s.sql(), values);
        } catch (RuntimeException e) {
            throw rejected(s, e);
        }
    }

    Rows query(Statement s, Object... values) {
        try {
            return connection.query(s.sql(), values);
        } catch (RuntimeException e) {
            throw rejected(s, e);
        }
    }

    /** Inside another one, it is part of it. */
    void transaction(Runnable work) {
        if (inTransaction) {
            work.run();
            return;
        }
        run(Statement.one("BEGIN IMMEDIATE"));
        inTransaction = true;
        boolean before = pending, done = false;
        try {
            work.run();
            run(Statement.one("COMMIT"));
            done = true;
        } finally {
            inTransaction = false;
            if (!done) {
                pending = before;
                undo();
            }
        }
    }

    private void undo() {
        try {
            connection.run("ROLLBACK", new Object[0]);
        } catch (RuntimeException e) {
            // SQLite already undid it by itself, as when the disk is full. What matters is the first error.
        }
    }

    private DatabaseException rejected(Statement s, RuntimeException e) {
        return new DatabaseException(e.getMessage() + "\n  in: " + s.sql() + "\n  SQLite " + version(), e);
    }

    private String version() {
        try {
            return String.valueOf(connection.query("SELECT sqlite_version()", new Object[0]).values().get(0)[0]);
        } catch (RuntimeException e) {
            return "of unknown version";
        }
    }
}
