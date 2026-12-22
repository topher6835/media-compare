# Status

## Current State

**Stage 4 remains incomplete.** The creation-history correction is implemented and tested locally on macOS against approved, pushed `main` baseline `e11a3051e775c15e4dbb162b440cfd8e8644485d`. This checkpoint records the uncommitted implementation before independent review. Native Windows verification and final manual acceptance remain outstanding.

The nested Session safety correction, including the `session.json` directory follow-up, was independently reviewed and pushed in `f8edb72`.

Session Startup and Management Stages 1–3 and all four Stage 4 tasks have passed their separate review and Git steps. The Windows Unicode startup fix reached `main` in [72d7806](https://github.com/topher6835/media-compare/commit/72d780632dccbff352ea5114ce55af09e0b154b1). The macOS verification report followed in `9487ce6`. Earlier task-time Git states are [archived](STATUS_HISTORY.md).

## Next Recommended Step

**Verify both [Session corrections](ROADMAP.md#review-findings) on native Windows** after independent review and the separate Git approvals for the creation-history change. Use disposable NTFS fixtures and check initial recovery separately from a history outage after attachment.

## What Currently Works

- Create or open independent Session folders in the browser. One supervised catalog runs at a time. New supports collision handling, progress, refresh recovery and explicit opening retries.
- Register and prepare local APFS Sources on macOS or NTFS Sources on Windows. Index recursively or scan only the selected folder. Overlapping Sources can share a physical file entry.
- Review SHA-256 matches, image metadata, JPEG/PNG thumbnails, Library Items and Groups, exact-copy details and read-only cleanup checks. macOS has Finder reveal. Cleanup plans are transient and never authorize changes to originals.

## Validation and remaining work

**Creation history (macOS).** Before correction, a simulated discovery outage unmounted the attached Library in Chrome. A separate unit test showed restored discovery could bypass the manual Open launch check. After correction, 53 focused frontend tests, build, lint, offline JAR packaging and `frontend/tests/sessionManagement.acceptance.mjs` passed. With discovery blocked, the Library stayed mounted and Sources loaded real data. Reload waited for discovery and recovered without replay. Simulated management failure and stale launch status blocked access, as did real child exit. These automated checks do not establish owner acceptance.

**Nested Sessions.** December 21, 2026 macOS fixtures reproduced both creation paths and successful outer deletion with idle and owned inner catalogs before correction. The corrected CLI and New reject nesting and CLI deletion checks the full managed cache under ownership. Existing Open remains available. See [recovery guidance](../README.md#nested-sessions).

Follow-up on macOS reproduced blocked sibling creation and partial CLI and New directories named `session.json`. Creation now allows verified ordinary directories at that name. Cache deletion remains conservative. All 67 tests in `SessionTests`, `SessionCreationServiceTests` and `SessionCreationOperationsTests` passed with no skips.

Before this follow-up, focused offline backend validation including loopback management HTTP, startup, ownership, filesystem and Source isolation passed 92 of 93 tests with zero failures or errors. The real Windows NTFS file check skipped. Verify nesting, locked inner catalogs and reparse routes on native Windows before acceptance. Windows simulations do not qualify NTFS. Those backend runs did not exercise the browser.

The [Stage 4 report](SESSION_STAGE4_TASK4_ACCEPTANCE.md) retains initial failures, corrections, commands, skipped cases and the distinction between real execution and simulated transport faults.

| Recorded focused checks | Result |
| --- | --- |
| Windows after correction | 104 passed, 15 skipped in the 119-test backend gate. The two native suites passed all 14 tests. |
| macOS after the Windows fix | 120 passed, two Windows-only skips in the 122-test backend gate. |
| Both hosts | 52 focused frontend tests per host, build, lint, packaging and scoped Chrome workflows passed. |

These are prior runs. Final acceptance still needs manual browser checks and an owner decision on [remaining gaps](SESSION_STAGE4_TASK4_ACCEPTANCE.md#remaining-acceptance-gaps-and-handoff), including Windows ancestor junctions and extended paths. Keep current conservative behavior until decided. Unverified hardware, privileges, installation paths, expiry and crash/race cases remain unverified.

## Known Limitations / Not Yet Implemented

- **Windows exFAT/VeraCrypt Sources are a V1 priority.** Slice 6 integration is committed, production access remains disabled and approval is outstanding. Start from the [remaining acceptance gates](WINDOWS_EXFAT_SLICE6_PRODUCTION_ACCEPTANCE.md#mandatory-remaining-gates-and-evidence-gaps). The original Mac and Windows workspaces contain a reported protected 11-file activation/test patch. Leave those workspaces untouched and keep the patch out of general development.
- **Private Sessions are planned.** A standard Session can retain paths, hashes, metadata and previews after a Source is offline. Use only non-sensitive fixtures for the [Windows test workflow](ROADMAP.md#windows-test-workflow).
- Recents, in-app switching and Session deletion UI, Library search and filters, side-by-side comparison, larger previews, Windows Explorer reveal, durable video analysis, Variant and semantic matching, and destructive media cleanup remain open. See the [roadmap](ROADMAP.md).

## Development references

Use the dedicated `media-compare-dev` checkout on [main](https://github.com/topher6835/media-compare/tree/main). The recorded paths are `/Users/chris/Code/Personal/Projects/media-compare-dev` and `D:\Dev\projects\ai-projects\media-compare-dev`. Follow [AGENTS.md](../AGENTS.md) for review and Git approvals. The [architecture](ARCHITECTURE.md), [data model](DATA_MODEL.md) and [decisions](DECISIONS.md) describe implementation boundaries.
