# Build and install CardPass

From the source checkout, run `node --test tests/model.test.js` and `python3 build.py`. The build uses the installed SDK and JDK. Set `ANDROID_SDK_ROOT` and `JAVA_HOME` if they are installed elsewhere. The signed APK is `build/CardPass.apk`. `CARDPASS_SIGNING_DIR` can select an existing signing directory. Keep the same key for future installations over this version.

For a phone install, transfer the verified APK to the device. Open it from Files, allow that app to install unknown apps if Android prompts, and tap Install. Open CardPass from the launcher. With USB debugging enabled, the host can also install the same APK using `adb install -r build/CardPass.apk`.

Capture opens the phone’s system camera. Take the photo and use that camera’s confirmation control, if shown, to return to CardPass. The app saves full-size originals in private app storage. Clearing app data or uninstalling removes that storage.

## Phone acceptance

Use the APK and source revision identified by the operator, the intended mounted Android phone in portrait, and three distinguishable cards A, B, and C. Record a pass or the first failed action in each item.

1. Turn on airplane mode, open CardPass and tap New batch. The front mode opens with zero fronts and zero backs.
2. Capture A, B, and C front-first. Fronts shows three thumbnails in that order and Backs shows zero. Switch to Backs and capture all three backs in the order produced by the physical setup. Both tabs show three photos.
3. Open Review. Compare same and reversed orders with the physical cards. For backs C, B, A, reversed order puts each back beside its own front. For a second batch with backs A, B, C, same order matches all three. Neither batch offers an enabled export until you confirm the pairs.
4. Retake the middle front and verify the outside positions and all three card IDs are unchanged in Review. In a batch missing the middle back, Review reports unequal counts and export is disabled. In Backs, use Insert before on the next back to restore the middle position. Capture and remove an extra back, then verify the restored pairing. Confirm the pairs again before exporting.
5. In a fresh batch, capture fronts for two physical copies of the same card and one back. Force-stop and reopen in airplane mode. Verify the two fronts and one back are still present. Capture the other back, review, and save. Retake one capture, reconfirm and save again. Match the ZIP filenames across exports. Each physical copy retains its own ID across both saves.
6. Save a reviewed ZIP locally and open it. Each card has a front and back JPEG with the same ID. Verify widths of at least 750 pixels and sizes no greater than 15,000,000 bytes. Compare a worn physical card with its export. Reconnect for the Drive check, tap Share ZIP, choose installed Drive, and reopen the saved ZIP. An emulator QA fixture with a readable image below 750 pixels wide should show an export failure and retain its batch and positions.

## Operator evidence

Record `git rev-parse HEAD`, the APK path and SHA-256, model test output, APK signature verification output, and emulator observations before giving Jacob the APK. On the emulator, exercise the actual system camera result, launch and relaunch with a saved batch, pair review, save and reopen a ZIP, and try the undersized image fixture. Record any unavailable fixture or camera capability as a verification gap. Use the Android device for acceptance.

The APK declares Android 8.0 or newer; automated device testing used Android 15. Keep Android System WebView updated. Use a small three-card batch before processing valuable cards. Save ZIP copies the archive through Android's document picker; keep CardPass open until it reports completion. Share ZIP hands the archive to the chosen app; CardPass cannot verify a Drive upload. Open the transferred ZIP on your computer before treating transfer as complete. There is no automatic cleanup or cloud sync.

Native integration test sources and their test-only emulator commands are in `tests/android/README.md`.

If a capture is interrupted and CardPass shows a pending-photo message, finish in the camera or use Cancel pending capture before retrying. Cancellation leaves existing photos and positions intact; a late result from the canceled request is ignored. Finish or cancel an open Android save picker before starting another export.
