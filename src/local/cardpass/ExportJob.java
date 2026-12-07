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
    private static boolean cancellable;
    private static long generation;
    private static Thread worker, stoppingSave;

    private static SharedPreferences journal(Context context) {
        return context.getSharedPreferences("export-progress", Context.MODE_PRIVATE);
    }

    static boolean isBusy() { return busy; }
    static boolean canCancel() { return busy && cancellable; }
    static void cancel(MainActivity activity) {
        if (!canCancel()) return;
        ++generation;
        stoppingSave = worker;
        worker.interrupt();
        worker = null;
        busy = false;
        cancellable = false;
        outcome = "Save canceled. The destination may contain an incomplete ZIP; check it before retrying. Your batch is intact.";
        journal(activity).edit().putBoolean("pending", false).putString("outcome", outcome).commit();
        sync(activity);
    }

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
        if (!preparing && stoppingSave != null) {
            outcome = "The previous save is still stopping. Use Share ZIP, or force-stop and reopen CardPass before saving again. Your batch is intact.";
            sync(activity); return;
        }
        final long token = ++generation;
        busy = true;
        cancellable = !preparing;
        outcome = null;
        workingMessage = preparing ? "Preparing ZIP…" : "Saving ZIP… You can cancel if the destination stops responding.";
        Context app = activity.getApplicationContext();
        SharedPreferences prefs = journal(app);
        if (!prefs.edit().putBoolean("pending", true).remove("outcome").commit()) {
            busy = false; cancellable = false; outcome = "Cannot save export progress. Your batch is intact."; sync(activity); return;
        }
        attach(activity);
        worker = new Thread(() -> {
            String result = null;
            String error = null;
            try { result = task.call(); }
            catch (Exception | OutOfMemoryError failure) {
                error = (preparing ? "Export failed. " : "Could not save the ZIP. ")
                        + "Your batch is still available. "
                        + (failure.getMessage() == null ? "Try again." : failure.getMessage());
            }
            final String completed = result;
            final String failed = error;
            final Thread finishedWorker = Thread.currentThread();
            MAIN.post(() -> {
                if (stoppingSave == finishedWorker) stoppingSave = null;
                if (token != generation) return; // A canceled transfer cannot overwrite newer state or report success.
                worker = null; busy = false; cancellable = false;
                String notification = failed != null ? failed : (preparing ? null : "ZIP saved.");
                SharedPreferences.Editor finished = prefs.edit().putBoolean("pending", false);
                if (notification == null) finished.remove("outcome"); else finished.putString("outcome", notification);
                finished.commit();
                if (failed == null && preparing) { preparedArchive = completed; savePrepared = save; }
                else outcome = notification;
                MainActivity current = screen.get();
                if (current != null && !current.isDestroyed()) sync(current);
            });
        }, "CardPass-export");
        worker.start();
    }
}
