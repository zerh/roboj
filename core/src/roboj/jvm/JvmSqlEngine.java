package roboj.jvm;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import roboj.platform.Rows;
import roboj.platform.SqlConnection;
import roboj.platform.SqlEngine;

/** SQLite on a computer, for the simulator and the tests. Java does not bring it: see {@link SqliteLibrary}. */
public final class JvmSqlEngine implements SqlEngine {
    private final Path folder;

    /** With null, the databases live in memory. */
    public JvmSqlEngine(Path folder) {
        this.folder = folder;
    }

    private Path file(String name) {
        return folder.resolve(name + ".db");
    }

    @Override
    public SqlConnection open(String name) {
        try {
            if (folder != null) Files.createDirectories(folder);
            Driver driver = SqliteLibrary.driver();
            return new JdbcConnection(driver.connect("jdbc:sqlite:" + (folder == null ? ":memory:" : file(name)), new Properties()));
        } catch (IOException e) {
            throw new UncheckedIOException(e.getMessage(), e);
        } catch (SQLException e) {
            throw failure(e);
        }
    }

    @Override
    public void delete(String name) {
        if (folder == null) return;
        try {
            for (String suffix : List.of("", "-journal", "-wal", "-shm")) Files.deleteIfExists(Path.of(file(name) + suffix));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static RuntimeException failure(SQLException e) {
        return new IllegalStateException(e.getMessage(), e);
    }

    private record JdbcConnection(Connection connection) implements SqlConnection {
        private PreparedStatement prepare(String sql, Object[] args) throws SQLException {
            PreparedStatement s = connection.prepareStatement(sql);
            for (int i = 0; i < args.length; i++) s.setObject(i + 1, args[i]);
            return s;
        }

        @Override
        public int run(String sql, Object[] args) {
            try (PreparedStatement s = prepare(sql, args)) {
                return s.executeUpdate();
            } catch (SQLException e) {
                throw failure(e);
            }
        }

        @Override
        public Rows query(String sql, Object[] args) {
            try (PreparedStatement s = prepare(sql, args); ResultSet r = s.executeQuery()) {
                ResultSetMetaData about = r.getMetaData();
                List<String> columns = new ArrayList<>();
                for (int i = 1; i <= about.getColumnCount(); i++) columns.add(about.getColumnLabel(i));
                List<Object[]> values = new ArrayList<>();
                while (r.next()) {
                    Object[] row = new Object[columns.size()];
                    for (int i = 0; i < row.length; i++) {
                        Object v = r.getObject(i + 1);
                        row[i] = v instanceof Integer n ? (Object) n.longValue() : v;
                    }
                    values.add(row);
                }
                return new Rows(columns, values);
            } catch (SQLException e) {
                throw failure(e);
            }
        }

        @Override
        public void close() {
            try {
                connection.close();
            } catch (SQLException e) {
                throw failure(e);
            }
        }
    }
}
