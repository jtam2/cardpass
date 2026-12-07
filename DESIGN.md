# CardPass UI refinement

Source: Jacob's owning-chat request on 2026-12-07, “You should use the better UI skills that we have to make sure our UI is nice.” Applied guidance: official Anthropic frontend-design SKILL.md, read from https://raw.githubusercontent.com/anthropics/skills/main/skills/frontend-design/SKILL.md. Local find-skills was used for discovery; no paid design service or global package was installed. The local brand-identity skill was inspected but is a full identity-selection workflow, not an appropriate blocker for this interface refinement.

## Design direction

A photographer's contact sheet for a physical card stack: crisp paper surfaces, cobalt controls, and a single warm shutter accent. The photographs are the subject. Front/back capture counts and sequence correction need more prominence than internal UUID text. This is an offline Android utility, so native Roboto/Noto Sans is deliberate: familiar rendering, fast load, no downloaded fonts. No landing-page hero, gradients, glass, decoration-heavy cards, or remote assets.

## Tokens

- Paper #F4F6FB; surface #FFFFFF; ink #1D2842; secondary ink #5E6B84.
- Primary cobalt #334ECC; shutter yellow #F5D56A; error ink #9C293A.
- 4px spacing unit: 8/12/16/24/32; content side gutter 20px.
- Type: app name22/700, screen heading26/700, section18/600, body15/1.5, labels13/600; numeric tabular counts.
- Controls at least44px tall; main capture56px. Clear focus ring and pressed/disabled distinctions. No decorative animation; honor reduced motion.
- Small 10px action corners, 18px photo surfaces, pill status/count labels only where they encode state.

## Screens

Batch list: compact mark/title and local-only status; clear New batch action; existing batch rows with first-photo preview and side counts. Empty state explains “Photograph all fronts, then all backs” with a simple two-card line illustration.

Capture: back-to-batches control, batch title, three equal pass tabs, side-specific guidance and count. Photos in an orderly contact-sheet list with position, short stable ID, retake and explicit correction actions. Prominent capture control remains reachable on a mounted phone. Keep existing action names for consistency and regression coverage.

Review: paired photos fill most of each row; Card01 heading and subdued stable ID (full ID available in a disclosure). Same/reversed selector is unambiguous. Explicit warning that equal counts do not prove matches. Confirmation stays below pairs; save/share actions clearly state when they are enabled. Error/success messages stay readable and do not replace the user's photos.

## Self-critique and scope

The first build's large green header, button wall and full UUID paragraphs consume space needed for photos; reduce those. Keep round corners where they separate a photo group, not as decoration on every sentence. The new accent belongs only to capture, not arbitrary badges. Preserve R1-R7 mechanics, source photos and export rules. No auto-capture, account, recognition or sync feature is being added. Verify actual APK screenshots at portrait and narrow phone widths, system insets, touch targets and contrast, then rerun workflow integration checks.

## Continuous camera pass (1.2)

A dark, distraction-free camera surface keeps Front pass / Back pass, the durable saved count, a large yellow shutter and blue Done control visible together. The viewfinder is fitted without stretching, and system-bar text switches to a light appearance. Done waits for an outstanding save; the shutter enables only after the JPEG and batch slot are durable. Android permission denial leaves the batch untouched. Leaving the foreground closes the camera; reopen the pass to continue from its saved count. No timer or automatic shutter is introduced.
