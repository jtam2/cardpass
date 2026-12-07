# CardPass Android

This app directory belongs to the Android two-pass card photography task started December 7, 2026. Parent operational Markdown files are historical and must remain untouched.

## Build constraints and proposed implementation

Use the existing Android SDK at /Users/jacobtam/Library/Android/sdk (platform android-36, build-tools 36.0.0), JDK 17 at /Users/jacobtam/Library/Java/JavaVirtualMachines/iloris-temurin-17.jdk/Contents/Home, and /opt/homebrew/bin/node. No dependencies need downloading. Implement a dependency-free Android app using Java Android APIs and an offline WebView UI with a pure JavaScript pairing model (Node-testable). A Python build script can invoke aapt2, javac, jar, d8, zipalign, keytool and apksigner directly. Compile SDK 36, min SDK 26, target SDK 35. Save a stable personal signing key outside Git in ../delivery/signing; never commit it. Debug signing suffices for first APK but keep the key stable for upgrades. Build accepts environment paths and sensible local defaults. Coordinator checks can run node model tests; host Android build/emulator evidence will be provided separately because coordinator sandbox cannot read the user's SDK/JDK.

Implement the real Android camera bridge, persistent original files, JPEG export and Android share/save integration; a mock web UI alone is not the deliverable. Embedded Camera2 capture is preferred for mounted repeat use; if using the system camera, document required confirm steps truthfully. WebView must only load local app assets, expose a narrowly scoped bridge, block arbitrary navigation, and have no INTERNET permission. Native camera image handling must retain original bytes, limit thumbnail decode memory, account for orientation, and report failed capture without advancing positions. File sharing grants read-only access only to the specific exported ZIP; no unrestricted file provider. Save through ACTION_CREATE_DOCUMENT and/or share through ACTION_SEND to installed Drive. No direct cloud authentication or claimed automatic sync.

## Existing environment

No app processes or Git checkout existed here. Reuse installed SDK/JDK and caches. Existing Iloris emulator profiles are unrelated and should not be mutated/reset; if needed create a small task-owned AVD using the installed API 35 ARM64 image with no duplicate system image download. Free disk was 43 GiB. No database or web development server is required by Android.

## Test obligations

Cover same/reverse order, unique stable physical-copy IDs, duplicate names, retake-position replacement, missing/extra slot corrections, mismatch and unreviewed export blocking, review invalidation after changes, atomic persistence/reload and failed export behavior. Real camera/Drive behavior needs emulator attempts and Jacob's physical three-card test. Equal counts never establish matching identity. Originals are never automatically cleaned up.
