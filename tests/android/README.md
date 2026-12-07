# Android integration checks

Run these only on a disposable test emulator. The runners replace CardPass's batch metadata with synthetic fixtures and retain synthetic original images. Never install or run this test APK on a phone holding real batches. The SlowProvider is intentionally exported in the test APK so the app can exercise a slow destination; it is absent from the delivered app APK.

Build `python3 build.py`, then `python3 tests/android/build.py` using the same signing directory. Install the app and test APK on the selected emulator:

```
adb -s emulator-5580 install -r build/CardPass.apk
adb -s emulator-5580 install -r tests/android/build/CardPass-tests.apk
adb -s emulator-5580 shell am instrument -w local.cardpass.test/.Runner
adb -s emulator-5580 shell am instrument -w local.cardpass.test/.CameraRunner
adb -s emulator-5580 shell am instrument -w local.cardpass.test/.SaveRunner
adb -s emulator-5580 shell am force-stop local.cardpass
adb -s emulator-5580 shell cmd connectivity airplane-mode enable
adb -s emulator-5580 shell am instrument -w local.cardpass.test/.ResumeRunner
adb -s emulator-5580 shell am instrument -w local.cardpass.test/.FailureRunner
adb -s emulator-5580 shell am instrument -w local.cardpass.test/.SlowSaveRunner
```

Inspect every output for `FAIL` (the runner always returns its report even on assertion failure). Reports and screenshots are also in `/sdcard/Android/data/local.cardpass/files/verification`; the slow provider saves its received ZIP in `/sdcard/Android/data/local.cardpass.test/files/slow-output.zip`. SaveRunner uses the installed Android document picker. CameraRunner expects the AOSP camera's Shutter and Done accessibility controls. Different vendor camera labels require adjusting the test, not the app. Drive is absent from the AOSP image; opening Android ACTION_SEND is not proof of a Drive upload.

Runner exercises real WebView controls and native persistence, with synthetic capture-result callbacks for deterministic A/B/C pairing fixtures. CameraRunner separately exercises the actual system-camera intent, shutter, confirmation, saved capture, and cancellation. SlowSaveRunner supplies a document provider that delays reads for 2.2 seconds and measures main-thread responsiveness during destination streaming. FailureRunner tests an undersized image, retained state, and successful retry after a valid retake. Photo fidelity and physical stack ordering remain real-device checks.

`UiRunner` verifies all four screens, side-by-side paired photos, visible thumbnail loading, sticky capture reachability, 44px touch targets, horizontal fit, and Android system-bar insets. Run at the normal412 CSS-pixel viewport and at360 CSS pixels (the task emulator uses `adb shell wm density 480`, restored to420 afterward). `RecreateSaveRunner` uses a five-second delayed provider, recreates the Android activity during its write, and checks the replacement screen's busy state and completion result. Both are declared instrumentation runners in the test manifest.

`SingleEditorRunner` attempts external relaunches with NEW_TASK/MULTIPLE_TASK and NEW_DOCUMENT flags. It verifies that Android reuses the live editor, preserves its state, and retains both batches after reopening. The pre-fix standard launch mode failed this regression by creating another editor. CardPass uses singleInstance so a second window cannot overwrite private batch progress. System camera and document-picker return paths are covered by the existing runners.

CameraRunner additionally holds a writable camera URI descriptor past confirmation and verifies that late writes are rejected and staging, private-original, and exported-JPEG hashes remain unchanged. FlowRunner -e phase middle tests actual middle Insert before with system camera; phase partial seeds identical-copy photos and2/1 progress; force-stop offline then phase resume completes capture, saves through DocumentsUI, retakes and saves again for destination ZIP ID comparison.

DestinationRunner injects six hostile/invalid save results into the actual callback (file URIs for metadata and original, own provider, non-document content URI, missing URI grant, and missing result write flag). It verifies rejection before any export worker starts and unchanged metadata/image hashes. Normal DocumentsUI saves and explicitly granted slow DocumentsProvider fixtures test accepted destinations.

The test-only GrantActivity issues a real write URI grant from the separate provider UID to CardPass. SlowProvider is protected by MANAGE_DOCUMENTS and implements DocumentsProvider; these fixture components are absent from the main APK.

CaptureLifecycleRunner recreates the real activity with the system camera open and brings CardPass forward. Android15 cancels its camera on this transition, which is checked as safe. The runner then restores a controlled outstanding checkpoint and recreates again to verify pending locks, refusal to replace a request, and controlled result callbacks when no cancellation arrives. It checks accepted-slot identity, explicit cancellation, and a late canceled result against a newer request. After its recreate phase, force-stop the app and run `-e phase recovery` to test the pending-capture recovery control after process restart. Ordinary shutter/Done behavior is independently covered by CameraRunner.

`CaptureBudgetRunner` verifies bounded camera output, controlled low-storage rejection, and asynchronous large-photo finalization. `CancelSaveRunner` uses a non-draining provider pipe to verify cancellation across activity recreation, preserved batch/photo hashes, continued editing, and isolation from late completion.

## Continuous passes (1.2)

Grant CAMERA to the disposable target app for normal scenarios. `ContinuousRunner` captures three fronts and three backs using actual in-app Camera2 shutter controls, checks that each pass stays open, exits with Done, reviews and encodes the pairs. Its deny phase uses the real Android permission dialog; initialize UiAutomation before opening that dialog. The upgrade phase compares a partial batch recorded under1.1 against the state after1.2 installation.

`ContinuousRecoveryRunner` phases done/failure/pending/recover cover a controlled delayed JavaScript batch acknowledgement, invalidJPEG finalization, and actual host force-stop/replay of a completed but unacknowledged camera photo. Run pending, force-stop the target, then recover. The delay is in the batchcommit callback, not a simulated slow camera. CameraRunner and CaptureLifecycleRunner explicitly enter the one-shot bridge to preserve coverage of external camera grants and correction/lifecycle paths; normal append controls now open Camera2.
