# CardPass

A small offline Android app for photographing a physical stack of trading cards: capture all fronts, capture all backs, choose same or reverse order, review each pair, then save or share a ZIP of separate JPEGs.

Every front slot has a stable physical-copy ID, including identical cards. Retakes preserve that ID. Insert and remove controls correct missed or extra shots without deleting the original files. Count mismatches and unconfirmed pairs block export. Batch state survives app restarts. Equal counts are never proof of correct matching.

Capture uses the phone's installed camera: take the photo and confirm it to return. There is no subscription, account, paid API, recognition, automatic capture, or cloud sync. Share ZIP can hand an archive to an installed Drive app; verify the upload in Drive. Uninstalling or clearing app data removes private originals, so verify your exported archives first.

## Build

Requires JDK17, Android SDK platform36/build-tools36.0.0 and Python3. No Gradle, Node packages, or network downloads are needed. Node runs the pure pairing-model tests.

```
node --test tests/model.test.js
python3 build.py
```

The signed app is `build/CardPass.apk`. Set `ANDROID_SDK_ROOT` and `JAVA_HOME` to your local installations. Defaults use Jacob's existing SDK/JDK. Keep the signing key in `CARDPASS_SIGNING_DIR` (default `../delivery/signing`) outside source control and preserve it for future updates. This personal APK uses a local development key, not Play Store distribution.

Android8.0/API26 is the declared minimum; device verification used Android15/API35. Keep Android System WebView current. See [INSTALL.md](INSTALL.md) for sideloading and the physical three-card test, [DESIGN.md](DESIGN.md) for UI choices, and [tests/android/README.md](tests/android/README.md) for emulator verification. Native integration tests deliberately seed synthetic data and must run only on a disposable emulator.

Parent operation documents and original Downloads card photos are outside this app's scope and were preserved.
