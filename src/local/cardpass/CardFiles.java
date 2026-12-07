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
import java.io.IOException;
import java.io.RandomAccessFile;
import android.content.Context;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.ProxyFileDescriptorCallback;
import android.os.storage.StorageManager;
import android.system.ErrnoException;
import android.system.OsConstants;
import java.util.List;

public final class CardFiles extends ContentProvider {
    static final String AUTHORITY = "local.cardpass.files";
    static Uri uri(String kind, String name) {
        return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(kind).appendPath(name).build();
    }

    private static final Object CAMERA_IO = new Object();
    private static Handler cameraHandler;
    private static synchronized Handler cameraHandler() {
        if (cameraHandler == null) {
            HandlerThread thread = new HandlerThread("CardPass-camera-io");
            thread.start(); cameraHandler = new Handler(thread.getLooper());
        }
        return cameraHandler;
    }
    static void freeze(Context context, String name) throws IOException {
        synchronized (CAMERA_IO) {
            File marker = new File(new File(context.getFilesDir(), "captures"), name + ".frozen");
            if (!marker.exists() && !marker.createNewFile()) throw new IOException("Cannot secure camera output");
        }
    }
    @Override public boolean onCreate() { return true; }

    private File resolve(Uri uri) {
        List<String> path = uri.getPathSegments();
        if (path.size() == 2) {
            String name = path.get(1);
            if (path.get(0).equals("captures") && name.matches("[a-f0-9-]{36}\\.jpg")) {
                return new File(new File(getContext().getFilesDir(), "captures"), name);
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
        if (file.getName().endsWith(".zip") || mode.equals("r"))
            return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode));
        final File frozen = new File(file.getPath() + ".frozen");
        final File rejected = new File(file.getPath() + ".rejected");
        final RandomAccessFile storage;
        try {
            synchronized (CAMERA_IO) {
                if (frozen.exists()) throw new IOException("Capture already finished");
                storage = new RandomAccessFile(file, "rw");
                if ((ParcelFileDescriptor.parseMode(mode) & ParcelFileDescriptor.MODE_TRUNCATE) != 0) storage.setLength(0);
            }
            return getContext().getSystemService(StorageManager.class).openProxyFileDescriptor(
                ParcelFileDescriptor.parseMode(mode) & ParcelFileDescriptor.MODE_READ_WRITE,
                new ProxyFileDescriptorCallback() {
                    public long onGetSize() throws ErrnoException {
                        synchronized (CAMERA_IO) { try { return storage.length(); } catch (IOException e) { throw new ErrnoException("size", OsConstants.EIO); } }
                    }
                    public int onRead(long offset, int size, byte[] data) throws ErrnoException {
                        synchronized (CAMERA_IO) { try { storage.seek(offset); return Math.max(0, storage.read(data, 0, size)); } catch (IOException e) { throw new ErrnoException("read", OsConstants.EIO); } }
                    }
                    public int onWrite(long offset, int size, byte[] data) throws ErrnoException {
                        synchronized (CAMERA_IO) {
                            if (frozen.exists()) throw new ErrnoException("finished", OsConstants.EPERM);
                            if (offset < 0 || offset > CaptureJob.MAX_BYTES - size || file.getUsableSpace() < size + CaptureJob.RESERVE_BYTES) {
                                try { rejected.createNewFile(); } catch (IOException ignored) { }
                                throw new ErrnoException("capture budget", OsConstants.ENOSPC);
                            }
                            try { storage.seek(offset); storage.write(data, 0, size); return size; }
                            catch (IOException e) { try { rejected.createNewFile(); } catch (IOException ignored) { } throw new ErrnoException("write", OsConstants.EIO); }
                        }
                    }
                    public void onFsync() throws ErrnoException {
                        synchronized (CAMERA_IO) { try { storage.getFD().sync(); } catch (IOException e) { throw new ErrnoException("sync", OsConstants.EIO); } }
                    }
                    public void onRelease() { synchronized (CAMERA_IO) { try { storage.close(); } catch (IOException ignored) { } } }
                }, cameraHandler());
        } catch (IOException error) { throw new FileNotFoundException(error.getMessage()); }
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
