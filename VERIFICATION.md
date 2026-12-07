# CardPass 1.3 zoom verification

App build inputs: `c1507056527fb0f909dfd33ff7dc6ff76a67cc89`. APK SHA-256: `c757487f8d1391231dd5a7eb88d74618ac0e7b144b9e6308ccbe2e3a320e3d30`. Version 1.3 / code 5, signed with the existing update certificate.

**402 Android assertions and 3 model tests passed on this exact APK.** The existing Android 15/API 35 emulator was reused. Its rear camera reported a 1–10× range. At 360 and 412 CSS-pixel widths, real native controls and the accessible slider reached supported limits, reset to 1×, and retained zoom between front/back sessions. All camera controls measured at least 44dp and fit the screen. Native screenshots were inspected; a transient prior-save Android toast is visible in one narrow-screen capture, not a persistent layout element.

Tests took real emulator JPEGs at 1× and 2×, checking the actual submitted preview and still-request metadata. Zoom controls were disabled during a deliberately delayed batch acknowledgement; an attempted change did not alter the in-flight photo. The camera stayed open across shots, each shot added one position, and front/back same/reverse pairing remained correct. Three actual DocumentsUI destination ZIPs (two layouts plus crop fallback) reopened with six paired JPEGs each, all at least 750px wide and below 15MB.

A controlled fallback test disabled zoom-ratio support in the test's in-memory capability object and submitted actual crop-region preview/JPEG requests to the API35 emulator. Separate assertions checked centered crop math with a nonzero sensor origin and invalid input. This is fallback-path evidence, not a claim that Android8/API26 or every manufacturer's camera was tested. The below-1× range and optical lens switching require a phone that exposes those capabilities.

An additional 11-assertion remembered-zoom fixture seeded a saved ratio above the camera maximum, reopened the pass, and verified that the displayed ratio, first preview request, actual JPEG request and saved preference all use the supported maximum.

Independent review found that pressing Done before the latest zoom preview callback could restore the previous ratio in Backs. A deterministic test changes zoom and clicks the actual Done button in one UI turn, preventing that callback from running first. It failed on the preceding candidate and passes all 14 assertions on this APK, including a back-side JPEG using the retained selection. The fix stores the supported selection when the user changes it; capture still waits for its preview frame.

Fresh recovery tests include same-activity Home/reopen while a real photo awaits batch acknowledgement, disabled position edits, exactly-once replay after force-stop, partial unpublished-file interruption, rapid camera reopen, failed JPEG handling, one-shot corrections, and retained IDs. Seeded permission denial preserves metadata/original hashes, then permission grant permits one new photo. Installing the exact APK over 1.2.1 retained all seeded metadata, IDs and original hashes. No app data was cleared during the upgrade check.

| Runner / phase | Passing assertions |
| --- | ---: |
| CaptureLifecycleRunner-recovery | 5 |
| ContinuousRecoveryRunner-pause | 13 |
| ContinuousRecoveryRunner-before | 1 |
| ContinuousRunner-retry-seeded | 4 |
| Runner | 52 |
| ZoomRunner-fallback | 61 |
| ContinuousRecoveryRunner-pending | 4 |
| CaptureLifecycleRunner-recreate | 24 |
| ZoomRunner-412 | 64 |
| ZoomRunner-360 | 64 |
| ContinuousRecoveryRunner-failure | 7 |
| ContinuousRecoveryRunner-recover | 4 |
| ContinuousRecoveryRunner-before-recover | 5 |
| ZoomRunner-immediate-done | 14 |
| ContinuousRunner-deny-seeded | 12 |
| ContinuousRunner-upgrade-seed | 1 |
| FailureRunner | 17 |
| ContinuousRecoveryRunner-done | 9 |
| CameraRunner | 9 |
| ContinuousRunner-upgrade-preserve | 7 |
| ZoomRunner-remembered | 11 |
| ContinuousRecoveryRunner-early | 14 |

Pixel Camera features such as HDR+, Night Sight, and Super Res Zoom depend on the Pixel Camera app and device; CardPass does not guarantee the same processing or enable these extra modes.

The app continues to receive standard processed JPEGs through Camera2's still-capture template. The change adds only zoom controls to preview/still requests and leaves the existing exposure/effect/JPEG settings in place. It does not claim the complete processing of Pixel Camera or another manufacturer's camera app, and does not add Night, beauty, HDR extensions or generative edits. Android documents [zoom ratio and crop-region controls](https://developer.android.com/reference/android/hardware/camera2/CaptureRequest#CONTROL_ZOOM_RATIO) separately from [optional vendor camera extensions](https://developer.android.com/media/camera/camera2/extensions-api).

The preceding release was reported working on a Pixel9a. This new APK still needs a physical check of real zoom range, preview-to-photo framing, focus/condition fidelity, stack order and actual Drive transfer. No physical-phone acceptance of1.3 is recorded. The native APK remains the acceptance artifact because the installed delivery coordinator can register only HTTP previews.

---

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
