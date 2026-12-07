# CardPass 1.1 verification

- Tested app source: `7bfb3c78519179f74ba2fd055c87f4d25683a699` (release tag `v1.1`). Later repository commits prepare public documentation without changing the app.
- APK SHA-256: `62bed6a2c7d6b8d2e011767cb6300191c76fe2cab48706172607ab795c271f43`.
- Package: `local.cardpass`; version 1.1 / code 2; minimum API 26, target API 35.
- Environment: Android 15/API 35 ARM64 emulator; JDK 17 and SDK 36/build-tools 36.0.0.
- APK signature v2 and v3 verified. No INTERNET permission or paid service is used by the app.

## Executed checks

**307 Android assertions and 3 Node model tests passed** on the release APK. Independent implementation and security reviewers reported no unresolved defects on the tested source.

| Android runner | Passing assertions |
| --- | ---: |
| Runner | 52 |
| CameraRunner | 11 |
| SaveRunner | 7 |
| ResumeRunner | 3 |
| FailureRunner | 17 |
| SlowSaveRunner | 6 |
| RecreateSaveRunner | 5 |
| SingleEditorRunner | 10 |
| DestinationRunner | 25 |
| FlowRunner, three phases | 40 |
| CaptureLifecycleRunner, two phases | 32 |
| CaptureBudgetRunner | 19 |
| CancelSaveRunner | 14 |
| UiRunner, 360 and 412 CSS px | 66 |

The suite covers same/reverse pairing, explicit confirmation, stable duplicate-copy IDs, correction positions, retained original hashes, real emulator camera shutter/confirmation, offline force-stop recovery, save/share invocation, invalid destinations, and slow/stalled document providers. Canceling a stalled save restores editing and prevents late completion from reporting false success.

Three actual document-picker destination ZIPs were reopened. JPEG widths were at least 750 pixels and files at most 15 MB. The two duplicate-copy exports retained the same IDs; only the retaken front changed.

Both UI widths passed thumbnail loading, side-by-side labeled review, 44px touch targets, scroll/navigation, sticky capture, horizontal fit, and system-bar clearance. The first post-reboot UI attempt read Android WindowInsets before attachment; after emulator unlock and density settling, both complete runs passed.

## Remaining physical checks

Use three distinguishable cards on the intended mounted phone. Capture all fronts, then all backs; determine the actual same/reversed order and check every pair. Test a middle retake, missing-photo insertion, extra-photo removal, and offline resume with duplicate physical copies. Compare a worn card against its exported JPEG, share a ZIP to installed Drive, and reopen the transferred ZIP on the computer.

Emulator photos were synthetic fixtures, not evidence of physical focus or card-condition fidelity. Drive was not installed in the emulator. The declared Android 8 minimum was not device-tested. Exact process-death timing during background photo finalization was not exercised; pending-camera restart and asynchronous finalization were checked separately.

A canceled or interrupted external save may leave a partial ZIP. Check the destination before retrying. Share is an explicit transfer, not automatic cloud sync; originals are never automatically cleaned up. Human acceptance has not been recorded.
