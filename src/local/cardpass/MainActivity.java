package local.cardpass;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Insets;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.AtomicFile;
import android.util.Base64;
import android.view.WindowInsets;
import android.view.View;
import android.view.WindowInsetsController;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.json.JSONArray;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private static final int CAMERA = 1;
    private static final int SAVE = 2;
    private static final String PAGE = "file:///android_asset/index.html";
    private static final int JPEG_MIN_WIDTH = 750;
    private static final long JPEG_LIMIT = 15_000_000;
    private WebView web;
    private boolean ready;
    private AtomicFile batchState;
    private AtomicFile pendingCapture;
    private String saving;
    private CameraPass cameraPass;
    private JSONObject passTarget;
    private String permissionTarget;
    private boolean cameraStopping;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xfff4f6fb);
        getWindow().setNavigationBarColor(0xfff4f6fb);
        batchState = new AtomicFile(new File(getFilesDir(), "batches.json"));
        pendingCapture = new AtomicFile(new File(getFilesDir(), "capture.json"));
        saving = state == null ? null : state.getString("saving");
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setAllowFileAccess(false);
        web.getSettings().setAllowContentAccess(false);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) { return true; }
            @Override public void onPageFinished(WebView view, String url) {
                if (PAGE.equals(url)) {
                    ready = true;
                    ExportJob.attach(MainActivity.this);
                    CaptureJob.attach(MainActivity.this);
                    restoreCapture();
                }
            }
        });
        web.addJavascriptInterface(new Bridge(), "CardPassNative");
        if (Build.VERSION.SDK_INT >= 35) {
            getWindow().setDecorFitsSystemWindows(false);
            FrameLayout content = new FrameLayout(this);
            content.setBackgroundColor(0xfff4f6fb);
            content.addView(web, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            content.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets safe = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return WindowInsets.CONSUMED;
            });
            setContentView(content);
            content.requestApplyInsets();
        } else {
            setContentView(web);
        }
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().getInsetsController().setSystemBarsAppearance(
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
        web.loadUrl(PAGE);
    }

    @Override protected void onPause() {
        super.onPause();
        if (cameraPass != null) closeCameraPass();
    }

    @Override public void onBackPressed() {
        if (cameraPass != null) {
            if (cameraPass.isBusy()) { message("Wait for this photo to save, then tap Done."); return; }
            closeCameraPass();
        } else super.onBackPressed();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putString("saving", saving);
    }

    @Override protected void onDestroy() {
        ready = false;
        if (cameraPass != null) { cameraPass.shutdown(); cameraPass = null; }
        ExportJob.detach(this);
        CaptureJob.detach(this);
        super.onDestroy();
    }

    boolean applyExportState(boolean busy, String text) {
        if (!ready || isDestroyed()) return false;
        web.evaluateJavascript(busy ? "window.exportBusy(" + ExportJob.canCancel() + ")" : "window.exportIdle()", null);
        if (text != null) message(text);
        return true;
    }

    private File directory(String name) throws IOException {
        File dir = new File(getFilesDir(), name);
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Cannot open " + name);
        return dir;
    }

    private File original(String name) throws IOException {
        if (!name.matches("[a-f0-9-]{36}\\.jpg")) throw new IOException("Invalid capture file");
        return new File(directory("originals"), name);
    }

    private File captureFile(String name) throws IOException {
        if (!name.matches("[a-f0-9-]{36}\\.jpg")) throw new IOException("Invalid capture file");
        return new File(directory("captures"), name);
    }

    static void write(AtomicFile file, String value) throws IOException {
        FileOutputStream stream = file.startWrite();
        try {
            stream.write(value.getBytes(StandardCharsets.UTF_8));
            stream.flush();
            stream.getFD().sync();
            file.finishWrite(stream);
        } catch (IOException error) {
            file.failWrite(stream);
            throw error;
        }
    }

    private String read(AtomicFile file) throws IOException {
        return new String(file.readFully(), StandardCharsets.UTF_8);
    }

    private void message(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
        if (ready) web.evaluateJavascript("window.nativeMessage(" + JSONObject.quote(text) + ")", null);
    }

    public final class Bridge {
        @JavascriptInterface public String load() {
            if (!batchState.getBaseFile().exists()) return "";
            try { return read(batchState); }
            catch (IOException error) { return "null"; }
        }

        @JavascriptInterface public boolean save(String value) {
            try { write(batchState, value); return true; }
            catch (IOException error) { runOnUiThread(() -> { if (cameraPass != null) closeCameraPass(); }); return false; }
        }

        @JavascriptInterface public String thumbnail(String name) {
            Bitmap bitmap = null;
            try {
                bitmap = decode(original(name), 260, 1024, 1);
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                if (bitmap.compress(Bitmap.CompressFormat.JPEG, 75, bytes)) {
                    return "data:image/jpeg;base64," + Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP);
                }
            } catch (Exception | OutOfMemoryError error) {
                return "";
            } finally {
                if (bitmap != null) bitmap.recycle();
            }
            return "";
        }

        @JavascriptInterface public void capture(String target) {
            runOnUiThread(() -> startCapture(target));
        }

        @JavascriptInterface public void cancelCapture() {
            runOnUiThread(() -> {
                try {
                    if (CaptureJob.isBusy()) { captureFinishing(); return; }
                    if (pendingCapture.getBaseFile().exists()) {
                        JSONObject pending = new JSONObject(read(pendingCapture));
                        if (pending.optBoolean("complete")) { deliverCapture(); return; }
                        revokeUriPermission(CardFiles.uri("captures", pending.getString("file")),
                                Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                        pendingCapture.delete();
                    }
                    web.evaluateJavascript("window.captureIdle()", null);
                    message("Pending capture canceled. No position changed.");
                } catch (Exception error) { message("Could not cancel the pending capture. Try again."); }
            });
        }

        @JavascriptInterface public void acknowledge(String name) {
            runOnUiThread(() -> {
                try {
                    if (name.equals(new JSONObject(read(pendingCapture)).getString("file"))) pendingCapture.delete();
                } catch (Exception ignored) { }
                web.evaluateJavascript("window.captureIdle()", null);
                if (cameraPass != null) cameraPass.saved(passCount());
            });
        }

        @JavascriptInterface public void cancelExport() { runOnUiThread(() -> ExportJob.cancel(MainActivity.this)); }

        @JavascriptInterface public void export(String pairs, boolean save) {
            runOnUiThread(() -> startExport(pairs, save));
        }
    }

    private void startCapture(String target) {
        if (cameraPass != null) return;
        if (cameraStopping) { web.evaluateJavascript("window.captureIdle()", null); message("Camera is closing. Try again in a moment."); return; }
        if (ExportJob.isBusy()) { ExportJob.attach(this); return; }
        try {
            if (checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                permissionTarget = target; requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 9); return;
            }
            if (new JSONObject(target).optBoolean("continuous")) { startCameraPass(target); return; }
            if (pendingCapture.getBaseFile().exists()) {
                JSONObject pending = new JSONObject(read(pendingCapture));
                restoreCapture();
                return;
            }
            android.content.SharedPreferences sequence = getSharedPreferences("camera-sequence", MODE_PRIVATE);
            int previous = sequence.getInt("last", 999);
            int request = previous >= 65534 ? 1000 : previous + 1;
            if (!sequence.edit().putInt("last", request).commit()) throw new IOException("Cannot save camera request");
            String name = UUID.randomUUID() + ".jpg";
            File file = captureFile(name);
            if (!file.createNewFile()) throw new IOException("Cannot reserve camera file");
            JSONObject pending = new JSONObject(target).put("file", name).put("request", request);
            write(pendingCapture, pending.toString());
            Uri uri = CardFiles.uri("captures", name);
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            intent.putExtra(MediaStore.EXTRA_OUTPUT, uri);
            intent.setClipData(ClipData.newRawUri("Card photo", uri));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            startActivityForResult(intent, request);
        } catch (Exception error) {
            pendingCapture.delete();
            message("Could not open the camera. No position changed.");
            web.evaluateJavascript("window.captureIdle()", null);
        }
    }

    private void startCameraPass(String target) throws Exception {
        if (cameraPass != null) return;
        if (cameraStopping) { web.evaluateJavascript("window.captureIdle()", null); message("Camera is closing. Try again in a moment."); return; }
        if (pendingCapture.getBaseFile().exists()) { restoreCapture(); return; }
        JSONObject requested = new JSONObject(target);
        if (!requested.optString("side").matches("front|back")) throw new IOException("Invalid capture side");
        if (checkSelfPermission(android.Manifest.permission.CAMERA) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            permissionTarget = target;
            requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 9);
            return;
        }
        passTarget = requested;
        int count = passCount();
        if (count < 0) throw new IOException("Batch unavailable");
        cameraPass = new CameraPass(this, requested.getString("side"), count);
        web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        addContentView(cameraPass, new android.view.ViewGroup.LayoutParams(-1, -1));
        cameraPass.requestApplyInsets();
        if (Build.VERSION.SDK_INT >= 30) getWindow().getInsetsController().setSystemBarsAppearance(WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        getWindow().setStatusBarColor(0xff101725);
        getWindow().setNavigationBarColor(0xfff4f6fb);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        web.evaluateJavascript("window.captureIdle()", null);
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request != 9) return;
        String target = permissionTarget; permissionTarget = null;
        if (results.length > 0 && results[0] == android.content.pm.PackageManager.PERMISSION_GRANTED && target != null) {
            try { startCapture(target); } catch (Exception error) { message("Could not open camera. Try again."); web.evaluateJavascript("window.captureIdle()", null); }
        } else { message("Camera permission is needed for a continuous pass. Allow Camera in Android app settings, then retry."); web.evaluateJavascript("window.captureIdle()", null); }
    }

    private int passCount() {
        try {
            if (passTarget == null) return -1;
            JSONArray batches = new JSONObject(read(batchState)).getJSONArray("batches");
            for (int i=0; i<batches.length(); i++) {
                JSONObject batch = batches.getJSONObject(i);
                if (batch.getString("id").equals(passTarget.getString("batch"))) return batch.getJSONArray(passTarget.getString("side")).length();
            }
        } catch (Exception ignored) { }
        return -1;
    }

    void takePassPhoto() {
        if (cameraPass == null || cameraPass.isBusy() || CaptureJob.isBusy() || pendingCapture.getBaseFile().exists()) return;
        try {
            int index = passCount(); if (index < 0) throw new IOException("Batch unavailable");
            String name = UUID.randomUUID() + ".jpg";
            JSONObject pending = new JSONObject().put("batch",passTarget.getString("batch")).put("side",passTarget.getString("side"))
                    .put("index",index).put("operation","insert").put("file",name).put("embedded",true);
            write(pendingCapture,pending.toString());
            cameraPass.capture(name);
        } catch (Exception error) { message("Could not start photo. No position changed."); }
    }

    void passPhotoReady(String name) {
        if (isDestroyed()) return; // The durable checkpoint is recovered by the replacement Activity.
        try {
            if (!pendingCapture.getBaseFile().exists()) return;
            JSONObject pending = new JSONObject(read(pendingCapture));
            if (!pending.optBoolean("embedded") || !name.equals(pending.getString("file")) || pending.optBoolean("complete") || pending.optBoolean("finalizing")) return;
            CardFiles.freeze(this,name);
            write(pendingCapture,pending.put("finalizing",true).toString());
            CaptureJob.start(this,pending.toString());
        } catch (Exception error) { passPhotoFailed(name,"Could not save photo. No position changed."); }
    }

    void passPhotoFailed(String name, String error) {
        try {
            if (pendingCapture.getBaseFile().exists()) {
                JSONObject pending = new JSONObject(read(pendingCapture));
                if (name != null && name.equals(pending.optString("file")) && !pending.optBoolean("finalizing") && !pending.optBoolean("complete")) pendingCapture.delete();
            }
        } catch (Exception ignored) { }
        if (cameraPass != null) cameraPass.failure(error);
        if (ready) web.evaluateJavascript("window.captureIdle()",null);
        message(error);
    }

    void closeCameraPass() {
        if (cameraPass == null) return;
        CameraPass closing = cameraPass; cameraPass = null; passTarget = null; cameraStopping = true;
        ((android.view.ViewGroup)closing.getParent()).removeView(closing);
        closing.shutdown();
        web.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(0xfff4f6fb); getWindow().setNavigationBarColor(0xfff4f6fb);
        if (Build.VERSION.SDK_INT >= 30) getWindow().getInsetsController().setSystemBarsAppearance(
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        else getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if (ready) web.evaluateJavascript("window.captureIdle()",null);
    }

    void passCameraStopped() {
        cameraStopping = false;
        if (!isDestroyed()) restoreCapture();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == CAMERA || request >= 1000) {
            if (!pendingCapture.getBaseFile().exists()) return;
            try {
                JSONObject pending = new JSONObject(read(pendingCapture));
                if (pending.optInt("request", CAMERA) != request) return;
                if (pending.optBoolean("complete")) { deliverCapture(); return; }
                if (pending.optBoolean("finalizing")) { restoreCapture(); return; }
                String name = pending.getString("file");
                revokeUriPermission(CardFiles.uri("captures", name), Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                if (result == RESULT_OK) {
                    CardFiles.freeze(this, name);
                    write(pendingCapture, pending.put("finalizing", true).toString());
                    CaptureJob.start(this, pending.toString());
                    return;
                }
                message("Capture canceled. No position changed.");
            } catch (Exception error) {
                message("Could not finish the capture. No position changed.");
            }
            pendingCapture.delete();
            web.evaluateJavascript("window.captureIdle()", null);
        }
        if (request == SAVE) {
            String name = saving;
            saving = null;
            if (result == RESULT_OK && data != null && data.getData() != null && name != null) {
                if (!validSaveDestination(data)) {
                    message("Could not save the ZIP: Android returned an unsupported or unauthorized destination. Your batch is intact.");
                    return;
                }
                saveExport(name, data.getData());
            }
        }
    }

    private boolean validSaveDestination(Intent result) {
        Uri uri = result.getData();
        if (!"content".equals(uri.getScheme())
                || (result.getFlags() & Intent.FLAG_GRANT_WRITE_URI_PERMISSION) == 0
                || !android.provider.DocumentsContract.isDocumentUri(this, uri)) return false;
        android.content.pm.ProviderInfo provider = getPackageManager().resolveContentProvider(uri.getAuthority(), 0);
        return provider != null && provider.applicationInfo.uid != android.os.Process.myUid()
                && checkUriPermission(uri, android.os.Process.myPid(), android.os.Process.myUid(),
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private void saveExport(String name, Uri destinationUri) {
        final File sourceFile = new File(new File(getFilesDir(), "exports"), name);
        final android.content.ContentResolver resolver = getApplicationContext().getContentResolver();
        ExportJob.start(this, () -> {
            try (FileInputStream source = new FileInputStream(sourceFile);
                 OutputStream destination = resolver.openOutputStream(destinationUri, "wt")) {
                if (destination == null) throw new IOException("Destination unavailable");
                byte[] buffer = new byte[65536];
                int count;
                while ((count = source.read(buffer)) != -1) {
                    if (Thread.currentThread().isInterrupted()) throw new IOException("Save canceled.");
                    destination.write(buffer, 0, count);
                }
                if (Thread.currentThread().isInterrupted()) throw new IOException("Save canceled.");
                destination.flush();
            }
            return "saved";
        }, false, false);
    }

    void captureFinishing() {
        if (ready) web.evaluateJavascript("window.captureFinishing()", null);
    }

    void captureJobFinished(String error) {
        if (error != null) {
            if (cameraPass != null) cameraPass.failure(error);
            if (ready) web.evaluateJavascript("window.captureIdle()", null);
            message(error);
        } else restoreCapture();
    }

    private void restoreCapture() {
        if (!ready || !pendingCapture.getBaseFile().exists()) return;
        try {
            JSONObject pending = new JSONObject(read(pendingCapture));
            if (pending.optBoolean("complete")) deliverCapture();
            else if (pending.optBoolean("finalizing")) CaptureJob.start(this, pending.toString());
            else if (pending.optBoolean("embedded") && cameraPass == null && !cameraStopping) {
                File file = captureFile(pending.getString("file"));
                if (file.length() > 0) passPhotoReady(pending.getString("file"));
                else { pendingCapture.delete(); web.evaluateJavascript("window.captureIdle()", null); message("Capture was interrupted before saving. Previous photos are intact."); }
            } else web.evaluateJavascript("window.capturePending()", null);
        } catch (Exception error) { message("Could not recover the pending capture. Original files are retained."); }
    }

    private void deliverCapture() {
        if (!ready || !pendingCapture.getBaseFile().exists()) return;
        try {
            JSONObject pending = new JSONObject(read(pendingCapture));
            if (pending.optBoolean("complete")) {
                web.evaluateJavascript("window.receiveCapture(" + JSONObject.quote(pending.toString()) + ")", null);
            }
        } catch (Exception error) {
            message("Could not recover the last capture. Original files are retained.");
        }
    }

    private static BitmapFactory.Options bounds(File file) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), options);
        return options;
    }

    private static Bitmap decode(File file, int desiredWidth, int maxSide, int minWidth) throws IOException {
        BitmapFactory.Options options = bounds(file);
        if (options.outWidth < 1 || options.outHeight < 1) throw new IOException("Unreadable image");
        int orientation = new ExifInterface(file.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
        int width = orientation >= 5 && orientation <= 8 ? options.outHeight : options.outWidth;
        int longest = Math.max(options.outWidth, options.outHeight);
        options.inSampleSize = 1;
        while (width / options.inSampleSize / 2 >= minWidth
                && (longest / options.inSampleSize > maxSide || width / options.inSampleSize / 2 >= desiredWidth)) {
            options.inSampleSize *= 2;
        }
        options.inJustDecodeBounds = false;
        Bitmap bitmap = BitmapFactory.decodeFile(file.getPath(), options);
        if (bitmap == null) throw new IOException("Unreadable image");
        Matrix matrix = new Matrix();
        switch (orientation) {
            case 2: matrix.setScale(-1, 1); break;
            case 3: matrix.setRotate(180); break;
            case 4: matrix.setScale(1, -1); break;
            case 5: matrix.setRotate(90); matrix.postScale(-1, 1); break;
            case 6: matrix.setRotate(90); break;
            case 7: matrix.setRotate(270); matrix.postScale(-1, 1); break;
            case 8: matrix.setRotate(270); break;
            default: return bitmap;
        }
        Bitmap oriented = Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
        if (oriented != bitmap) bitmap.recycle();
        return oriented;
    }

    private void startExport(String pairs, boolean save) {
        if (saving != null) { web.evaluateJavascript("window.exportIdle()", null); message("Finish or cancel the Android save destination before starting another export."); return; }
        if (ExportJob.isBusy()) { ExportJob.attach(this); return; }
        ExportJob.start(this, () -> {
            File archive = new File(directory("exports"), "CardPass-" + UUID.randomUUID() + ".zip");
            try {
                try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(archive))) {
                    JSONArray items = new JSONArray(pairs);
                    if (items.length() == 0) throw new IOException("Empty batch");
                    for (int i = 0; i < items.length(); i++) {
                        JSONObject item = items.getJSONObject(i);
                        String id = item.getString("id");
                        if (!id.matches("[a-f0-9-]{36}")) throw new IOException("Invalid card ID");
                        for (String side : new String[]{"front", "back"}) {
                            try { addJpeg(zip, original(item.getString(side)), id + "_" + side + ".jpg"); }
                            catch (IOException error) { throw new IOException("Card " + (i + 1) + " " + side + ": " + error.getMessage(), error); }
                        }
                    }
                }
                return archive.getName();
            } catch (Exception | OutOfMemoryError error) {
                archive.delete();
                throw error;
            }
        }, true, save);
    }

    private static void addJpeg(ZipOutputStream zip, File source, String entry) throws IOException {
        Bitmap bitmap = decode(source, 1600, 4096, JPEG_MIN_WIDTH);
        try {
            if (bitmap.getWidth() < JPEG_MIN_WIDTH) throw new IOException("Image requires at least 750 pixels of width. Retake the photo.");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            for (int quality : new int[]{95, 90, 85, 80}) {
                bytes.reset();
                if (bitmap.compress(Bitmap.CompressFormat.JPEG, quality, bytes) && bytes.size() <= JPEG_LIMIT) {
                    zip.putNextEntry(new ZipEntry(entry));
                    bytes.writeTo(zip);
                    zip.closeEntry();
                    return;
                }
            }
            throw new IOException("Could not encode JPEG within 15 MB.");
        } finally {
            bitmap.recycle();
        }
    }

    void offerExport(String name, boolean save) {
        web.evaluateJavascript("window.exportIdle()", null);
        try {
            if (save) {
                saving = name;
                Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/zip");
                intent.addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE, name);
                startActivityForResult(intent, SAVE);
                return;
            }
            Uri uri = CardFiles.uri("exports", name);
            Intent intent = new Intent(Intent.ACTION_SEND).setType("application/zip");
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.setClipData(ClipData.newRawUri("CardPass ZIP", uri));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, "Share CardPass ZIP"));
        } catch (Exception error) {
            saving = null;
            message("Android could not open the export destination. Your batch is still available.");
        }
    }
}
