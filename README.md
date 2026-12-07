# CardPass

An offline Android app for photographing a physical stack of trading cards: **all fronts → all backs → pair review → JPEG export**.

[**Download CardPass 1.3 APK**](https://github.com/jtam2/cardpass/releases/download/v1.3/CardPass.apk) · [Install instructions](INSTALL.md) · [Verification](VERIFICATION.md)

<table><tr><td><img src="docs/screenshots/zoom-front.png" alt="Continuous front capture with saved count, shutter and Done" width="300"></td><td><img src="docs/screenshots/ui-review-bottom.png" alt="Front and back pair review with explicit confirmation" width="300"></td></tr></table>

Screenshots show synthetic test cards in the actual Android app.

## Workflow

1. Create a batch and photograph every front, in order.
2. Flip/feed the stack and photograph every back.
3. Choose same or reversed pairing order to match the physical setup. Review every pair; equal counts alone do not prove a match.
4. Save or share a ZIP containing separate front and back JPEGs with stable card IDs.

Every physical copy has its own ID, including duplicate cards. Retakes replace a position without changing its ID; insert/remove controls correct missed or extra captures. Count mismatches and unconfirmed pairs block export. Originals remain on-device, and saved batches resume offline.

Capture opens an in-app rear-camera session. Tap the shutter for every front without leaving the live view, then tap **Done**. Switch to Backs and repeat. Retakes and insert-before corrections use the installed camera for a single photo. There is no subscription, account, paid API, automatic capture, recognition, or automatic cloud sync. **Share ZIP** can hand an archive to an installed Drive app; verify the upload in Drive and reopen the ZIP on your computer.

Android 8.0/API 26 is the declared minimum; automated device checks used Android 15/API 35. Keep Android System WebView current. Uninstalling or clearing app data removes private photos, so verify exports first.

## Build

Requires JDK 17, Android SDK platform 36/build-tools 36.0.0, and Python 3. Node runs the pairing-model tests. No Gradle or npm dependencies are required.

```sh
export ANDROID_SDK_ROOT=/path/to/android-sdk
export JAVA_HOME=/path/to/jdk-17
export CARDPASS_SIGNING_DIR=/path/outside/repo/cardpass-signing
node --test tests/model.test.js
python3 build.py
```

The output is `build/CardPass.apk`. The script creates a personal development signing key if the selected directory has none; preserve that key for updates to your own build. The maintainer's published APK signing key is not in this repository. All build prerequisites must already be installed.

## Verification

Version 1.3 passed **402 Android assertions and 3 model tests**, including zoom controls and JPEG request framing, narrow-screen layout, capture recovery, pairing, export and in-place upgrade. See [VERIFICATION.md](VERIFICATION.md) for scope and limits.

The intended mounted phone, physical stack order, worn-card fidelity, and actual Drive upload/reopen still need manual acceptance. Start with three distinguishable cards.

[Android test instructions](tests/android/README.md) · [UI design notes](DESIGN.md)

**Run instrumentation only on a disposable emulator:** it replaces app metadata with synthetic fixtures.


## Camera zoom and processing

Pixel Camera features such as HDR+, Night Sight, and Super Res Zoom depend on the Pixel Camera app and device; CardPass does not guarantee the same processing or enable these extra modes.

Use the minus/plus controls or slider below the live preview to change framing. The ratio button resets to 1×. CardPass remembers the last supported zoom between front and back passes. Zoom stays fixed while a photo saves; capture waits for a preview frame at the selected zoom. The available range comes from the phone: zooming wider than 1× is available only if its camera exposes that range. Some zoom may be digital and can reduce detail.

CardPass receives the phone's normal processed JPEG output through Camera2, rather than raw sensor data. Zoom does not add or disable a photo-processing mode. Exposure, color and other processing are handled by the device's camera pipeline. This does not guarantee identical output to the manufacturer's camera app, which may add proprietary computational processing. No Night mode, face retouch, generative alteration or paid image service is added.
