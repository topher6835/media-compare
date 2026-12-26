# Windows image workload, December 25, 2026

At `fc9b8b2d3afbbb4ee5143a751bedc4969cf3a016`, the 300-file run finished in **4 min 11 s**. All 60 expected exact pairs were found. The largest measured delays were processing each file and publishing new thumbnails. The Library returned existing results quickly at this size.

## Method and scope

Each run used a new disposable NTFS Session and a separate generated Source on D: with subfolders excluded. The managed catalog used Java 21 and the production frontend in headless Edge at 1366 × 768. The temporary launcher started and closed the management server. The harness registered, prepared and analyzed through the UI. No application code or database settings were changed.

The pilot contained 15 images (3 pairs). The larger folder held 225 JPEG and 75 PNG files totaling 203,346,925 bytes. A seeded generator produced RGB gradients with noise at 960 × 720, 1280 × 960 and 1920 × 1440. Copies of 60 of the 240 distinct images made 60 pairs and 180 singletons. These are synthetic files on one PC. Camera originals, recursive trees, macOS, mounted media and collections above the 500-item group scan batch were outside this run.

## Indexing and memory

| Elapsed seconds | 15 files | 300 files |
| --- | ---: | ---: |
| Discovery | 1.97 | 9.02 |
| Reconciliation | 0.81 | 0.83 |
| Content assignment | 3.82 | 59.44 |
| SHA-256 hashing | 5.48 | 88.90 |
| Image metadata | 4.94 | 89.26 |
| Analyze Source to visible completion | 20.22 | 250.62 |

Stage times come from the catalog's recorded timestamps. The total includes admission, transitions and browser polling. In the earlier 300-file reload check, discovery took 9.25 s, reconciliation 0.98 s and assignment 88.83 s. The harness allowed roughly 90 s to observe the metadata Job. Its retained catalog shows hashing started but never finished. That earlier collection used tiny PNGs and the check ended before metadata. The completed run here allowed more time. The earlier timeout alone provides no evidence of a deadlock.

The catalog JVM's Windows working set was sampled about once a second, excluding Edge and the manager. For 300 files it was 218 MiB before Analyze, reached 309 MiB during analysis and 542 MiB during browsing. Windows reported a 547 MiB peak working set and the largest sampled private allocation was 628 MiB. The pilot peaked at 276 MiB working set. The larger run included Java Flight Recorder from discovery onward. A single short browsing session cannot establish long-term memory growth.

## Library and duplicates

Three sequential traversals used the managed HTTP endpoints with 50 results per page before scheduling previews. Times include loopback transport and JSON parsing. Later-page medians pool pages two onward across all three traversals.

| View | Results | First page in each pass (ms) | Later pages, median (ms) |
| --- | ---: | ---: | ---: |
| Library Items | 300 | 92, 35, 20 | 32 |
| Library Groups | 240 | 146, 78, 57 | 67 |
| Exact Duplicates | 60 | 50, 33, 34 | 24 |

Each traversal returned the expected number of distinct keys. All 60 exact groups had two present occurrences. Independent SHA-256 counts over the fixtures matched the stored digest counts. All 300 metadata results were available. Both catalogs passed SQLite integrity and foreign-key checks after normal shutdown.

The browser then loaded the grid with warm API reads and an empty thumbnail cache. Times below include polling for rendered cards and loaded images in the viewport. Request counts include a short settling period.

| Edge action | Grid visible | All visible images loaded | Page reads |
| --- | ---: | ---: | ---: |
| Open Items | 78 ms | 12 in 11.13 s | 12 |
| Load more and scroll into page two | 64 ms to 100 cards | 18 in 16.18 s | 19 |
| Open Groups with cached previews | 111 ms | 12 in 112 ms | 1 |
| Scroll to uncached Groups cards | Already loaded | 18 in 15.12 s | 14 |
| Return to Items | 63 ms | 12 in 64 ms | 1 |

The larger catalog published 48 preview assets. Each uncached viewport sent one scheduling request. The Groups scroll triggered 14 group reads lasting 49–313 ms each. Each group read rebuilds the exact graph, then projects current items. Both graph creation and exact-set lookup validate integrity. A separate JVM called `ExactDuplicateRepository.validateIntegrity()` against the closed 300-file catalog in read-only mode. After five warmups, 31 checks took 2.62–2.99 ms each (median 2.69 ms). This isolates validation cost and excludes graph construction and item projection.

## What to investigate first

On the indexing worker, 373 of 382 sampled assignment stacks included a commit, as did 432 of 680 hashing stacks. On the metadata worker the count was 447 of 683 and on the thumbnail worker 106 of 290. These are counts of Java Flight Recorder execution and native method samples, not elapsed-time percentages. Windows path checks were also common during hashing, metadata and preview work.

A separate disposable SQLite database on the same drive used the application's JDBC driver with DELETE journaling and FULL synchronization. Each of four runs inserted 30 small rows into a simple table. In order, one row per commit took 7.53 s, ten per commit took 0.62 s and 0.76 s, and one per commit took 7.12 s. This isolates commit overhead. It does not predict the application's speedup.

**Recommended experiment for owner review.** Compare the current per-file native content assignment transaction with a small bounded batch on the same fixture. Keep durability settings and per-candidate authority checks. Verify stale candidates, rollback, interruption, recovery and exact membership before considering adoption. Measure thumbnail publication and repeated refresh separately. Retain integrity checks and defer group query changes until larger workloads show a need.

## Native assignment experiment

The local experiment based on `535703f7d583885ed8327cf5d676c2df9a333b69` repeated the 300-file folder-only run with freshly compiled classes, a new NTFS Session and the same generated files and managed Edge workflow. Native assignment used up to ten candidates per transaction. SQLite durability, hashing and metadata settings were unchanged.

| Seconds | One file per commit | Up to ten files per commit |
| --- | ---: | ---: |
| Discovery | 9.02 | 10.51 |
| Reconciliation | 0.83 | 0.30 |
| Content assignment | 59.44 | 6.80 |
| SHA-256 hashing | 88.90 | 91.15 |
| Image metadata | 89.26 | 92.19 |
| Analyze Source to visible completion | 250.62 | 205.38 |

Assignment took 89% less time. The whole run took 45.24 seconds less (18%). This is one comparison on one PC. The measurements do not establish an optimal batch size or predict other volumes. Hashing and metadata still accounted for most elapsed time.

Both Jobs completed. Assignment reported 300 assigned and zero skipped. The Library returned 300 items and 240 groups. Exact Duplicates returned 60 distinct pairs. Read-only SQLite checks found 300 memberships, 300 FileEntries with distinct content associations, 300 ContentRecords and 300 hashes. All relative paths matched independently computed SHA-256 digests for the generated files. Integrity and foreign-key checks passed.

Three Windows tests used real NTFS folders, in-memory SQLite and controlled worker execution. A stale second observation rolled back its insert and the other two candidates were assigned individually. A mismatched Source revision failed the stage and left no content rows. Interrupting after the twelfth attachment retained ten committed records. The worker recorded the interruption and a new scan finished with twelve records and twelve hashes.

Four existing Windows NTFS execution tests passed. The focused Slice 4 exFAT suites passed 71 tests without mounted media. The indexing API and membership suites had four passes combined. Across the focused suites, 32 platform-dependent tests were skipped, including the three macOS assignment checks. The full backend suite, process crash recovery, competing writer latency and mounted exFAT operation were outside this experiment.
