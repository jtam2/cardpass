# CardPass 1.2.1 interrupted-save repair

App build inputs: `a0b6fa8cf8c7929534b6c93c15d44dbb273be39e`. APK SHA-256: `7dfc409a21fda012935aa7231c1be3a3bbd0ec41e0f9d970438242ddf1cf7498`. Version 1.2.1 / code 4; same signing certificate as 1.1 and 1.2.

**258 Android assertions and 3 model tests passed on this exact APK.** These are fresh focused checks of capture, checkpoint ownership, pause/resume, corrections, failure recovery, and upgrade; the broader 443-assertion 1.2 suite below is historical baseline evidence, not a claim that every check was rerun on 1.2.1.

Independent review found CODE-001: leaving the camera during a pending batch acknowledgement could unlock Remove extra and invalidate the saved append position. The new test reproduces the missing lock on 1.2. On 1.2.1 it takes a real emulator camera photo, deliberately delays the JavaScript batch acknowledgement, presses Home, reopens the same Activity, verifies editing remains disabled and removal has no effect, commits the photo exactly once, verifies repeated delivery cannot duplicate it, and resumes capture. All 13 assertions pass. The delay is controlled; no physical camera timing claim is made.

The repair makes the durable capture checkpoint own the edit lock, including during shutdown, permission/closing callbacks, recovery and acknowledgement. The UI layout and capture/export format are unchanged. The complete three-front/three-back journey saved through DocumentsUI; the actual destination ZIP reopened with six paired 1392×1856 JPEGs, three distinct IDs, and files under 15 MB. In-place upgrade from 1.2 preserved the seeded partial batch and IDs. A separate direct upgrade from 1.1 to this exact APK preserved complete batch metadata, IDs and all six original-image hashes. Denying Camera permission with an existing six-photo batch preserved metadata and original hashes; granting permission and retrying appended exactly one new front. APK signing v2/v3 and the matching certificate were verified.

| Fresh runner / phase | Passing assertions |
| --- | ---: |
| CaptureLifecycleRunner-recovery | 5 |
| ContinuousRecoveryRunner-pause | 13 |
| ContinuousRecoveryRunner-before | 1 |
| Runner | 52 |
| ContinuousRecoveryRunner-pending | 4 |
| CaptureLifecycleRunner-recreate | 24 |
| ContinuousRecoveryRunner-failure | 7 |
| ContinuousRecoveryRunner-recover | 4 |
| ContinuousRecoveryRunner-before-recover | 5 |
| FailureRunner | 17 |
| ContinuousRecoveryRunner-done | 9 |
| CaptureBudgetRunner | 19 |
| CameraRunner | 9 |
| ContinuousRunner-capture | 47 |
| ContinuousRunner-upgrade | 1 |
| ContinuousRecoveryRunner-early | 14 |
| FlowRunner-partial | 3 |

Supplemental phases: upgrade-seed 1, upgrade-preserve 7, deny-seeded 12, retry-seeded 4 assertions. The retry fixture initializes accessibility before pressing native controls.

A first repair-test attempt retained the pending checkpoint intentionally left by the failing old-build reproduction; the test fixture now resets that checkpoint before seeding its new batch. The complete final focused run passes. No real card photos or user batch data were used or deleted.

Pixel focus/exposure, physical stack order, worn-card fidelity, actual Drive transfer and Android 8 remain device acceptance checks. Install over your existing app without uninstalling. The native APK is the acceptance artifact; the coordinator's HTTP preview adapter cannot register it.

---

# CardPass 1.2 continuous capture verification

App source: `d2f857fe8a5997d7e33d2b60db5a99bfa0a9fdb4`. APK SHA-256: `d2cb56cdaaed00da2fc2b4e8a76070b95b39f1ce31a3b6ad0c7df46e6937d546`. Version1.2/code3, same signing certificate as1.1. Product code is unchanged by later release-documentation commits.

**443 Android assertions and3 Node model tests passed on this exact APK**, using the existing Android15/API35 ARM64 emulator. Both360 and412 CSSpx layouts were exercised. Native Camera2 tests took three fronts then three backs, kept the same live session between shots, exited each pass with Done, confirmed review, and encoded six separate JPEGs within the export limits.

| Runner / phase | Assertions |
| --- | ---: |
| FlowRunner-middle | 13 |
| CaptureLifecycleRunner-recovery | 5 |
| ContinuousRecoveryRunner-before | 1 |
| Runner | 52 |
| ContinuousRecoveryRunner-pending | 4 |
| ResumeRunner | 3 |
| CaptureLifecycleRunner-recreate | 24 |
| CancelSaveRunner | 14 |
| SaveRunner | 7 |
| SingleEditorRunner | 10 |
| ContinuousRunner-deny | 5 |
| UiRunner-360 | 33 |
| UiRunner-412 | 33 |
| DestinationRunner | 25 |
| ContinuousRecoveryRunner-failure | 7 |
| ContinuousRecoveryRunner-recover | 4 |
| ContinuousRecoveryRunner-before-recover | 5 |
| SlowSaveRunner | 6 |
| ContinuousRunner-360 | 44 |
| FlowRunner-resume | 24 |
| FailureRunner | 17 |
| ContinuousRecoveryRunner-done | 9 |
| CaptureBudgetRunner | 19 |
| CameraRunner | 9 |
| ContinuousRunner-capture | 47 |
| ContinuousRunner-upgrade | 1 |
| ContinuousRecoveryRunner-early | 14 |
| FlowRunner-partial | 3 |
| RecreateSaveRunner | 5 |

Additional checks use the actual Android permission-denial dialog, repeated rapid open/close, an unreadableJPEG failure with subsequent successful capture, Done during a controlled delayed batch acknowledgement, and host force-stop followed by exactly-once recovery of a completed pending photo. The acknowledgement delay is a test fixture; the photos still came from the real emulator camera. Old one-shot camera/grant tests explicitly enter the correction path because normal append now uses Camera2.

Three actual document-picker destination ZIPs were reopened. The duplicate-copy journey used continuous back capture and a one-shot front retake; IDs stayed stable, only the retaken front changed, all exportedJPEGs met the width/size limits. The exact final APK installed over a1.1 partial batch using install-r and matched its complete savedstate and IDs. Both APK certificates match; no app data was cleared. The disposable userdebug emulator first downgraded in place to1.1 to seed this fixture.

A controlled pre-publication checkpoint with only a partial .camera work file survived a real host force-stop: reopening retained all prior slots and original hashes, cleared the incomplete checkpoint, and added no empty position. This is a deterministic interruption-state fixture. A completed continuous-session batch also used the actual Save ZIP control and DocumentsUI; the exact saved ZIP reopened with six paired1392x1856 JPEGs and three distinctIDs.

Pixel focus/exposure, physical stack order and Drive upload/reopen still need device acceptance. Leaving the foreground closes the camera; reopen the pass to continue from its savedcount. Retakes and insert-before remain single-photo system-camera corrections. No timed automatic shutter was added. The declared Android8 minimum was not device-tested.

Earlier UI automation attempts needed permission-button capitalization, early accessibility initialization, and a wait for the replacement activity/page after recreation; the final runs below used those corrected waits. No physical camera quality claim comes from emulator frames.

---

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
