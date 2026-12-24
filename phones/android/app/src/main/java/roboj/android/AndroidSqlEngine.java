package roboj.android;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteCursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteProgram;
import android.database.sqlite.SQLiteStatement;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import roboj.platform.FolderDisk;
import roboj.platform.Rows;
import roboj.platform.SqlConnection;
import roboj.platform.SqlEngine;

/** The SQLite of Android. */
final class AndroidSqlEngine implements SqlEngine {
    private final Context context;

    AndroidSqlEngine(Context context) {
        this.context = context;
    }

    @Override
    public SqlConnection open(String name) {
        return new Connection(context.openOrCreateDatabase(name + ".db", Context.MODE_PRIVATE, null));
    }

    @Override
    public void install(String name, byte[] file) {
        delete(name);
        File target = context.getDatabasePath(name + ".db");
        new FolderDisk(target.getParentFile()).write(target.getName(), file);
    }

    @Override
    public void delete(String name) {
        context.deleteDatabase(name + ".db");
    }

    private static final class Connection implements SqlConnection {
        private final SQLiteDatabase db;

        Connection(SQLiteDatabase db) {
            this.db = db;
        }

        private static void bind(SQLiteProgram program, Object[] args) {
            for (int i = 0; i < args.length; i++) {
                Object v = args[i];
                if (v == null) program.bindNull(i + 1);
                else if (v instanceof Long) program.bindLong(i + 1, (Long) v);
                else if (v instanceof Double) program.bindDouble(i + 1, (Double) v);
                else if (v instanceof byte[]) program.bindBlob(i + 1, (byte[]) v);
                else program.bindString(i + 1, (String) v);
            }
        }

        @Override
        public int run(String sql, Object[] args) {
            try (SQLiteStatement s = db.compileStatement(sql)) {
                bind(s, args);
                return s.executeUpdateDelete();
            }
        }

        /** {@code rawQuery} only takes text as arguments, which SQLite does not compare like numbers. */
        @Override
        public Rows query(String sql, Object[] args) {
            SQLiteDatabase.CursorFactory typed = (d, driver, table, query) -> {
                bind(query, args);
                return new SQLiteCursor(driver, table, query);
            };
            try (Cursor c = db.rawQueryWithFactory(typed, sql, null, null)) {
                List<String> columns = new ArrayList<>(Arrays.asList(c.getColumnNames()));
                List<Object[]> values = new ArrayList<>();
                while (c.moveToNext()) {
                    Object[] row = new Object[columns.size()];
                    for (int i = 0; i < row.length; i++) row[i] = value(c, i);
                    values.add(row);
                }
                return new Rows(columns, values);
            }
        }

        private static Object value(Cursor c, int i) {
            switch (c.getType(i)) {
                case Cursor.FIELD_TYPE_NULL: return null;
                case Cursor.FIELD_TYPE_INTEGER: return c.getLong(i);
                case Cursor.FIELD_TYPE_FLOAT: return c.getDouble(i);
                case Cursor.FIELD_TYPE_BLOB: return c.getBlob(i);
                default: return c.getString(i);
            }
        }

        @Override
        public void close() {
            db.close();
        }
    }
}
