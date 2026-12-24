package roboj.data;

import java.util.ArrayList;
import java.util.List;
import roboj.platform.Rows;
import roboj.signal.Computed;
import roboj.signal.Signal;

/** A {@link Database} on the phone: its versions, on top of the file they apply to. */
final class LocalDatabase implements Database {
    private final DatabaseFile file;
    private final List<List<Statement>> versions = new ArrayList<>();
    /** The opening of the file in which the versions were already checked. */
    private int checked = -1;

    LocalDatabase(DatabaseFile file) {
        this.file = file;
    }

    @Override
    public Database version(int number, String... sql) {
        if (checked >= 0) throw new IllegalStateException("Write the versions of \"" + file.name() + "\" right after Database.open, before using it");
        if (number != versions.size() + 1) {
            throw new IllegalArgumentException("\"" + file.name() + "\": version " + number + " is out of order. " + (versions.isEmpty() ? "The first one is 1" : "After " + versions.size() + " comes " + (versions.size() + 1)));
        }
        List<Statement> steps = new ArrayList<>();
        for (String s : sql) steps.addAll(Statement.all(s));
        versions.add(steps);
        return this;
    }

    @Override
    public int run(String sql, Object... args) {
        Statement s = Statement.one(sql);
        Object[] values = s.arguments(args);
        return file.exclusively(() -> {
            prepare();
            int changed = file.run(s, values);
            file.changed();
            return changed;
        });
    }

    @Override
    public long insert(String sql, Object... args) {
        return file.exclusively(() -> {
            run(sql, args);
            return (Long) file.query(Statement.one("SELECT last_insert_rowid()")).values().get(0)[0];
        });
    }

    @Override
    public <T> List<T> query(Class<T> type, String sql, Object... args) {
        Statement s = Statement.one(sql);
        Object[] values = s.arguments(args);
        Rows rows = file.exclusively(() -> {
            prepare();
            return file.query(s, values);
        });
        RowReader<T> reader = RowReader.of(type, rows.columns());
        List<T> out = new ArrayList<>(rows.values().size());
        for (Object[] row : rows.values()) out.add(reader.read(row));
        return out;
    }

    @Override
    public <T> T first(Class<T> type, String sql, Object... args) {
        List<T> all = query(type, sql, args);
        return all.isEmpty() ? null : all.get(0);
    }

    @Override
    public <T> Computed<List<T>> live(Class<T> type, String sql, Object... args) {
        return Signal.computed(() -> {
            file.follow();
            return query(type, sql, args);
        });
    }

    @Override
    public void transaction(Runnable work) {
        file.exclusively(() -> {
            prepare();
            file.transaction(work);
            return null;
        });
    }

    /** Brings the file up to the last version, once for each time it is opened. */
    private void prepare() {
        int opening = file.opening();
        if (checked == opening) return;
        if (!versions.isEmpty()) {
            int at = ((Long) file.query(Statement.one("PRAGMA user_version")).values().get(0)[0]).intValue();
            if (at > versions.size()) {
                throw new DatabaseException("The database \"" + file.name() + "\" is at version " + at + " and this app only knows up to " + versions.size() + ". A newer version of the app created it");
            }
            // Rebuilding a table would delete what refers to it.
            file.run(Statement.one("PRAGMA foreign_keys = OFF"));
            for (int n = at; n < versions.size(); n++) upgrade(n + 1, versions.get(n));
        }
        file.run(Statement.one("PRAGMA foreign_keys = ON"));
        checked = opening;
    }

    private void upgrade(int version, List<Statement> steps) {
        try {
            file.transaction(() -> {
                for (Statement s : steps) file.run(s);
                file.run(Statement.one("PRAGMA user_version = " + version));
            });
        } catch (DatabaseException e) {
            throw new DatabaseException("Version " + version + " of the database \"" + file.name() + "\" failed. " + e.getMessage(), e);
        }
    }
}
