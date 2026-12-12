# Media Compare roadmap

The V1 goal is to compare images across local folders and a manually mounted Windows VeraCrypt/exFAT Source, review exact duplicates and keep originals safe. macOS and Windows remain supported. See [current status](STATUS.md) for the single next action. Each implementation or activation requires separate authorization.

## V1 priorities

| Order | Milestone | What to demonstrate |
| --- | --- | --- |
| 1 | Finish Stage 4 | Resolve the two Session findings below. Manually check browser launch, keyboard navigation, New, Open, refresh and data-preserving reopen on macOS and Windows. Record remaining limits and obtain owner acceptance. |
| 2 | Complete Windows exFAT Source qualification | Reconcile past evidence, close the remaining Slice 6 gates, review the activation separately and obtain production approval. |
| 3 | Simplify Session and Source selection | Make folder selection easy for users registering Sources. Complete essential Session management, including Recents and safe switching. Keep removing a history entry separate from deleting a Session. Review deletion UI separately. |
| 4 | Check realistic workloads | Prevent duplicate metadata jobs after refreshing a limited scan. Measure indexing, memory, thumbnail refresh and first and subsequent Library pages with representative disposable collections. Use measurements to target changes. |
| 5 | Find and compare images | Deliver Library search, sorting and filtering, then group detail and side-by-side comparison, followed by larger previews and gallery navigation. |
| 6 | Windows integration and V1 testing | Add Explorer reveal for supported Sources, verify packaging and exercise the end-to-end workflow on Windows. Repeat relevant macOS regression checks. Keep exFAT physical-action restrictions. |

Before V1 sign-off, demonstrate that a user can choose a Session, index test images across supported drives, find known exact copies, inspect them side by side and reopen the catalog with results intact. Record platform limits and unresolved findings for owner review. A passing V1 workflow does not establish privacy protection.

## Windows test workflow

Use a dedicated folder of non-sensitive test images on the existing manually mounted VeraCrypt/exFAT volume and disposable comparison copies on local NTFS. Register only the test folders. Keep a temporary standard Session on local NTFS outside all Sources. **That Session can retain filenames, paths, hashes, metadata and thumbnails after dismount.** Keep fixture paths non-sensitive too.

Production exFAT access remains disabled. For separately authorized testing, follow the [Slice 6 checkpoint](WINDOWS_EXFAT_SLICE6_PRODUCTION_ACCEPTANCE.md) and [approved plan](WINDOWS_EXFAT_IMPLEMENTATION_PLAN.md). Reuse valid idle remount and automated evidence. Start with release during active work and prove native handle closure. Reconcile overlap, interrupted work, separation and alias checks, physical-action denial and browser feedback before activation approval.

The user mounts and dismounts VeraCrypt manually. Media Compare releases its own access only. Close the Session and confirm work and handles have drained before normal dismount. Never force a dismount for testing. A mounted drive alone grants no Source authority.

## Review findings

These are open findings from the December 2026 review. Proposed checks below have not been completed.

| Priority | Evidence and follow-up |
| --- | --- |
| First, prevent Session loss | Code inspection found that a second Session can be placed under another Session's cache. CLI deletion recursively removes that tree. Verify with disposable fixtures, prevent unsafe creation and refuse unsafe deletion before mutation. |
| Before Stage 4 acceptance | A simulated creation-discovery failure blocked an already attached healthy catalog. Keep the same live catalog usable through a history-only outage. Continue blocking stale launches and automatic replay. Test initial recovery and post-attachment outages separately. |
| Assess early | Windows qualification reported four high-severity npm findings. Reassess the locked dependency tree, distinguish build and runtime exposure and review targeted changes before packaging. |
| Before scale testing | An isolated simulation showed a fresh document can request another metadata job for a completed limited scan. Test reload during and after the job. Preserve the exact scan scope and explicit retry behavior. |
| During scale testing | Group pages rebuild the selected graph and scan eligible items in 500-item batches. Measure repeated integrity queries and thumbnail-triggered refresh before choosing an optimization. Preserve correct membership and counts. |
| Before any destructive cleanup | APFS/NTFS hash reuse can miss changes with identical size and modification time. Evaluate explicit full rehash. Preserve live preflight hashing and require fresh checks immediately before any future mutation. |

## Later work

- [Private Sessions](DECISIONS.md#private-sessions) are a separate privacy milestone. Defer implementation and comprehensive Windows validation during non-sensitive qualification. Revisit before using sensitive media.
- After Windows V1 testing, resume the [Variant fingerprint foundation](DECISIONS.md#approved-variant-matching-architecture-planned), then plan visual comparison rules. Keep semantic and AI matching separate.
- macOS exFAT support, exFAT Session storage, durable video analysis and destructive cleanup remain outside the current work. No automatic VeraCrypt control is planned.
