package local.cardpass;

import android.graphics.Rect;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CaptureRequest;
import android.os.Build;
import android.util.Range;

/** Camera-reported zoom; the same control is applied to preview and JPEG requests. */
final class CameraZoom {
    final boolean ratioControl;
    final float min, max;
    final Rect sensor;

    CameraZoom(CameraCharacteristics info) {
        Rect active = info.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE);
        sensor = active == null ? null : new Rect(active);
        Range<Float> range = Build.VERSION.SDK_INT >= 30
                ? info.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE) : null;
        ratioControl = range != null && info.getAvailableCaptureRequestKeys().contains(CaptureRequest.CONTROL_ZOOM_RATIO)
                && Float.isFinite(range.getLower()) && Float.isFinite(range.getUpper())
                && range.getLower() > 0 && range.getLower() <= 1 && range.getUpper() >= 1;
        Float digital = info.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM);
        min = ratioControl ? range.getLower() : 1;
        max = ratioControl ? range.getUpper() : sensor != null && digital != null && Float.isFinite(digital)
                ? Math.max(1, digital) : 1;
    }

    float clamp(float value) {
        return Math.max(min, Math.min(max, Float.isFinite(value) ? value : 1));
    }

    int progress(float value) {
        return max == min ? 0 : Math.round((float)(Math.log(clamp(value) / min) / Math.log(max / min)) * 1000);
    }

    float fromProgress(int progress) {
        return clamp((float)(min * Math.pow(max / min, Math.max(0, Math.min(1000, progress)) / 1000.0)));
    }

    static Rect crop(Rect sensor, float zoom) {
        float safe = Float.isFinite(zoom) ? Math.max(1, zoom) : 1;
        int width = Math.max(1, Math.round(sensor.width() / safe));
        int height = Math.max(1, Math.round(sensor.height() / safe));
        int left = sensor.left + (sensor.width() - width) / 2;
        int top = sensor.top + (sensor.height() - height) / 2;
        return new Rect(left, top, left + width, top + height);
    }

    void apply(CaptureRequest.Builder request, float value) {
        float zoom = clamp(value);
        if (ratioControl && Build.VERSION.SDK_INT >= 30) request.set(CaptureRequest.CONTROL_ZOOM_RATIO, zoom);
        else if (sensor != null) request.set(CaptureRequest.SCALER_CROP_REGION, crop(sensor, zoom));
    }
}
