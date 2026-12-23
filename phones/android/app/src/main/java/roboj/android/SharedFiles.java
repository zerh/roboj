package roboj.android;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

/** Presta archivos temporales a la cámara y al menú de compartir, solo durante esa operación. */
public final class SharedFiles extends ContentProvider {
    static File file(Context c, String name) {
        File dir = new File(c.getCacheDir(), "roboj");
        dir.mkdirs();
        return new File(dir, new File(name).getName());
    }

    static Uri uri(Context c, String name) {
        return new Uri.Builder().scheme("content").authority(c.getPackageName() + ".roboj").path(name).build();
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        return ParcelFileDescriptor.open(file(getContext(), String.valueOf(uri.getLastPathSegment())), ParcelFileDescriptor.parseMode(mode));
    }

    @Override
    public String getType(Uri uri) {
        return "image/jpeg";
    }

    @Override
    public Cursor query(Uri uri, String[] columns, String where, String[] args, String order) {
        String[] names = columns != null ? columns : new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        File f = file(getContext(), String.valueOf(uri.getLastPathSegment()));
        Object[] row = new Object[names.length];
        for (int i = 0; i < names.length; i++) {
            row[i] = OpenableColumns.DISPLAY_NAME.equals(names[i]) ? f.getName() : OpenableColumns.SIZE.equals(names[i]) ? (Object) f.length() : null;
        }
        MatrixCursor cursor = new MatrixCursor(names, 1);
        cursor.addRow(row);
        return cursor;
    }

    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String where, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String where, String[] args) { return 0; }
}
