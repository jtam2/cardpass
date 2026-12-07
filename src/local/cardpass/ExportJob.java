package local.cardpass;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import java.lang.ref.WeakReference;
import java.util.concurrent.Callable;

/** Process-owned transfer state survives activity recreation; originals never depend on its lifetime. */
final class ExportJob {
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static WeakReference<MainActivity> screen = new WeakReference<>(null);
    private static boolean busy;
    private static String workingMessage;
    private static String preparedArchive;
    private static boolean savePrepared;
    private static String outcome;

    private static SharedPreferences journal(Context context) {
        return context.getSharedPreferences("export-progress", Context.MODE_PRIVATE);
    }

    static boolean isBusy() { return busy; }

    static void attach(MainActivity activity) {
        screen = new WeakReference<>(activity);
        sync(activity);
    }

    static void detach(MainActivity activity) {
        if (screen.get() == activity) screen.clear();
    }

    private static void sync(MainActivity activity) {
        SharedPreferences prefs = journal(activity);
        if (!busy && outcome == null && preparedArchive == null) {
            outcome = prefs.getString("outcome", null);
            if (outcome == null && prefs.getBoolean("pending", false)) {
                outcome = "Previous export was interrupted. Your batch is intact; export again.";
                prefs.edit().putBoolean("pending", false).putString("outcome", outcome).apply();
            }
        }
        if (!activity.applyExportState(busy, busy ? workingMessage : outcome)) return;
        if (!busy && outcome != null) {
            outcome = null;
            prefs.edit().remove("outcome").apply();
        }
        if (!busy && preparedArchive != null) {
            String name = preparedArchive;
            preparedArchive = null;
            activity.offerExport(name, savePrepared);
        }
    }

    static void start(MainActivity activity, Callable<String> task, boolean preparing, boolean save) {
        if (busy) { sync(activity); return; }
        busy = true;
        outcome = null;
        workingMessage = preparing ? "Preparing ZIP…" : "Saving ZIP… Keep CardPass open until saving finishes.";
        Context app = activity.getApplicationContext();
        attach(activity);
        new Thread(() -> {
            String result = null;
            String error = null;
            SharedPreferences prefs = journal(app);
            try {
                if (!prefs.edit().putBoolean("pending", true).remove("outcome").commit()) {
                    throw new java.io.IOException("Cannot save export progress.");
                }
                result = task.call();
            } catch (Exception | OutOfMemoryError failure) {
                error = (preparing ? "Export failed. " : "Could not save the ZIP. ")
                        + "Your batch is still available. "
                        + (failure.getMessage() == null ? "Try again." : failure.getMessage());
            }
            final String completed = result;
            final String failed = error;
            String notification = error != null ? error : (preparing ? null : "ZIP saved.");
            SharedPreferences.Editor finished = prefs.edit().putBoolean("pending", false);
            if (notification == null) finished.remove("outcome");
            else finished.putString("outcome", notification);
            finished.commit();
            MAIN.post(() -> {
                busy = false;
                if (failed == null && preparing) {
                    preparedArchive = completed;
                    savePrepared = save;
                } else outcome = failed == null ? "ZIP saved." : failed;
                MainActivity current = screen.get();
                if (current != null && !current.isDestroyed()) sync(current);
            });
        }, "CardPass-export").start();
    }
}
