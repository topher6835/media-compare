# V2 proposal — Similar images, people and sets

**Planning draft, December 26, 2026.** V1 remains active. The [release sequence](DECISIONS.md#product-release-sequence-2026-12-24) and [Variant fingerprint foundation](DECISIONS.md#approved-variant-matching-architecture-planned) are approved. The owner prefers scanning on Windows and evaluating the MacBook Pro for AI before considering the cloud. The workflow, models, service boundary, data movement and milestones below are recommendations for later review. No V2 implementation or transfer is authorized.

**Where to resume.** Follow [current status](STATUS.md#next-recommended-step) for V1. When the owner is ready for V2, start with the [first product decision](#decisions-to-revisit-with-the-owner) and the approved fingerprint scope. The [technology assessment](V2_ARCHITECTURE.md) covers model candidates, licensing, transfer controls, storage estimates and future experiments. Hardware benchmarks and network trials remain open.

## What the owner could do

Select a group of images from one or more Sources. Pick a photo and ask for other versions. Review the closest pairs side by side, see why they were suggested and open every exact copy from the existing Exact badge. Save a set of related shots. Later, optionally ask for visually related photos or photos containing a person the owner has labeled.

For example, a full-size JPEG and a renamed identical backup form one Exact set. A smaller export is a potential Variant. A shot taken one second later from the same position is a separate photograph that may belong in the same shoot. A picture of the same person a year later may belong under People alone. These distinctions keep a search for related photos from creating cleanup candidates.

| Question | Evidence | Proposed behavior |
| --- | --- | --- |
| Are the bytes the same? | Existing SHA-256 workflow | Keep V1 Exact counts, paths, missing history and physical action restrictions. |
| Is this another version of my photo? | Distinct trusted digests, perceptual fingerprints, later optional local feature checks | Show direct candidate pairs, including resized and recompressed exports. Never infer an original or keeper. |
| Which photos look similar? | Optional image vectors, also called embeddings | Rank neighbors of the selected photo. Similar scenes and poses can be different shots. |
| Who appears again? | Optional face detections and face vectors | Suggest unnamed face matches for owner review. A photo may contain multiple people. |
| Which shots belong together? | Owner selection, sequence clues and optional visual evidence | Suggest editable, overlapping sets. Explain the signals for each suggestion. |

## Proposed review workflow

1. Start with a bounded selection of 50–1,000 supported JPEG/PNG images. Keep every Source route visible. Summarize how many items are ready, already analyzed, unsupported, unavailable or awaiting access. Do not analyze the entire catalog on scan.
2. Run local fingerprints. Open one image and review a short ranked list with a reason such as “similar light and dark patterns” for grayscale hashes. Allow side-by-side review, **Confirm version**, **Different photo** and **Skip**. Skip leaves the pair undecided. A rejected pair stays dismissed for that content unless restored by the owner.
3. Reuse V1 comparison and preview controls where available. Show an Exact count and let the owner expand physical copies. Keep the dedicated Exact Duplicates page limited to exact results. A missing preview should leave the path and explanation accessible.
4. Allow saving a named collection, adding or removing a shot, splitting or merging sets and undoing a wrong assignment. Group edits change catalog organization only. Keep confirmed membership and exclusions independent of later model suggestions. Missing content retains history. Replacing bytes at a path does not transfer a label.
5. Offer optional deeper analysis only after showing the selected count, destination, type of data sent and which results will be saved. If the Mac is asleep, local work remains available. Provide an explicit resume action. Never switch providers automatically.

## Sets and people

**Proposed meaning of a set.** A collection of distinct shots the owner wants to review together, for example a shoot, burst, series or event. A saved analysis selection is the input. A suggested set is a possible result. A confirmed collection is the owner's organization. Evaluate the existing WorkingSet representation for saved membership before proposing another storage model.

Start with manual sets and suggestions from nearby numbered filenames within a folder. Show sequence gaps and avoid combining unrelated folders solely because counters repeat. Only add capture-time windows after a reliable capture-time reader exists. Current image metadata does not establish capture time. Copy time, modification time and missing time zones are poor substitutes. Later, compare visual neighbors within a proposed sequence and allow an explicit cross-Source search. A recurring person alone cannot establish an event. If sequence evidence is absent, leave grouping to the owner.

**People is optional and separately enabled.** Detect faces first. Present unnamed suggestions against owner-confirmed examples, with an unknown option. Let the owner name, correct, split, merge and forget labels. Keep low-quality and ambiguous detections unassigned. Do not automatically name people or let a chain of weak links combine identities. Preserve corrections through reanalysis and request review if a new detector cannot reliably map an old face. Define removal of labels, derived vectors, crops and backups before using personal media. No external identity lookup.

## Proposed delivery order

Start after Windows Explorer reveal, V1 packaging and testing, and owner review of actual V1 use. Each row has a separate stopping point. The first two deliver value without a network service.

| Step | Deliverable and stopping point | Evidence for review |
| --- | --- | --- |
| 1. Approved fingerprint foundation | Implement the frozen Variant V1.1 technical milestone inside product V2. Stop at persisted fingerprints. | Identical golden outputs on both hosts, compatible reuse on restart, and safe handling of changed, inaccessible, corrupt and unsupported files. No comparisons or UI. |
| 2. Find versions | Calibrate pair ranking offline, then add review of direct pairs in a selected collection. | Find known resized or recompressed exports. Show difficult false matches. Confirm that equal digests stay Exact and A–B plus B–C does not assert A–C. |
| 3. Build sets | Save manual membership and test simple sequence suggestions. | Split a burst, exclude a stray image, reuse a shot in two sets, reopen the Session and verify edits. Stop here if this handles the owner's collections. |
| 4. Evaluate the Mac | Compare a local Mac model on public fixtures with the fingerprint baseline. Test PC-to-Mac transfer only after separate approval. | Measure usefulness, total elapsed time, memory, bytes sent, interruption recovery and access restrictions. Reject the service if it adds little value. |
| 5. Expand visual search | Rank visually related photos and test crop verification separately if crops are a frequent miss. | Compare held-out results with step 2, including similar but distinct frames. Keep retrieval and version confirmation separate. |
| 6. Evaluate People | Review privacy and licensing, then test opt-in suggestions with permitted examples. | Measure missed faces and false merges. Verify unknown, correction, removal and restart behavior before deciding on inclusion. |

## How to decide whether results are useful

Build a small, labeled, non-sensitive collection before tuning. Include exact copies, exports at multiple scales and JPEG qualities, EXIF rotations, alpha, overlays, crops, adjacent frames, repeated backgrounds and unrelated lookalikes. Keep a separate holdout split by original photo or shoot. For People, use only permitted examples, including group shots, different lighting, pose and absent identities. Synthetic examples alone cannot establish real-world accuracy.

- **Versions and visual retrieval.** Record how often a known match appears in the first five suggestions, how many reviewed suggestions are correct, and which edits are missed. Report crops separately. Show raw counts and examples alongside rates. No uncalibrated percentages in the UI.
- **Sets.** Compare manual grouping time with suggested grouping plus corrections. Track unrelated shots added and related shots missed. Include two cameras with overlapping numbering and a series split across folders.
- **People.** Measure detection separately from identity grouping. Count false merges, missed matches and unknowns. Favor leaving a face unassigned over attaching the wrong name. Owner approval is required before choosing thresholds.
- **Regression.** Verify V1 exact counts, missing history, keeper decisions and original files remain intact before and after reanalysis, rejected suggestions, interrupted work and Session reopen.

## Decisions to revisit with the owner

Resolve one at a time, beginning after V1 use.

1. Should the first version search prioritize resized exports or significant crops? Use examples of real misses to decide whether crop work moves earlier.
2. Does “set” mean a shoot, a numbered series, a manually curated collection or something else? Which example should the first workflow handle?
3. Are visual neighbors or People more valuable after basic versions and sets? Is unnamed grouping sufficient?
4. May selected, reduced images leave the PC for the Mac? Which Sources must remain local? Treat faces and encrypted Sources separately.
5. What wait time and review burden are acceptable for a typical selection? Consider a cloud option only if the local Mac misses an explicit target.

Video stays in V3. Revisit frame sampling, timestamps and segment matching there. Image analysis provenance and review concepts may transfer, but matching frames alone cannot establish video equivalence.
