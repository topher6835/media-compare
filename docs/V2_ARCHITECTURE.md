# Proposed V2 architecture and technology assessment

**Research draft, December 26, 2026.** Read with the [product plan](V2_PLAN.md). The [approved foundation](DECISIONS.md#approved-variant-matching-architecture-planned) comes first. No service, network permission, model, schema change or cloud account is approved by this proposal. No throughput figures below are hardware measurements.

## Recommendation

Keep Windows in charge of scanning, the Session, comparisons and review. Begin with deterministic image fingerprints on the scanning host. Try the MacBook Pro as an optional calculator for image vectors only after measuring where fingerprints fall short. A vector is a compact list of numbers that allows the PC to rank images by visual similarity. Neither a chat model nor an always-connected Mac is required for the initial workflow.

The available Apple Silicon Mac is a candidate for a small vision encoder. Verify available memory and acceleration at trial time. No PC GPU, VRAM, RAM or CPU inventory was verified. The [Windows workload](WINDOWS_WORKLOAD_2026_12_25.md#native-assignment-experiment) measured application stages, not AI capacity. Omit Windows model deployment planning unless actual hardware and demand warrant it. macOS must still support ordinary local scanning and deterministic analysis.

| Runs on the catalog host | Optional Mac process | Stays out of the first experiment |
| --- | --- | --- |
| Java scanner, protected reads, SHA-256, fingerprints, selection, comparison, SQLite writes, review | One explicitly selected model, bounded input decoding, inference, validated output shape | Shared folders, remote database access, public endpoints, cloud failover, remote exFAT reads, personal photos |

## Fit with the existing application

- Keep the [modular monolith](DECISIONS.md#architecture) through fingerprinting and pair review. The proposed Mac process is a later architectural decision. The browser continues using the local manager. Keep the manager, catalog HTTP API, credentials and SQLite files on the catalog host. No network mounts, second catalog writer, broker, Docker requirement or shared queue.
- Begin with the bounded image input and orientation handling in `SmallThumbnailRenderer` and `JpegExifOrientation`. Share safe pixel handling where suitable. A cached 320-pixel thumbnail may be missing, outdated or processed differently. Define fingerprint normalization independently of display previews.
- Follow the existing metadata candidate and publication pattern. Use current trusted occurrences and [AnalysisRecord identity](DATA_MODEL.md#analysis_record). A compatibility key includes content, analysis type, analyzer version and exact configuration. Preserve old versions. A failed or stale attempt cannot supply a reusable result.
- V8 supports [canonical pair evidence](DATA_MODEL.md#media_relationship-added-by-v8). The Java `MediaRelationshipType` enum does not yet contain `VARIANT`. Introduce it only at the approved publication step, with corresponding validation and explicit definition selection. `MediaLibraryRelationshipPolicy` currently accepts only EXACT. Keep Variant pairs out of the connected-component projection.
- [WorkingSet membership](DATA_MODEL.md#working_set_content) can reference content across paths. Evaluate it for a saved collection. It does not by itself record suggestions, exclusions or face corrections. Keep generated observations, recomputable rankings and human decisions separate. Defer schema changes until the first concrete workflow requires them.

## Local fingerprint and pair workflow

1. Enumerate selected ContentRecords in bounded pages. Reuse a matching completed result only after validating its format and provenance. Choose a current trusted occurrence for new reads. Skip inaccessible items with a visible reason. Require verified bytes, revalidate before publication and release resources on interruption.
2. Implement the frozen JPEG/PNG foundation. Specify orientation, color conversion, alpha background, grayscale formula, resizing, rounding, transform, bit order and tie rules in a versioned definition. Store one 64-bit pHash and one 64-bit dHash as fixed-width lowercase hex in strict result JSON. Golden fixtures should include flat fields, odd dimensions, transparency, EXIF orientations and near ties. Stop here for the first implementation review.
3. In a later task, compare compatible fingerprints with separate Hamming distances. Keep pairs with valid unequal SHA-256 digests eligible for Variant review. Equal digests stay Exact. Missing or contradictory evidence blocks a claim. Rank direct neighbors of an anchor image. Test cutoffs on holdout examples before deciding a matching rule. Keep confidence unset without calibration.
4. Distinguish suggestions from accepted relationships. Use a canonical pair, both distances and the exact matcher configuration for any published Variant. Never infer lineage or automatically add neighbors of neighbors. Store human corrections independently so a new matcher can regenerate suggestions without undoing the owner's choices.
5. Reuse completed analysis across repeated selections of the same ContentRecord. Overlapping Sources already share physical identity where proven. For identical bytes in distinct records, collapse redundant display and candidate work only where safe. Do not merge identities or copy analysis rows across records. A future one-per-digest inference optimization needs a separate decision on proof, attribution and reuse.

## Proposed data boundaries

Keep compact fingerprint results in the existing analysis JSON. When a model is selected, evaluate a typed result keyed to its analysis record for vectors and face observations. Record model revision, weight checksum, provider, preprocessing, pooling, precision, normalization, dimensions and distance metric. Keep vector spaces separate until compatibility is demonstrated. Match thresholds belong to the matcher so changing them need not rerun the encoder.

Keep human decisions in the owning Session. A decision about two versions refers to the content pair. A person's label refers to a reviewed face observation, and a confirmed set refers to content membership. Never replace any of these with raw model output. Recomputable indexes should be disposable and rebuildable from valid results. No schema or vector database is selected here.

## Model and runtime comparison

These are candidates to evaluate. The license labels describe the linked projects or checkpoints. Before adoption, record the exact weight revision, checksum, model terms, runtime and distribution dependencies, and confirm the intended use. No weights were downloaded.

| Candidate | Use and trade-off | Recommendation |
| --- | --- | --- |
| Planned Java pHash and dHash | Very small deterministic signatures. Broad scene similarity and heavy crops need separate evaluation. | Start here for resized or recompressed versions. No AI service. |
| [DINOv2 Small](https://huggingface.co/facebook/dinov2-small) | Image features, checkpoint labeled Apache-2.0. [Configuration](https://huggingface.co/facebook/dinov2-small/blob/main/config.json) has width 384. [Default preprocessing](https://huggingface.co/facebook/dinov2-small/blob/main/preprocessor_config.json) includes a center crop, which may remove useful edge details. | First Mac experiment. Compare normalized class-token vectors by cosine similarity. Test off-center subjects and wide shots. Similarity alone cannot confirm a Variant. |
| [SigLIP 2 Base, 224](https://huggingface.co/google/siglip2-base-patch16-224) | Apache-2.0 model card. Supports image and text retrieval. Adds value if the owner wants text queries or theme-based results. | Alternative to benchmark on the same holdout if the first model misses relevant scenes. Keep its vectors in a separate space. |
| [ORB](https://docs.opencv.org/4.x/d1/d89/tutorial_py_orb.html) with [geometric verification](https://docs.opencv.org/4.x/d1/de0/tutorial_py_feature_homography.html) | Match distinctive local points and check spatial agreement on a small shortlist. Low texture and repeated patterns can mislead. | Test later for crops. Require spread across the overlap. Include logos and repeated backgrounds as negatives. No OpenCV dependency in the frozen foundation. |
| OpenCV [YuNet](https://github.com/opencv/opencv_zoo/tree/main/models/face_detection_yunet) and [SFace](https://github.com/opencv/opencv_zoo/tree/main/models/face_recognition_sface) | Model directories list MIT and Apache-2.0 respectively. [OpenCV's example](https://docs.opencv.org/4.x/d0/dd4/tutorial_dnn_face.html) separates detection, alignment and comparison. | Later opt-in face experiment. Test small faces before setting input size. Keep detector, alignment and face model versions distinct. |
| [InsightFace pretrained models](https://github.com/deepinsight/insightface#license) | The repository distinguishes MIT code from supplied models restricted to non-commercial research. | Exclude from the default shortlist. Do not assume personal app use qualifies. |

Use a small Mac-only evaluation harness first. [Apple's PyTorch Metal backend](https://developer.apple.com/metal/pytorch/) is the first acceleration candidate. Check actual operation support, compare with a CPU reference on the Mac and report fallback, numerical drift and ranking changes. Pin the processor and model, use reviewed local weights and [offline loading](https://huggingface.co/docs/transformers/en/installation#offline-mode). Test with outbound access blocked. Consider [ONNX Runtime Core ML](https://onnxruntime.ai/docs/execution-providers/CoreML-ExecutionProvider.html) only if deployment or measured runtime warrants conversion and equivalence tests. Avoid maintaining two runtimes initially.

For People, keep detection boxes in a documented oriented coordinate system. Associate face vectors with a particular detection and model space. Store owner labels separately on the PC. [NIST's face evaluation](https://pages.nist.gov/frvt/html/frvt_demographics.html) highlights variation in error rates and image quality. Test the chosen model with varied examples. Published thresholds from another dataset do not qualify this application.

## Keep scanning responsive

Give the existing PC scan, hashing and metadata work priority. Offer visual analysis as a separate action after the selected scan has settled. A model outage must never fail an indexing Job. Start with one reduced image at a time and no queue of decoded images. If a new scan begins, pause additional reads and sends. Allow a bounded in-flight result to finish only if its evidence still matches. Recheck the selection and skip compatible completed records on resume.

Measure PC time spent reading, verifying, resizing and encoding separately from Mac inference. The first optimization to try if transfer dominates is a smaller input, checked against the same labeled images. If PC preparation dominates, narrow the selection or keep the work scheduled after indexing. A faster Mac cannot eliminate Source reads on Windows.

## Optional PC-to-Mac trial

First run a disposable Mac-only benchmark with public images already on the Mac. Only a useful improvement justifies a service. For a second trial, use a dedicated set of non-sensitive NTFS fixtures. Neither stage needs access to an existing personal Session.

```text
Windows PC                                  MacBook Pro
Browser -> loopback Java catalog
              |-- Session database
              |-- validated local read
              |-- reduced pixels ---------> private HTTPS -> loopback model
              |<-- request ID + vector --------------------------|
              |-- validate and commit locally
              |-- rank candidates and display results
```

### Connection and trust

- Evaluate [Tailscale Serve](https://tailscale.com/docs/features/tailscale-serve) to proxy one Mac loopback port to a private HTTPS endpoint. Keep Funnel off. Never publish a directory or the catalog. Serve requires HTTPS setup. [Certificate transparency](https://tailscale.com/docs/how-to/set-up-https-certificates) exposes certificate hostnames publicly. Review the name and get permission before enabling it.
- Restrict [network grants](https://tailscale.com/docs/features/access-control/grants) to the intended PC and Mac service port. Check existing broad rules and test denial from another device. Verify HTTPS for the configured host, reject redirects and require a separate revocable application credential held outside the repository, browser and Session. Never send a catalog credential. A tailnet connection alone does not convey consent to analyze a Source.
- [Connection types](https://tailscale.com/docs/reference/connection-types) include direct and encrypted relay paths. Check the actual path during a test with `tailscale status` or `tailscale ping`. Measure direct and relayed runs separately when available. A relay transports encrypted traffic. Cloud inference would disclose input to a provider. Decide whether relay use is acceptable before a real run.
- Require an explicit start and show the destination, model version, item count and ability to cancel. Do not enable an always-on service, wake the Mac or change power settings as part of planning.

### One request from selection to commit

1. **Check readiness first.** A capability check returns protocol version, fixed model identity, preprocessing version, accepted dimensions and output size. Reject mismatches before reading media. Begin with one image in flight. Measure before introducing batches.
2. **Prepare on the PC.** Check the selected Session and Source, active membership, revisions, current content and approved input scope. Use a bounded, verified read. For the pilot, compare against the selected trusted digest using the same opened bytes as decoding. Fail on changed evidence, including a same-size replacement with preserved timestamps. Normalize orientation once and produce a bounded RGB image without EXIF, filenames, folder names, GPS or embedded thumbnails. Test the transfer encoding against the local reference for quality changes. Pixels can still identify people or places.
3. **Release before transport.** Finish local checks, close file handles and release database transactions before any network wait. Recheck consent and cancellation at dispatch. Send an opaque attempt ID, approved task and model revision, pixel format, dimensions and bounded payload. Keep the mapping to Session, content and revisions on the PC. No arbitrary path, URL, prompt, script, model download or callback is accepted.
4. **Compute on the Mac.** Authenticate, enforce byte, pixel, time and concurrency limits and reject malformed input. Process in memory with a fixed local model. Return the request ID, model and preprocessing identities, typed result and timing. Keep payloads, vectors and names out of logs and application caches. Drop buffers after completion or cancellation. This does not guarantee removal from OS swap, crash reports or backups.
5. **Validate on the PC.** Check attempt, active Session, selection, consent, content and Source revisions again. Validate exact output dimensions, finite values and nonzero norm. For future faces also check bounds and cap detections. Reject stale or mismatched responses. Write only the compatible result in a short local transaction. No remote response may authorize a file action or create a keeper decision.

### Cancellation, restart and privacy

| Event | Expected behavior |
| --- | --- |
| Mac asleep, network lost or queue full | Stop dispatch after a bounded timeout. Show progress and leave outstanding items resumable. Continue ordinary scanning and exact review. |
| Response lost, duplicated or late | A retry may recompute an image. Admit at most one compatible completed artifact. Ignore superseded attempts and completed work. |
| Session closed, Source released, item changed or user cancels | Stop new sends, cancel outstanding requests where possible, discard late responses and clear temporary input. Already transmitted data cannot be recalled. Never replay against another Session. |
| Application restarted | Reconstruct outstanding work from saved selection and compatible completed records after explicit resume. Reacquire current access. Never persist pending image payloads, transient grants or credentials in job state. |
| Model or preprocessing changes | Create a separate analysis identity and vector space. Never mix spaces or silently relabel prior results. Reanalysis is explicit and preserves owner decisions. |

The initial NTFS pilot excludes exFAT. Enforce the selected route and Source policy even when an identical file exists elsewhere. Never switch to a different Source to bypass the approved selection. The [protected read path](ARCHITECTURE.md#implemented-protected-content-reads-and-asynchronous-ownership-slice-5) and `ExfatProtectedOriginalAccess` use scoped access and separately verified publication. Current later-read owners cover metadata and thumbnails. A new analysis operation needs its own reviewed authorization, cancellation and publication rules even for local fingerprints. Never borrow a thumbnail grant, transmit inside the decoder or publication callback, or carry a verified-read proof across a network wait. A future remote design must demonstrate revocation and clean dismount with active work. Until then, leave remote exFAT input disabled, including cached derivatives.

Use disposable, non-sensitive media only. Before any sensitive collection, address [Private Sessions](DECISIONS.md#private-sessions) on every participating host. Treat vectors, face locations, labels, search history and derived images as sensitive. Keep remote processing disabled for Private Sessions pending separate qualification. Explicitly define consent, retention, removal and backup behavior for People.

### Cloud option

Keep cloud disabled. If the Mac cannot meet an owner-defined need, compare a small public fixture against one hosted [Google image embedding service](https://docs.cloud.google.com/vertex-ai/generative-ai/docs/embeddings/get-multimodal-embeddings). Review the specific endpoint, region, [retention conditions](https://docs.cloud.google.com/vertex-ai/generative-ai/docs/data-governance), billing unit, rate limits and deletion behavior at that time. Require explicit provider and batch approval with a spending cap. Exclude faces, private and encrypted Sources from this evaluation. A hosted model change requires a new vector space. No automated fallback.

## Sizing and evaluation

These are arithmetic scenarios for deciding what to measure. They exclude database overhead, retries, cached previews and additional model versions.

| Selected records | Unordered pairs | 384 float32 values per image | Transfer at an assumed 100 KiB per image |
| ---: | ---: | ---: | ---: |
| 1,000 | 499,500 | 1.46 MiB | 97.66 MiB |
| 10,000 | 49,995,000 | 14.65 MiB | 976.56 MiB |
| 100,000 | 4,999,950,000 | 146.48 MiB | 9.54 GiB |

Two raw 64-bit fingerprints take 16 bytes before hex encoding and metadata. A 384-value float32 vector takes 1,536 bytes in binary. The table assumes compressed transfers. Raw 224 × 224 RGB alone takes 150,528 bytes. At 100 KiB per image, 1,000 images need at least 41 seconds at 20 Mbit/s or 8.2 seconds at 100 Mbit/s for payload alone. Add decode, round trips, inference and publication. Running a Mac service for tiny hashes would add avoidable transport.

For 50–1,000 records, stream fingerprint comparisons and retain only useful results. For larger libraries, begin with a selected anchor against compatible vectors in bounded blocks. Reuse unchanged analyses and compare new items against scoped candidates. Keep a small ranked shortlist per query. Avoid storing every pair. Consider an approximate index only after measuring latency, memory, rebuild cost and recall against an exhaustive sample.

## Future evaluation tasks

Estimates are planning ranges for separate authorized sessions using Astra 6.3 at high effort. They exclude setup surprises, model download time, manual labeling and independent review. The experiments can span multiple hours. Stop for review after each result.

| Machine and task | Estimated time | Decision evidence |
| --- | --- | --- |
| Mac, offline vision trial after the local baseline | 1–3 hours | Compare fingerprints and DINOv2 on the same labeled images. Record cold load, warm throughput, peak memory, CPU fallback, top-five hits, incorrect suggestions and crop misses. Skip networking if review does not improve. |
| PC and Mac, isolated transfer trial | 2–4 hours | Start with 50 public fixtures. Advance to 1,000 only after correctness. Measure PC decode time, bytes sent, actual route, median and 95th percentile latency, sustained throughput and total elapsed time. Check scan responsiveness with and without inference. |
| PC and Mac, interruption and privacy checks | 1–2 hours | Test an unauthorized client, wrong model, invalid result, Mac sleep, network loss, cancel, Session switch or close, restart and a changed file. Verify no stale publications, duplicate artifacts, automatic cloud calls or content logs. |

Manual work includes approving any installation and network configuration, selecting allowed fixtures, reviewing suggestions and confirming acceptable wait times. Record skipped scenarios explicitly. A Mac-only benchmark cannot establish PC-to-Mac performance.

**Adoption decision.** Compare useful matches per minute of owner review against the local baseline. Proceed only if the additional matches justify the measured transfer and setup costs and the safety checks pass. Otherwise keep the local workflow. No standing AI infrastructure is needed to finish V1 or the first V2 milestone.

**Resume after a partial trial.** Save a short report in the authorized development checkout with the baseline, fixture manifest identifier, model and preprocessing revisions, last completed stage, observed metrics, failed or skipped checks and next experiment. Exclude personal images, credentials, machine addresses and per-image results. Reuse compatible evidence after a restart. Reconfirm permissions and device state before sending any further material.
