package roboj.ios;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.robovm.rt.bro.Bro;
import org.robovm.rt.bro.Struct;
import org.robovm.rt.bro.annotation.Bridge;
import org.robovm.rt.bro.annotation.Library;
import org.robovm.rt.bro.annotation.Pointer;
import org.robovm.rt.bro.ptr.BytePtr;
import org.robovm.rt.bro.ptr.VoidPtr;
import roboj.platform.FolderDisk;
import roboj.platform.Rows;
import roboj.platform.SqlConnection;
import roboj.platform.SqlEngine;

/** The SQLite of iOS, called directly: MobiVM's own connector does not tell the names of the columns. */
final class IosSqlEngine implements SqlEngine {
    private final File folder;

    IosSqlEngine(File folder) {
        this.folder = folder;
    }

    private File file(String name) {
        return new File(folder, name + ".db");
    }

    @Override
    public SqlConnection open(String name) {
        folder.mkdirs();
        VoidPtr.VoidPtrPtr db = new VoidPtr.VoidPtrPtr();
        int code = Sqlite.open(text(file(name).getPath()), db, Sqlite.READ_WRITE | Sqlite.CREATE | Sqlite.FULL_MUTEX, null);
        Connection c = new Connection(db.get());
        if (code != Sqlite.OK) {
            RuntimeException e = c.failure();
            c.close();
            throw e;
        }
        return c;
    }

    @Override
    public void install(String name, byte[] file) {
        delete(name);
        new FolderDisk(folder).write(file(name).getName(), file);
    }

    @Override
    public void delete(String name) {
        for (String suffix : new String[] {"", "-journal", "-wal", "-shm"}) new File(file(name) + suffix).delete();
    }

    private static BytePtr text(String s) {
        return BytePtr.toBytePtrZ(s, StandardCharsets.UTF_8);
    }

    private static final class Connection implements SqlConnection {
        private final VoidPtr db;

        Connection(VoidPtr db) {
            this.db = db;
        }

        RuntimeException failure() {
            return new IllegalStateException(Sqlite.message(db).toStringZ(StandardCharsets.UTF_8));
        }

        private VoidPtr prepare(String sql, Object[] args) {
            VoidPtr.VoidPtrPtr out = new VoidPtr.VoidPtrPtr();
            if (Sqlite.prepare(db, text(sql), -1, out, null) != Sqlite.OK) throw failure();
            VoidPtr statement = out.get();
            for (int i = 0; i < args.length; i++) {
                if (bind(statement, i + 1, args[i]) == Sqlite.OK) continue;
                RuntimeException e = failure();
                Sqlite.finish(statement);
                throw e;
            }
            return statement;
        }

        private static int bind(VoidPtr s, int i, Object v) {
            if (v == null) return Sqlite.bindNull(s, i);
            if (v instanceof Long) return Sqlite.bindLong(s, i, (Long) v);
            if (v instanceof Double) return Sqlite.bindDouble(s, i, (Double) v);
            byte[] data = v instanceof byte[] ? (byte[]) v : ((String) v).getBytes(StandardCharsets.UTF_8);
            // One byte more, because an empty value also needs an address.
            BytePtr copy = Struct.allocate(BytePtr.class, data.length + 1);
            copy.set(data);
            return v instanceof String ? Sqlite.bindText(s, i, copy, data.length, Sqlite.COPY_IT) : Sqlite.bindBlob(s, i, copy, data.length, Sqlite.COPY_IT);
        }

        /** True if there is another row. */
        private boolean step(VoidPtr statement) {
            int code = Sqlite.step(statement);
            if (code != Sqlite.ROW && code != Sqlite.DONE) throw failure();
            return code == Sqlite.ROW;
        }

        @Override
        public int run(String sql, Object[] args) {
            VoidPtr s = prepare(sql, args);
            try {
                while (step(s)) continue;
                return Sqlite.changes(db);
            } finally {
                Sqlite.finish(s);
            }
        }

        @Override
        public Rows query(String sql, Object[] args) {
            VoidPtr s = prepare(sql, args);
            try {
                int size = Sqlite.columns(s);
                List<String> names = new ArrayList<>();
                for (int i = 0; i < size; i++) names.add(Sqlite.name(s, i).toStringZ(StandardCharsets.UTF_8));
                List<Object[]> values = new ArrayList<>();
                while (step(s)) {
                    Object[] row = new Object[size];
                    for (int i = 0; i < size; i++) row[i] = value(s, i);
                    values.add(row);
                }
                return new Rows(names, values);
            } finally {
                Sqlite.finish(s);
            }
        }

        private static Object value(VoidPtr s, int i) {
            switch (Sqlite.type(s, i)) {
                case Sqlite.INTEGER: return Sqlite.asLong(s, i);
                case Sqlite.FLOAT: return Sqlite.asDouble(s, i);
                case Sqlite.TEXT: return new String(bytes(Sqlite.asText(s, i), s, i), StandardCharsets.UTF_8);
                case Sqlite.BLOB: return bytes(Sqlite.asBlob(s, i), s, i);
                default: return null;
            }
        }

        private static byte[] bytes(BytePtr from, VoidPtr s, int i) {
            int size = Sqlite.size(s, i);
            return from == null || size == 0 ? new byte[0] : from.toByteArray(size);
        }

        @Override
        public void close() {
            Sqlite.close(db);
        }
    }

    /** The functions of SQLite's C interface. MobiVM always links the library of the system. */
    @Library(Library.INTERNAL)
    static final class Sqlite {
        static {
            Bro.bind(Sqlite.class);
        }

        private Sqlite() {}

        static final int OK = 0, ROW = 100, DONE = 101;
        static final int READ_WRITE = 0x2, CREATE = 0x4, FULL_MUTEX = 0x10000;
        static final int INTEGER = 1, FLOAT = 2, TEXT = 3, BLOB = 4;
        /** SQLITE_TRANSIENT: SQLite makes its own copy before returning. */
        static final long COPY_IT = -1;

        @Bridge(symbol = "sqlite3_open_v2") static native int open(BytePtr path, VoidPtr.VoidPtrPtr db, int flags, VoidPtr system);
        @Bridge(symbol = "sqlite3_close_v2") static native int close(VoidPtr db);
        @Bridge(symbol = "sqlite3_errmsg") static native BytePtr message(VoidPtr db);
        @Bridge(symbol = "sqlite3_changes") static native int changes(VoidPtr db);
        @Bridge(symbol = "sqlite3_prepare_v2") static native int prepare(VoidPtr db, BytePtr sql, int size, VoidPtr.VoidPtrPtr statement, VoidPtr rest);
        @Bridge(symbol = "sqlite3_step") static native int step(VoidPtr statement);
        @Bridge(symbol = "sqlite3_finalize") static native int finish(VoidPtr statement);
        @Bridge(symbol = "sqlite3_bind_null") static native int bindNull(VoidPtr s, int i);
        @Bridge(symbol = "sqlite3_bind_int64") static native int bindLong(VoidPtr s, int i, long v);
        @Bridge(symbol = "sqlite3_bind_double") static native int bindDouble(VoidPtr s, int i, double v);
        @Bridge(symbol = "sqlite3_bind_text") static native int bindText(VoidPtr s, int i, BytePtr v, int size, @Pointer long whenDone);
        @Bridge(symbol = "sqlite3_bind_blob") static native int bindBlob(VoidPtr s, int i, BytePtr v, int size, @Pointer long whenDone);
        @Bridge(symbol = "sqlite3_column_count") static native int columns(VoidPtr s);
        @Bridge(symbol = "sqlite3_column_name") static native BytePtr name(VoidPtr s, int i);
        @Bridge(symbol = "sqlite3_column_type") static native int type(VoidPtr s, int i);
        @Bridge(symbol = "sqlite3_column_int64") static native long asLong(VoidPtr s, int i);
        @Bridge(symbol = "sqlite3_column_double") static native double asDouble(VoidPtr s, int i);
        @Bridge(symbol = "sqlite3_column_text") static native BytePtr asText(VoidPtr s, int i);
        @Bridge(symbol = "sqlite3_column_blob") static native BytePtr asBlob(VoidPtr s, int i);
        @Bridge(symbol = "sqlite3_column_bytes") static native int size(VoidPtr s, int i);
    }
}
