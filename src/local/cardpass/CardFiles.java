package local.cardpass;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;
import java.util.List;

public final class CardFiles extends ContentProvider {
    static final String AUTHORITY = "local.cardpass.files";
    static Uri uri(String kind, String name) {
        return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(kind).appendPath(name).build();
    }

    @Override public boolean onCreate() { return true; }

    private File resolve(Uri uri) {
        List<String> path = uri.getPathSegments();
        if (path.size() == 2) {
            String name = path.get(1);
            if (path.get(0).equals("originals") && name.matches("[a-f0-9-]{36}\\.jpg")) {
                return new File(new File(getContext().getFilesDir(), "originals"), name);
            }
            if (path.get(0).equals("exports") && name.matches("CardPass-[a-f0-9-]{36}\\.zip")) {
                return new File(new File(getContext().getFilesDir(), "exports"), name);
            }
        }
        throw new IllegalArgumentException("Unknown file");
    }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        File file = resolve(uri);
        if (getType(uri).equals("application/zip") && !mode.equals("r")) {
            throw new FileNotFoundException("Export is read-only");
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode));
    }

    @Override public String getType(Uri uri) {
        return resolve(uri).getName().endsWith(".zip") ? "application/zip" : "image/jpeg";
    }

    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) {
        File file = resolve(uri);
        String[] columns = projection == null ? new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE} : projection;
        MatrixCursor cursor = new MatrixCursor(columns);
        Object[] row = new Object[columns.length];
        for (int i = 0; i < columns.length; i++) {
            if (columns[i].equals(OpenableColumns.DISPLAY_NAME)) row[i] = file.getName();
            if (columns[i].equals(OpenableColumns.SIZE)) row[i] = file.length();
        }
        cursor.addRow(row);
        return cursor;
    }

    @Override public Uri insert(Uri uri, ContentValues values) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri uri, String selection, String[] args) { throw new UnsupportedOperationException(); }
}
