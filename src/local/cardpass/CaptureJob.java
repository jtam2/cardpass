package local.cardpass;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.AtomicFile;
import java.io.*;
import java.lang.ref.WeakReference;
import org.json.JSONObject;

/** Bounded background finalization. Only validated, complete files enter originals. */
final class CaptureJob {
    static final long MAX_BYTES = 64_000_000L;
    static final long RESERVE_BYTES = 32_000_000L;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static WeakReference<MainActivity> screen = new WeakReference<>(null);
    private static boolean busy;
    private static String lastError;

    static boolean isBusy() { return busy; }
    static void attach(MainActivity activity) {
        screen = new WeakReference<>(activity);
        if (busy) activity.captureFinishing();
        else if (lastError != null) { String message = lastError; lastError = null; activity.captureJobFinished(message); }
    }
    static void detach(MainActivity activity) { if (screen.get() == activity) screen.clear(); }

    static void start(MainActivity activity, String checkpoint) {
        if (busy) { activity.captureFinishing(); return; }
        busy = true;
        screen = new WeakReference<>(activity);
        Context app = activity.getApplicationContext();
        activity.captureFinishing();
        new Thread(() -> {
            String failure = null;
            AtomicFile pending = new AtomicFile(new File(app.getFilesDir(), "capture.json"));
            try {
                JSONObject capture = new JSONObject(checkpoint);
                prepareOriginal(app, capture.getString("file"), app.getFilesDir().getUsableSpace());
                capture.put("complete", true).remove("finalizing");
                MainActivity.write(pending, capture.toString());
            } catch (Exception | OutOfMemoryError error) {
                pending.delete();
                failure = "Could not save the photo. No position changed. "
                        + (error.getMessage() == null ? "Try again." : error.getMessage());
            }
            final String outcome = failure;
            MAIN.post(() -> {
                busy = false;
                MainActivity current = screen.get();
                if (current != null && !current.isDestroyed()) current.captureJobFinished(outcome);
                else lastError = outcome;
            });
        }, "CardPass-photo").start();
    }

    static File prepareOriginal(Context app, String name, long availableBytes) throws IOException {
        if (!name.matches("[a-f0-9-]{36}\\.jpg")) throw new IOException("Invalid photo name");
        File staging = new File(app.getFilesDir(), "captures");
        File originals = new File(app.getFilesDir(), "originals");
        if (!originals.isDirectory() && !originals.mkdirs()) throw new IOException("Cannot open photo storage");
        File source = new File(staging, name);
        File original = new File(originals, name);
        // A process may stop after atomic publication but before journaling completion.
        if (original.exists()) { validate(original); return original; }
        if (new File(staging, name + ".rejected").exists()) throw new IOException("Camera output exceeded its size or storage budget. Try a smaller photo.");
        long size = source.length();
        if (size <= 0 || size > MAX_BYTES) throw new IOException("Photo must be readable and no larger than 64 MB.");
        if (availableBytes < size + RESERVE_BYTES) throw new IOException("Not enough free storage. Free some space and retry.");
        File temporary = new File(staging, name + ".accepting");
        try {
            try (FileInputStream input = new FileInputStream(source); FileOutputStream output = new FileOutputStream(temporary)) {
                byte[] buffer = new byte[65536];
                long copied = 0;
                int count;
                while ((count = input.read(buffer)) != -1) {
                    copied += count;
                    if (copied > MAX_BYTES || copied > size) throw new IOException("Camera output changed during finalization.");
                    if (temporary.getUsableSpace() < count + RESERVE_BYTES) throw new IOException("Not enough free storage. Free some space and retry.");
                    output.write(buffer, 0, count);
                }
                if (copied != size) throw new IOException("Camera output was incomplete.");
                output.getFD().sync();
            }
            validate(temporary);
            if (!temporary.renameTo(original)) throw new IOException("Could not finish saving the photo.");
            return original;
        } finally {
            // This is an unpublished work file, never an original or camera capture.
            if (temporary.exists()) temporary.delete();
        }
    }

    private static void validate(File file) throws IOException {
        if (file.length() <= 0 || file.length() > MAX_BYTES) throw new IOException("Photo exceeds the 64 MB capture limit.");
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new IOException("Camera returned no readable photo.");
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (bounds.outWidth / options.inSampleSize > 1024 || bounds.outHeight / options.inSampleSize > 1024) options.inSampleSize *= 2;
        Bitmap check = BitmapFactory.decodeFile(file.getPath(), options);
        if (check == null) throw new IOException("Camera returned no readable photo.");
        check.recycle();
    }
}
