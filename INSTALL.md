# Install CardPass 1.3

Requires Android 8.0 or later. Tested on Android 15; keep Android System WebView updated.

1. Transfer **CardPass.apk** to your phone by USB, or upload it to your own Drive and download it on the phone.
2. Open the APK in Files. If Android asks, allow **Install unknown apps** for Files, then tap **Install**. You can disable that permission afterward.
3. Open **CardPass** from the launcher. No account, subscription, or internet connection is required for capture, review, or local export.

If replacing this personal build later, install the update over it using the same signing key. Do not uninstall or clear app data before verifying your exports: Android removes private photos when app data is cleared.

## Try three cards first

1. Tap **New batch**, then **Capture next front**. Allow camera access when Android asks. Tap **Capture front** for each card; the live view stays open and the saved count advances. Tap **Done** when all fronts are finished.
2. Switch to **Backs**, tap **Capture next back**, and photograph every back in the same continuous view. Tap **Done** to return to the back list. Each shutter press takes one photo; this is not timed auto-capture.
3. Open **Review** and select **Same order** or **Reversed order** to match your actual physical setup. Check every pair; equal counts alone do not prove correct pairing.
4. Use **Retake** to replace a position, **Insert before** for a missed photo, and **Remove photo** for an extra. Originals remain on the phone. Confirm the pairs again after any edit.
5. Tap **Save ZIP** for Android's file picker, or **Share ZIP** and select installed **Drive**. Share is an explicit transfer, not automatic sync. Reopen the uploaded ZIP on your computer before treating transfer as complete.

The ZIP contains separate front and back JPEGs named with stable card IDs. Each physical copy has its own ID, including duplicate Pokémon cards. Exported images must be at least 750 pixels wide and no larger than 15 MB; card condition is not beautified.

## Resume or recover

Install version 1.3 over your existing CardPass version; do not uninstall first. Existing batches remain available.

Batches and photos stay on-device offline. If a camera request is interrupted, finish in the camera or tap **Cancel pending capture**, then retry; existing positions remain intact.

For a stalled destination, tap **Cancel save**. The destination may contain an incomplete ZIP, but your batch and originals remain available. Check that file before retrying. If the provider is still stopping, use **Share ZIP**, or force-stop and reopen CardPass before saving again. CardPass cannot verify a Drive upload.

Camera output is limited to 64 MB per photo, with a 32 MB free-space reserve. Lower the camera resolution if a capture is rejected.

## Source and checks

See [VERIFICATION.md](VERIFICATION.md) for the tested revision, APK SHA-256, executed checks, and remaining physical-phone tests.

To rebuild the source: run `node --test tests/model.test.js`, then `python3 build.py` with Android SDK 36/build-tools 36.0.0 and JDK 17. Set `ANDROID_SDK_ROOT` and `JAVA_HOME` for your installation. Keep your signing key selected through `CARDPASS_SIGNING_DIR` to produce upgrades for your own builds. The published APK uses the maintainer's personal signing key, which is not included in this repository; a build signed with another key cannot update it in place.

Never run the included instrumentation tests on a phone holding real card batches: they replace metadata with synthetic fixtures.

### Camera processing

Pixel Camera features such as HDR+, Night Sight, and Super Res Zoom depend on the Pixel Camera app and device; CardPass does not guarantee the same processing or enable these extra modes. Normal device-processed Camera2 JPEG output remains in use.
