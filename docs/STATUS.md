# Status

## Current State

**Exact Duplicates search and filters.** Implemented locally and uncommitted. The approved baseline is `8a0b072fa57cc597c8a07d7633ca350a6cb8543f`. Search a filename or relative folder path, select Sources and optionally require at least two present physical copies. The full group remains visible. Digest order is unchanged.

**December 26, 2026.** The owner [approved retaining native assignment batches of up to ten on macOS and Windows](DECISIONS.md#v1-duplicate-search-and-native-assignment-2026-12-26) after independent review. The implementation was pushed in `1284f64` and the validation notes in `3d77180`. On 300 generated files, the [Windows experiment](WINDOWS_WORKLOAD_2026_12_25.md#native-assignment-experiment) reduced assignment time from 59.44 to 6.80 seconds and total analysis from 250.62 to 205.38 seconds. All 60 pairs and file-to-hash associations were verified. Stale attachment, authority failure and interruption checks passed on NTFS.

**macOS validation, December 26.** All three `ContentAssignmentStaleServiceTests` passed on macOS with no skips. The tests used real temporary files. `V3TestHost` simulated APFS authority evidence and bypassed host filesystem probing. Injecting a stale candidate allowed two of three assignments to finish and a rescan filled the gap. An authority mismatch on the second assignment failed the Job and left two file entries with zero content records. Interruption on file 12 preserved ten committed assignments and rolled back the unfinished batch. Rescanning produced 12 content records and 12 hashes. This run used injected faults and did not measure Mac performance or test process crashes.

The native folder-only metadata reload fix was pushed to `main` in `fc9b8b2`. A running catalog reuses the metadata Job for that scan across browser reloads. A new attempt requires explicit retry of the current failed Job. The association ends when the catalog process exits.

**V1 focus.** Deliver an exact duplicate image finder for owner use and testing. The [release plan](ROADMAP.md#after-v1) published in `ce92e2d` puts similar images and sets in V2 and video in V3.

**Source folder selection** passed independent re-review and was committed and pushed to `main` as `a24dd1ccac0e7605a5f884bf43f796ac00e3a248`. Managed startup offers **Choose folder** to fill the editable Source path. Direct catalog development uses manual entry. Registration and preparation remain separate actions.

**December 24, 2026.** Windows exFAT/VeraCrypt Sources are enabled on `main`. Independent re-review approved the combined Slice 6 diff after all four findings were resolved. The owner [accepted production activation](WINDOWS_EXFAT_SLICE6_PRODUCTION_ACCEPTANCE.md#december-24-production-acceptance) and authorized publication. Commit [2374d57](https://github.com/topher6835/media-compare/commit/2374d5782756d5b67011c408509c0358f01df815) was pushed and verified on GitHub.

The owner accepted Stage 4 on December 22, 2026. Both [manual walkthroughs](SESSION_STAGE4_TASK4_ACCEPTANCE.md#macos-walkthrough-and-stage-4-acceptance) passed the core workflow. Safari required an alternate port on macOS.

The nested Session safety correction, including the `session.json` directory follow-up, was independently reviewed and pushed in `f8edb72`.

Session Startup and Management Stages 1–3 and all four Stage 4 tasks have passed their separate review and Git steps. The Windows Unicode startup fix reached `main` in [72d7806](https://github.com/topher6835/media-compare/commit/72d780632dccbff352ea5114ce55af09e0b154b1). The macOS verification report followed in `9487ce6`. Earlier task-time Git states are [archived](STATUS_HISTORY.md).

## Next Recommended Step

**Recheck the search corrections independently after owner summary approval.** Once the search changes pass review, decide which [sort options](ROADMAP.md#proposed-remaining-work) to include and which order to use by default.

## What Currently Works

- Create or open independent Session folders in the browser. One supervised catalog runs at a time. New supports collision handling, progress, refresh recovery and explicit opening retries.
- Register and prepare local APFS Sources on macOS or NTFS or supported exFAT Sources on Windows. Index recursively or scan only the selected folder. Overlapping Sources can share a physical file entry.
- Review SHA-256 matches, image metadata, JPEG/PNG thumbnails, Library Items and Groups, exact-copy details and read-only cleanup checks. macOS has Finder reveal. Cleanup plans are transient and never authorize changes to originals.

## Validation and remaining work

**Search review corrections, macOS.** Both Clear filters buttons reset unsubmitted text. Leaving a results list invalidates pending pagination so late responses cannot replace the active list’s saved pages. All 21 duplicate frontend tests, build and lint passed. The new headless Chrome check with simulated responses verified clearing a draft from empty results and retaining both pages after a delayed response from another search and a detail round trip. Independent re-review is pending.

**Duplicate search, macOS.** The two focused exact duplicate API suites passed 21 tests with no skips. Coverage included Unicode and literal search, overlapping Sources, full group counts, missing paths and pagination. All 21 duplicate frontend tests passed, along with build and lint. Headless Chrome used simulated API responses to combine search, two Sources, present count and Photos, then clear all filters. A browser connected to a real catalog, large collection performance and Windows execution remain unverified for this change.

**Folder-only reload, Windows, December 25.** Before correction, the repeated NTFS request conflicted while pending and created Job 3 after Job 2 completed. After correction, 67 focused backend tests and 133 frontend tests passed, as did build and lint. Backend coverage included pending replay, failed attempts, stale retries and separate scans. Managed headless Edge reloaded during and after Job 2. Three requests produced one completed metadata Job for 12 top-level images. The nested image was excluded. SQLite integrity and foreign keys passed. A 300-image attempt exceeded the browser harness timeout during indexing. Performance, macOS and mounted media were outside this check.

**Source selection, Windows, December 25, 2026.** At `ce92e2d`, the frontend build and all nine focused startup tests passed. Headless Edge used the local management server and a disposable NTFS Session. Navigating D: and cancelling preserved the name and manual path. The browser blocked selection of a missing folder, navigated into and out of a Unicode subfolder and filled the editable path on selection. Only Register Source submitted the edited, unavailable path. After clean shutdown, SQLite showed one Source, zero jobs and zero scans. Integrity and foreign-key checks passed. The missing folder remained absent. This automated check excluded preparation, mounted media and direct catalog mode.

**Source selection, macOS.** All 37 focused startup, creation and connection tests passed, including a render check for managed and direct modes. Build and lint passed. A temporary headless Chrome check exercised managed Home browsing, a missing folder, cancellation, Unicode selection and editing to an unavailable path. Only explicit registration sent a POST. Direct mode was checked by rendering only.

**Metadata recovery, December 23–24.** Missing scan associations now show an unknown outcome. Both metadata status routes read the Job and stage in one transaction. The original HTTP 500 remains unexplained. Focused backend tests passed (55 passed, nine APFS skips), as did 131 frontend tests, lint and build after review corrections. Headless Edge reopened a copy of the walkthrough Session and loaded four Library images without creating another Job. No repeat mounted or macOS run.

**Windows, December 23.** Two focused offline Maven runs covered 33 distinct suites, counting the repeated host suite once. 256 passed, zero failures or errors. Of 28 skips, 23 require macOS/APFS and five require symbolic-link privileges. Coverage included exact and stale authority admission, injected disabled-policy denial, native channel reads and closure on disposable NTFS, and NTFS regression checks. These focused runs excluded the opt-in mounted harness. The public mounted checks followed separately.

**Mounted Windows checks.** Active release closed all observed catalog handles. Overlap preserved physical counts. Restart rejected stale authority and preserved committed results. Session overlap, reveal and cleanup checks failed safely. The owner confirmed browser controls and restrictions. Both the original and retried metadata Jobs completed despite the false warning. The mounted exercise was separate from the frontend regression run.

**Windows, December 22.** The 18 focused backend suites passed 117 tests with 17 skips. All 16 native tests and 53 focused frontend tests passed, as did packaging, build, lint and headless Chrome. The packaged CLI refused outer deletion with a live or idle inner catalog. Junction checks passed. Symbolic-link privileges remain unavailable. With simulated history failures, the attached Library remained usable, reload waited for recovery and manual Open required the matching launch.

**Creation history (macOS).** Before correction, a simulated discovery outage unmounted the attached Library in Chrome. A separate unit test showed restored discovery could bypass the manual Open launch check. After correction, 53 focused frontend tests, build, lint, offline JAR packaging and `frontend/tests/sessionManagement.acceptance.mjs` passed. With discovery blocked, the Library stayed mounted and Sources loaded real data. Reload waited for discovery and recovered without replay. Simulated management failure and stale launch status blocked access, as did real child exit. These automated checks do not establish owner acceptance.

**Nested Sessions.** December 21, 2026 macOS fixtures reproduced both creation paths and successful outer deletion with idle and owned inner catalogs before correction. The corrected CLI and New reject nesting and CLI deletion checks the full managed cache under ownership. Existing Open remains available. See [recovery guidance](../README.md#nested-sessions).

Follow-up on macOS reproduced blocked sibling creation and partial CLI and New directories named `session.json`. Creation now allows verified ordinary directories at that name. Cache deletion remains conservative. All 67 tests in `SessionTests`, `SessionCreationServiceTests` and `SessionCreationOperationsTests` passed with no skips.

Before this follow-up, focused offline macOS backend validation including loopback management HTTP, startup, ownership, filesystem and Source isolation passed 92 of 93 tests with zero failures or errors. The real Windows NTFS file check skipped. Those backend runs did not exercise the browser.

The [Stage 4 report](SESSION_STAGE4_TASK4_ACCEPTANCE.md) retains initial failures, corrections, commands, skipped cases and the distinction between real execution and simulated transport faults.

| Recorded focused checks | Result |
| --- | --- |
| Windows after correction | 104 passed, 15 skipped in the 119-test backend gate. The two native suites passed all 14 tests. |
| macOS after the Windows fix | 120 passed, two Windows-only skips in the 122-test backend gate. |
| Both hosts | 52 focused frontend tests per host, build, lint, packaging and scoped Chrome workflows passed. |

These are prior automated runs. The [remaining limits](SESSION_STAGE4_TASK4_ACCEPTANCE.md#remaining-acceptance-gaps-and-handoff) include unverified hardware, privileges, installation paths, expiry and crash/race cases. Windows ancestor junctions and extended paths retain conservative handling.

## Known Limitations / Not Yet Implemented

- **Windows exFAT is Source-only.** Keep Windows Sessions on NTFS. The original Mac and Windows workspaces retain a separate protected patch and remain off limits.
- **Private Sessions are planned.** A standard Session can retain paths, hashes, metadata and previews after a Source is offline. Use only non-sensitive fixtures for the [Windows test workflow](ROADMAP.md#windows-test-workflow).
- Remaining V1 work covers exact duplicate group sorting, side-by-side comparison, larger previews, Explorer reveal and end-to-end testing. General Library search is [deferred](ROADMAP.md#later-work).

## Future planning

The [V2 product draft](V2_PLAN.md) and [architecture assessment](V2_ARCHITECTURE.md) are available for review after V1. Model selection, People and set behavior, and PC-to-Mac processing remain proposals. No model or network trials have run.

## Development references

Use the dedicated `media-compare-dev` checkout on [main](https://github.com/topher6835/media-compare/tree/main). The recorded paths are `/Users/chris/Code/Personal/Projects/media-compare-dev` and `D:\Dev\projects\ai-projects\media-compare-dev`. Follow [AGENTS.md](../AGENTS.md) for review and Git approvals. The [architecture](ARCHITECTURE.md), [data model](DATA_MODEL.md) and [decisions](DECISIONS.md) describe implementation boundaries.
