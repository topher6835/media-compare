# Media Compare roadmap

V1 gives the owner a working exact duplicate image finder to use and test across local folders and a manually mounted Windows VeraCrypt/exFAT Source. Keep originals safe. macOS and Windows remain supported. See [current status](STATUS.md) for the single next action. Each implementation or activation requires separate authorization.

## V1 priorities

| Order | Milestone | What to demonstrate |
| --- | --- | --- |
| 1 | Stage 4 complete | [Owner acceptance](SESSION_STAGE4_TASK4_ACCEPTANCE.md#macos-walkthrough-and-stage-4-acceptance) followed Windows and macOS walkthroughs on December 22, 2026. |
| 2 | Windows exFAT Source qualification complete | [Owner acceptance](WINDOWS_EXFAT_SLICE6_PRODUCTION_ACCEPTANCE.md#december-24-production-acceptance) followed mounted qualification and independent re-review. Activation shipped to `main` in `2374d57`. |
| 3 | Source folder selection verified | [Managed browser checks](STATUS.md#validation-and-remaining-work) passed on Windows and macOS, including cancellation, path editing and explicit registration. |
| 4 | Windows workload measured | The [300-image run](WINDOWS_WORKLOAD_2026_12_25.md) identified slow per-file processing and new previews. The [batching experiment](WINDOWS_WORKLOAD_2026_12_25.md#native-assignment-experiment) reduced Windows assignment time. Review the [cross-platform checks](STATUS.md#current-state) before deciding whether to keep it. |
| 5 | Find and compare exact duplicates | Provide essential Library search, sorting and filtering. Let users inspect duplicate groups and compare larger previews side by side. |
| 6 | Locate originals and test V1 | Add Explorer reveal for supported Sources. Verify the existing Windows package and exercise the workflow on Windows and macOS. Preserve exFAT physical-action restrictions. |

Before V1 sign-off, demonstrate that a user can create or open a Session, index non-sensitive images across supported drives, find known byte-for-byte copies, inspect them side by side, locate originals where permitted and reopen the catalog with results intact. Record platform limits and unresolved findings for owner review. A passing V1 workflow does not establish privacy protection.

## After V1

Use the owner's V1 testing to guide improvements.

- **V2 — Similar images and sets.** Start with the [Variant fingerprint foundation](DECISIONS.md#approved-variant-matching-architecture-planned). Define similarity criteria and what constitutes a set before implementing grouping. Keep semantic and AI matching separate.
- **V3 — Video.** Plan video support after V2. The feature scope and acceptance criteria remain open.

## Windows test workflow

Use a dedicated folder of non-sensitive test images on the existing manually mounted VeraCrypt/exFAT volume and disposable comparison copies on local NTFS. Register only the test folders. Keep a temporary standard Session on local NTFS outside all Sources. **That Session can retain filenames, paths, hashes, metadata and thumbnails after dismount.** Keep fixture paths non-sensitive too.

The [December qualification](WINDOWS_EXFAT_SLICE6_PRODUCTION_ACCEPTANCE.md#december-23-windows-qualification) covered active release, overlap, crash recovery, separation, physical restrictions and browser controls. The reopened Session display passed in Edge. After metadata polling ends with an unknown result, the displayed authority can be stale. Consider refreshing Sources once at that point. Backend checks still enforce current authority. Capture a trace if the metadata status HTTP 500 recurs. Historical duplicate groups can have one current copy. Review how to present this distinction without changing the counting rules. Keep the [approved acceptance requirements](WINDOWS_EXFAT_IMPLEMENTATION_PLAN.md) in force.

The user mounts and dismounts VeraCrypt manually. Media Compare releases its own access only. Close the Session and confirm work and handles have drained before normal dismount. Never force a dismount for testing. A mounted drive alone grants no Source authority.

## Review findings

The December 2026 review findings remain open unless marked otherwise.

| Priority | Evidence and follow-up |
| --- | --- |
| Session loss protection (resolved) | Creation and deletion guards in `f8edb72` passed focused macOS and [Windows checks](SESSION_STAGE4_TASK4_ACCEPTANCE.md#windows-verification-of-the-session-corrections), including refusal to delete an outer Session with a live inner catalog. Windows junctions passed. Privileged symlinks remain unverified. |
| Creation recovery (resolved) | Chrome checks on macOS and Windows with simulated outages verified continued use after attachment, recovery on reload and rejection of stale launches without replay. Windows also verified manual Open launch matching as history returned. |
| Assess early | Windows qualification reported four high-severity npm findings. Reassess the locked dependency tree, distinguish build and runtime exposure and review targeted changes before packaging. |
| Folder-only reload | The fix in `fc9b8b2` reuses the native metadata job across browser reloads in a running catalog. Explicit retry targets a failed attempt. Reopening a Session after catalog restart can still create another job. |
| Library refresh | An uncached Groups viewport triggered 14 page reads while 18 images loaded. [Integrity checks](WINDOWS_WORKLOAD_2026_12_25.md#library-and-duplicates) took a median 2.69 ms in isolation. Reassess graph rebuilding above the 500-item batch size before changing queries. |
| Before any destructive cleanup | APFS/NTFS hash reuse can miss changes with identical size and modification time. Evaluate explicit full rehash. Preserve live preflight hashing and require fresh checks immediately before any future mutation. |

## Later work

- Revisit Session naming guidance, visible Open progress and Safari showing another local app on port 8081. Port `0` worked around the Safari issue.
- [Private Sessions](DECISIONS.md#private-sessions) are a separate privacy milestone. Defer implementation and comprehensive Windows validation during non-sensitive qualification. Revisit before using sensitive media.
- Defer Recents, in-app Session switching, Session deletion UI, advanced gallery navigation, cosmetic refinements and installer distribution. Removing history must never delete a Session or original media.
- macOS exFAT support, exFAT Session storage and destructive cleanup remain outside the current work. No automatic VeraCrypt control is planned.
