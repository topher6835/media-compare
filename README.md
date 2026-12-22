# Media Compare

Media Compare is a local application for cataloging files, browsing images and reviewing exact duplicates across folders. Choose **New Session** or **Open Existing Session** at startup. You can keep multiple Session folders and run one catalog at a time. The Sources page runs indexing and image metadata analysis. Images remain visible when metadata or thumbnails are unavailable. Cleanup planning and checks are read-only.

See [current status](docs/STATUS.md) for supported workflows and [the roadmap](docs/ROADMAP.md) for V1 priorities.

**Keep Sessions separate.** Use sibling folders outside your Sources. Never put another Session or personal files inside a Session's `cache` folder. The CLI deletion command removes that entire tree.

**Standard Sessions retain data.** Dismounting a Source can leave filenames, paths, hashes, metadata and thumbnails readable in the catalog and cache. Private Sessions are planned. Use only non-sensitive test images for Windows VeraCrypt qualification.

## Stack

- Backend: Java 21, Spring Boot 4.1.1, Maven, Spring JDBC, Flyway, and SQLite
- Frontend: React, TypeScript, Vite, React Router, and ESLint
- Integration direction: Java NIO, FFmpeg/ffprobe, REST APIs, Server-Sent Events (SSE), and pluggable local/cloud AI providers

## Repository Structure

- `backend/` — independent Java management entry point, Spring Boot catalog application, Maven wrapper, local data directory, and Flyway migrations
- `frontend/` — React and TypeScript application built with Vite
- `docs/` — architecture, data model, decisions, and current project status
- `AGENTS.md` — repository operating guidance for AI agents

## Prerequisites

- Java 21
- Node.js and npm

Maven does not need to be installed separately because the backend includes Maven wrappers for macOS/Linux and Windows. The bounded ffprobe runner exists but is not yet connected to durable video analysis, so ffprobe is not required for the current indexing and image-metadata workflows. When the runner is exercised, it uses an absolute path supplied through the optional `media-compare.ffprobe.executable` property or, when the property is absent, the `ffprobe` command from PATH.

## Run Locally

### Session-independent startup (Stages 1–3; Stage 4 Tasks 1–3 implemented)

Build the existing frontend from `frontend/` with `npm run build`, then package the Java application from `backend/` with `./mvnw -q package -DskipTests` (`mvnw.cmd` on Windows). No additional frontend or resource-copy step is needed. From `backend/`, start the independent management service:

```sh
java -jar target/media-compare-0.0.1-SNAPSHOT.jar manage ../frontend/dist
```

On Windows:

```bat
java -jar target\media-compare-0.0.1-SNAPSHOT.jar manage ..\frontend\dist
```

This serves the React build at `http://127.0.0.1:8081` and attempts to open the normal browser. If automatic opening is unavailable, open the printed address manually. It requires no Session or `MEDIA_COMPARE_SESSION_ROOT` and starts no Spring context, database, migrations, catalog workers, or Source authority. The optional arguments are `[port] [--no-browser] [--dev-origin=http://localhost:5173]`; port `0` selects an available port. Use the printed numeric loopback address; unexpected Host headers are rejected. Stop with Ctrl+C.

Choose **Open Existing Session**, browse Home or filesystem roots/drives (on macOS, enter Volumes from the filesystem root), or paste an absolute directory path. Enter a folder to see whether its Session structure is valid, then choose **Open this Session**. Catalog ownership, SQLite/Flyway, worker recovery and Source verification still run only in the managed Spring child. Structural validation does not establish full catalog integrity. Initialization progress and bounded failure messages remain in React; another selection is allowed after a failed child actually exits. An open catalog stays usable if only Session creation history becomes unavailable. Refresh starts recovery again and can pause access until history returns. If the catalog stops or changes, reload before opening another Session. Recent Sessions, switching and deletion UI remain planned. See [the Stage 4 report](docs/SESSION_STAGE4_TASK4_ACCEPTANCE.md#remaining-acceptance-gaps-and-handoff) for remaining acceptance work.

Choose **New Session** to browse from Home, select an existing parent (unrelated contents are allowed), then edit the suggested local-date/time name and choose **Create Session**. Media Compare creates a dedicated child folder and automatically applies ` (001)` through ` (999)` for occupied names. Names are preserved as entered and validated by the backend. Progress distinguishes filesystem creation from catalog initialization. Only a successful operation matching the current live RUNNING catalog enters Sources automatically; the actual resulting name/path remains visible in a dismissible success message.

Refresh or a lost response resumes the retained operation rather than creating again. An unused reservation requires deliberate submission; multiple unidentified operations require a choice. **Retry Opening** is available only for known successful Session creation, against the latest failed opening and after its process fully exits; it never creates a folder. Partial/uncertain creation requires inspecting the attempted location and manually opening a valid Session. Returning to startup after submission does not cancel or undo work. Minimal session storage holds only operation identifiers; if storage is unavailable the current document and server discovery still support recovery. Expiry or management restart can lose recovery evidence: inspect the chosen parent before deliberately creating again. If creation recovery is unavailable but management is reachable, explicitly acknowledge the warning to use manual Open. This does not cancel or resolve outstanding work; New stays disabled, active-work/lifecycle restrictions remain, and management has final admission authority. Neither browser nor backend automatically deletes folders or replays uncertain creation. No last-used parent is remembered.

Browsing is read-only and lists directories only: at most 500 results from at most 10,000 examined entries per request. Name filtering and direct entry support large directories; paths beyond the examination limit require direct entry. From the macOS filesystem root, the ordinary Volumes directory exposes mounted local/external/network volumes; management does not hard-code its location. Windows uses filesystem roots for available drives, with direct entry for accessible UNC/network paths. Browsing a location does not make it supported Session storage: existing macOS/APFS and Windows/NTFS Session rules still apply. No network-neighborhood discovery or native folder dialog is included. Native Windows acceptance is outstanding.

Management APIs use a random per-run browser capability, acquired automatically through a custom-header bootstrap request. Strict numeric Host, Origin and Fetch Metadata checks, no permissive CORS, and custom capability headers protect browsing and opening from other websites. POST `/api/management/open` takes an absolute path as UTF-8 plain text. GET/HEAD status, filesystem roots, directory listing and validation are independent of catalog availability. Status reports lifecycle, liveness, bounded failure/exit codes and a public launch identifier. Local programs running as the user are trusted; this is a browser security boundary, not authentication against hostile local software. No credentials are entered manually.

The manager forwards relative `/api` catalog calls to the current child's OS-assigned loopback port using a private per-launch credential. Direct access to a managed child's HTTP port is rejected without that credential. Each browser request also carries the public launch identifier, so stale requests cannot act against another Session, even if a port is reused. Read-only preview images use an HttpOnly SameSite=Strict capability cookie and an explicit launch identifier. Management responses are not cached. A document remains pinned to one launch; reconnecting after its exit/change requires a reload, which clears transient catalog state. On refresh, deep links return home unless session storage confirms the same launch. The frontend build remains an external directory that must accompany the Java application; installer packaging is deferred.

The manager reuses `CatalogProcessSupervisor` to launch one child with the installation's JVM/JAR or development classpath. Only the child initializes Spring and catalog resources. Readiness comes from its launch-specific private output pipe after Spring startup returns; it is never inferred from an existing HTTP listener. Direct Spring startup and the Session CLI remain available.

Startup has a 60-second deadline; shutdown has a 120-second deadline. Stop sends a private stdin command and closes the control pipe, allowing normal context/worker cleanup. Starting another child is forbidden while the prior process is alive, including after timeout. Management close waits for actual child exit; an explicit close that times out throws and leaves HTTP status available. No forced termination or Session cleanup is performed. Control-pipe EOF also requests child cleanup if management disappears. A stuck initialization/worker can still keep the child alive after management JVM termination; OS/process crashes and forced termination cannot guarantee orderly cleanup. Real Windows lifecycle acceptance remains outstanding.

For frontend development against management, start management on port 8081 with `--dev-origin=http://localhost:5173 --no-browser`, then run `npm run dev -- --mode management` from `frontend/` and open `http://localhost:5173`. Management mode reserves Vite port 5173 (`strictPort`); use that exact development origin. This uses the same frontend with Vite's normal development features and proxies `/api` to management. Plain `npm run dev` retains its existing catalog-backend proxy to port 8080.

### Session creation management API (Stage 4 Task 2)

Authenticated clients first POST an empty body to `/api/management/session-creations` to reserve a handle, then POST `parentPath` and `name` to `/{id}` as `application/x-www-form-urlencoded;charset=UTF-8`. GET/HEAD the collection to discover retained operations after refresh, or `/{id}` to poll the original outcome. The same input/handle never creates twice; changed input is rejected. Creation runs asynchronously using Task 1's filesystem service and automatically starts the existing supervisor. `sessionCreated` and the actual name/path are separate from catalog readiness; only the matching catalog launch reaching RUNNING establishes startup success.

After opening fails and the previous child fully exits, POST `failedAttemptId` to `/{creationId}/retry-open` to reserve an explicit opening retry, then POST an empty body to `/{retryId}/open`. Retries validate/open the exact existing Session path without creating another directory. Repeated delivery cannot repeat an attempt, and another failure requires a new retry reservation against the latest attempt. Retained roots expose `latestAttemptId` for refresh recovery. Open and New share admission, including while filesystem work runs and when a failed child remains alive.

The store holds at most 64 records; unused reservations and terminal results expire after ten minutes, with active work/live launches and referenced roots pinned. The latest failed opening also remains readable while an unexpired retry reservation needs it for recovery. Requests are limited to 64 KiB, responses to 512 KiB. Management shutdown closes admission, interrupts creation and waits up to 30 seconds before child shutdown; blocked IO leaves explicit close failed and recovery readable. No operation history survives restart, and old handles cannot replay creation. Inspect uncertain/partial locations or open a valid Session manually before deliberately creating again. No folder is deleted automatically. See [the API and recovery contract](docs/ARCHITECTURE.md#management-session-creation-and-opening-stage-4-task-2) for routes, states and bounds. Focused Windows and macOS checks have run. Stage 4 awaits manual testing and owner acceptance.

### Long-running interactive operations

React uses short asynchronous requests for Source preparation, cleanup safety checks and file reveal. The catalog first reserves an operation ID (`POST /api/catalog-operations`), then accepts immutable input (`POST /api/catalog-operations/{id}`) and exposes status (`GET /api/catalog-operations/{id}`). Kinds are `PREPARE_SOURCE`, `CLEANUP_PREFLIGHT` and `REVEAL_FILE`; reveal submission still requires `X-Media-Compare-Reveal: 1`. The same contract works in direct catalog development; React reads its runtime ID before mounting catalog routes and rejects replacement-runtime reservations before submitting old-page actions. The management forwarding timeout remains 60 seconds.

One catalog worker runs one operation, with one queued slot. At most 64 records and 64 KiB per result are retained. Unused reservations and terminal results expire after ten minutes; terminal results may be evicted earlier under cache pressure. Retrying the same ID never repeats execution. Expired IDs return 410, and another catalog runtime returns 409; neither silently creates replacement work. No operation state survives catalog termination.

Temporary connection failures retry the known handle. SPA navigation detaches from preparation/reveal, which may already have side effects; returning to that action resumes its known operation. Leaving cleanup requests cancellation and discards its observation. A later check reconciles that cancellation before making a fresh reservation. A full reload loses browser-side handles; check current Source state before deliberately repeating side effects. Cleanup shows CHECK PASSED/BLOCKED and a completion timestamp: the result remains immediately stale information, never permission to modify files. No filesystem cleanup action is added.

Shutdown interrupts this lane and waits up to 30 seconds. A worker still alive retains catalog ownership until process exit. Native filesystem IO may delay cancellation; CANCELLING does not claim work has stopped. Existing synchronous preparation/reveal/preflight and legacy scan endpoints remain available for compatibility, but long-held calls through management can still reach its timeout. React no longer uses those synchronous paths.

### Existing catalog development workflow

Build the backend once from `backend/`, then use the one-shot Session command to create a workspace. It exits without starting Spring or Flyway.

macOS/Linux:

```sh
./mvnw -q package -DskipTests
java -jar target/media-compare-0.0.1-SNAPSHOT.jar session create "/path/to/My Session"
```

Windows:

```bat
mvnw.cmd -q package -DskipTests
java -jar target\media-compare-0.0.1-SNAPSHOT.jar session create "C:\path\to\My Session"
```

The command creates this minimal `session.json` in a new or empty folder (including missing ancestors):

```json
{
  "type": "media-compare-session",
  "formatVersion": 1
}
```

Stage 4 Task 1 also provides `SessionCreationService` for a named direct child under an existing absolute parent on supported macOS/APFS or Windows/NTFS storage. It preserves unrelated parent entries, adds ` (001)` through ` (999)` for definite collisions, and never recreates a disappeared directory. Portable names allow spaces and Unicode, with a 249 UTF-16-unit/UTF-8-byte limit and explicit rejection of unsafe/reserved forms. Initialization failure leaves the attempted location for inspection, without automatic cleanup or another suffix. The management APIs and React New Session interface use this service. See [the creation contract](docs/ARCHITECTURE.md#safe-named-session-creation-stage-4-task-1) for checks and race limits. Stage 4 is incomplete.

Select that existing folder through the `MEDIA_COMPARE_SESSION_ROOT` environment variable. The backend fails startup if no valid Session is selected. Start the backend from `backend/`.

#### Nested Sessions

Choose a separate folder for each Session. Siblings can share a parent. New and CLI creation refuse locations inside another Session or where ancestor manifest checks are inconclusive. CLI deletion stops before cleanup if the managed cache contains a possible nested Session, a catalog or unsafe entries.

For an existing nested layout, stop both runtimes and back up both complete folders before changing anything. Copy the closed inner Session with all its contents to an independent location outside every Session and Source. Open and verify the copy before considering any manual removal. Open still validates existing Sessions normally. There is no automatic relocation or repair. Leave uncertain files in place and avoid outer deletion until the layout is resolved.

For disposable real-data testing, register and scan an external Source after startup, then stop the backend before deleting the Session. A Source root cannot contain the Session or be inside it; registration returns `400` with `SOURCE_OVERLAPS_SESSION` if they overlap. Original media stays outside the Session. Delete with `java -jar target/media-compare-0.0.1-SNAPSHOT.jar session delete "/path/to/My Session"` (use `target\...jar` and a Windows path on Windows). The command refuses an active catalog, removes only recognized Session-owned data, and leaves any unknown files placed directly in the Session folder untouched. It reports an error if those files prevent folder removal. Direct catalog development selects the Session through the environment variable; management mode provides the Open Existing Session browser described above. Session creation is also available through management New Session; deletion still uses the CLI.

macOS/Linux:

```sh
export MEDIA_COMPARE_SESSION_ROOT="/path/to/My Session"
./mvnw spring-boot:run
```

Windows:

```bat
set "MEDIA_COMPARE_SESSION_ROOT=C:\path\to\My Session"
mvnw.cmd spring-boot:run
```

Start the frontend in a separate terminal from `frontend/`:

```sh
npm install
npm run dev
```

During development:

- Frontend: `http://localhost:5173`
- Backend: `http://localhost:8080`
- Health endpoint: `http://localhost:8080/api/health`
- Source endpoints: `http://localhost:8080/api/sources`
- Source preparation: `POST http://localhost:8080/api/sources/{id}/prepare`
- Scan-request endpoints: `http://localhost:8080/api/scan-runs`
- New indexing endpoint: `POST http://localhost:8080/api/indexing-runs`
- Indexing detail: `GET http://localhost:8080/api/indexing-runs/{id}`
- Media metadata status: `GET http://localhost:8080/api/media-metadata-runs/status` (read-only latest/active Job); the Sources UI starts and polls the existing metadata Job after indexing.
- Content assignment endpoint: `POST http://localhost:8080/api/scan-runs/{id}/content-assignment`
- Content hashing endpoint: `POST http://localhost:8080/api/scan-runs/{id}/content-hashing`
- Exact duplicate endpoints: `GET http://localhost:8080/api/exact-duplicate-groups`, `GET http://localhost:8080/api/exact-duplicate-groups/filter-options`, and `GET http://localhost:8080/api/exact-duplicate-groups/{digestHex}`. List and detail reads accept repeated `fileCategory` and `extension` query parameters.
- Cleanup preflight: `POST http://localhost:8080/api/exact-duplicate-groups/{digestHex}/cleanup-preflight` (read-only; no Trash/delete/move).
- Finder reveal: `POST http://localhost:8080/api/media-library/items/{fileEntryId}/reveal` with no request body and `X-Media-Compare-Reveal: 1`. The required non-simple header prevents an ordinary cross-origin form POST from triggering this local action. On supported local macOS/APFS files, the backend validates the current physical FileEntry and selects it in Finder; success is `204`. Missing identity is `404`, stale authority `409`, changed/missing file `410`, unsupported host `501`, and Finder failure `502`. Responses are non-cacheable. Windows Explorer remains future work.
- Source management and indexing frontend: `http://localhost:5173/sources`
- Grouped Media Library backend: `GET http://localhost:8080/api/media-library/groups`. Read-only current-image groups default to authoritative EXACT equality; repeated `relationshipType=EXACT` is accepted, while unavailable types return `400`. Pages use `afterRepresentativeFileEntryId` and default 50/max 200 groups. Responses contain `groups` (derived `groupKeyContentRecordId`, full representative item, physical `currentItemCount`) and nullable `nextCursor`, with `Cache-Control: no-store`.
- Media Library frontend: `http://localhost:5173/library`. Items is the default; `/library?view=groups` opens exact-content group summaries, including one-file groups. Switching views updates the URL. Opening an Item Detail from a Library card keeps transient loaded pages and return position in browser memory, so its Library link and browser Back restore the originating view and card. Both views use a responsive grid with progressive 50-card pages. Cards open the representative Item Detail at `/library/items/{fileEntryId}`; an `Exact ×N` badge opens exact-duplicate detail when at least two present physical FileEntries share the SHA-256 digest. Item Detail shows the existing small thumbnail, available metadata, Source, and a projected full catalog path when available. Exact members also show all retained physical-copy paths, including the current item and explicit unavailable paths. Present physical files with a displayed path offer Reveal in Finder; each exact physical copy has one action. Only visible missing supported thumbnails are scheduled; queued previews refresh within a bounded window. Published previews whose cache files cannot load offer an explicit Repair preview action. Recognized image extensions, including HEIC/HEIF, remain visible without decoded metadata or a thumbnail; unavailable format/dimensions are shown as unavailable. Group detail and compare remain future work.
- Media Library item detail API: `GET http://localhost:8080/api/media-library/items/{fileEntryId}` returns a current eligible item or `404`, with `Cache-Control: no-store`.
- Exact duplicate frontend: `http://localhost:5173/duplicates`. List cards use one compact supported image thumbnail and the existing small-thumbnail scheduler/cache, or a compact placeholder. Detail uses the same representative preview and shows complete projected catalog paths where available, groups overlapping Source memberships by physical `FileEntry`, and offers one Reveal in Finder button per present physical copy with a displayed path. It also offers explicit keeper/removal preview decisions collected into a browser-session cleanup plan at `/duplicates/plan`. Multiple groups can be reviewed, updated, removed, or cleared. Use `Check safety` for one group or `Check cleanup plan` to check every group sequentially. The page shows transient CHECK PASSED/BLOCKED results per physical FileEntry, separate CHECK FAILED request errors with retry, and safety counts alongside the unchanged browser-plan totals. Only individual READY results show backend-confirmed current candidate counts and savings; BLOCKED checks never rewrite the plan. Entries represent physical FileEntries, not Source memberships, and disappear on reload. No decision is persisted and no filesystem mutation exists. Projected paths remain display data; reveal independently validates live authority and file evidence. Future file operations must revalidate backend/filesystem authority rather than trust these review snapshots.
- The Vite development server proxies `/api` requests to the backend.

The V6 schema and v3 indexing cutover are implemented. SourceMembership owns the Source/FileEntry relationship and presence; trusted overlapping Sources can share one source-independent FileEntry. Historical v1/v2 indexing executions remain readable, and new indexing uses v3. On supported local macOS/APFS or Windows/NTFS storage, register a folder on `/sources`, select **Prepare Source**, then select **Analyze Source** once it shows Ready. The page completes indexing, runs media metadata, and reports Library readiness; an interrupted or failed metadata Job can be inspected and explicitly retried without changing completed indexing. Registration stores the path without checking that it exists; preparation checks the filesystem and binds the Source to an accepted logical LocationContext. Windows/NTFS acceptance passed on Windows 10/NTFS; symlink creation privileges remain a coverage limit. See [`docs/STATUS.md`](docs/STATUS.md) for current validation results.

Windows exFAT/VeraCrypt **Source** support is a V1 priority. Production access remains disabled (`WindowsExfatSupport.PRODUCTION.available()` is false). Qualification uses a manually mounted exFAT test folder and a separate, temporary NTFS Session. You control all mounting and dismounting. See the [Windows test workflow](docs/ROADMAP.md#windows-test-workflow) and [production acceptance checkpoint](docs/WINDOWS_EXFAT_SLICE6_PRODUCTION_ACCEPTANCE.md).

The host filesystem boundary supports local Windows drive/NTFS paths through a small JNA Platform adapter for native volume serial, 128-bit file ID, and reparse-point checks. Windows Source preparation, binding, v3 scanning, original-file reads, and junction rejection passed real Windows 10/NTFS acceptance. See [the acceptance report](docs/WINDOWS_NTFS_ACCEPTANCE.md) for results and residual limits. [Mounted exFAT/VeraCrypt observations](docs/WINDOWS_EXFAT_INVESTIGATION.md) and [targeted retained-handle qualification](docs/WINDOWS_EXFAT_RETAINED_HANDLE_QUALIFICATION.md) are recorded. The [restricted V1 authority design](docs/ARCHITECTURE.md#recommended-windows-exfat-v1-authority-restricted-profile-frozen-not-implemented) is frozen for the tested scenario: explicit root acceptance, bounded retained handles, fresh hashes and conservative occurrence history, with physical-action restrictions. Production exFAT remains disabled here and is not production-approved; see the acceptance checkpoint below. ExFAT Session storage is outside qualification. Windows Explorer reveal and packaging remain future milestones. Source/Session overlap checks resolve existing path aliases and the nearest existing ancestor of a missing Source path. Catalog display paths remain portable across hosts; opening a Session elsewhere does not grant host filesystem access.

The selected Session owns `catalog.db`, `catalog.db.lock`, and `cache/previews`. SQLite/Flyway creates the catalog on first startup; previews are created on demand. Original media remains at its registered Source paths. The old `backend/data/media-compare.db` is legacy smoke-test data and is never selected automatically. Local database files are ignored by Git and are not committed.

The Session-derived catalog URL also determines its `.lock` sidecar. A Java NIO OS lock prevents a second backend from using the same local catalog; do not delete the lock file to try to release ownership. Locking precedes Flyway and startup recovery. Keep the Session on a local filesystem and use one canonical catalog location, not hard-link aliases.

## Source preparation API

The [Windows exFAT production implementation plan](docs/WINDOWS_EXFAT_IMPLEMENTATION_PLAN.md) has been externally reviewed and approved as the implementation scope and sequence. It specifies gated coding slices and explicit live-authority/release behavior. Slice 6 integration is committed at `6b70028`; production acquisition/admission remains disabled in this development clone. The historical activation patch stays protected in the original workspaces. Completed Windows production checks and mandatory remaining gates are recorded in [the production acceptance checkpoint](docs/WINDOWS_EXFAT_SLICE6_PRODUCTION_ACCEPTANCE.md). Slice 6/exFAT V1 is not fully accepted or production-approved. The API below describes NTFS/APFS behavior and the restricted exFAT contract.

Slices 1-5 implement Windows filesystem dispatch, protected native access, V10 occurrence receipts, internal runtime/preparation and four-stage observation processing, plus protected content-derived metadata/previews and physical-action restrictions behind the disabled production policy. Later reads verify expected SHA/length, decode JPEG/PNG on the same retained channel, then hash again before guarded publication. Exact process-local metadata HANDOFF/standalone ownership and finite preview batches cannot borrow later windows. Completed caches remain readable without Source authority. Slice 6 now integrates public Source profile/live projection, exact-window indexing, Prepare/Accept/release, metadata handoff/standalone recovery and finite explicit preview requests, with production activation still subject to separate review and the remaining acceptance gates. See [the Slice 5 report](docs/WINDOWS_EXFAT_SLICE5_REPORT.md). NTFS FileIdInfo/APFS authority is preserved.

`POST /api/sources/{id}/prepare` has no request body. It returns the Source with `preparationState: READY` after successful first-time preparation. An already-ready native Source returns unchanged; bound exFAT also uses explicit Prepare to acquire or revalidate live authority without changing durable configuration. Source registration returns `PREPARATION_REQUIRED` without probing the path. A previously bound, currently unbound Source reports `REBIND_REQUIRED`; preparation returns `409` for that state because rebinding is a separate operation. Unknown Sources return `404`. Unavailable or unsupported local storage and uncertain authority evidence return bounded `422` codes; probe infrastructure errors return `503`. Preparation supports local macOS/APFS and Windows/NTFS folders, with real NTFS acceptance recorded in [the acceptance report](docs/WINDOWS_NTFS_ACCEPTANCE.md). The restricted Windows/exFAT contract below was exercised in the historical production checkpoint above; this clone does not enable acquisition/admission.

Source GET/list/register/Prepare responses include `filesystemProfile` (persisted APFS/NTFS/EXFAT or null), `liveAuthorityAvailable` (null for native profiles, false/true for exFAT), and `liveAuthorityWindowId` (exact UUID or null), with `Cache-Control: no-store`. GET/list use catalog/registry state only. READY exFAT after restart remains configured and requires explicit Prepare/Accept for live authority; routine reacquisition preserves durable state. Production exFAT acquisition/admission is disabled here; the integrated contract requires exact authority and safety guards whenever separately enabled for acceptance. Final production approval remains pending.

`POST /api/sources/{id}/release-authority` accepts `{ "windowId": "<exact UUID>" }` and returns `{ source, releaseState, otherWindowsOnVolumeRemain }`. RELEASED requires protected usage to close; DRAINING means closure is pending. Releasing active authority may stop affected work. Delayed old-UUID release cannot close a newer window. Release authority for Sources on this volume before dismounting in VeraCrypt; the application does not manage the dismount.

Indexing accepts `authorityWindows: [{sourceId, windowId}]` exactly for selected exFAT Sources. Request-key replay follows the original execution without new authority. exFAT metadata uses the existing `{indexingScanRunId}` handoff and polls the returned Job ID; explicit fresh `{authorityWindows}` can admit a new standalone metadata attempt. Library preview authority loss stops automatic retry; explicitly Prepare on Sources and request a finite missing preview in Library. Published previews need no live authority. Historical exFAT reveal and physical cleanup remain unavailable with any live content window. See [the Slice 6 report](docs/WINDOWS_EXFAT_SLICE6_REPORT.md).

## Exact-duplicate cleanup preflight API

`POST /api/exact-duplicate-groups/{digestHex}/cleanup-preflight` accepts
`{"keeperFileEntryId":2,"candidateFileEntryIds":[3,4]}`. The digest must be lowercase SHA-256 hex; IDs must be positive, candidates unique, exclude the keeper, and number 1–250. Malformed requests return `400`. Well-formed stale/unsafe proposals return `200` with `BLOCKED`; a successful informational check returns `200` with `READY`. Responses send `Cache-Control: no-store`.

The response includes `digestHex`, `status`, bounded `reason` (null on success), current catalog `sizeBytes` (null for an absent group), proposed `candidateCount`, `estimatedSavingsBytes` (null when blocked), and `keeper`/`candidates` results containing physical `fileEntryId`, `status`, and `reason`. Reasons are `GROUP_CHANGED`, `KEEPER_UNAVAILABLE`, `CANDIDATE_SET_CHANGED`, `AUTHORITY_UNAVAILABLE`, `AUTHORITY_CHANGED`, `FILESYSTEM_CHANGED`, `UNSAFE_PATH`, `HASH_MISMATCH`, and `IO_UNAVAILABLE`. Catalog integrity contradictions remain server failures.

The backend rederives the group: any ACTIVE PRESENT membership makes its physical FileEntry present, overlaps count once, and submitted candidates must exactly equal all other present copies. Each file needs a current trusted membership route, fresh supported local Source/context continuity, strict non-symlink/reparse path/file/storage evidence, and freshly recomputed SHA-256, including the keeper. Catalog authority is reread after filesystem IO; changes block the proposal. READY savings use checked multiplication of validated candidate count by current group size.

Preflight changes no catalog rows or files and creates no token, job, approval, or durable plan. **READY does not authorize future filesystem mutation.** Results become stale immediately; future Trash execution must repeat the critical checks immediately before acting. The frontend invokes this endpoint from `/duplicates/plan`; results stay in page component state only and clear on navigation or reload. Browser plan snapshots remain non-authoritative. No Trash/delete/move operation exists. Other host/storage profiles fail closed.

## Background indexing API

`POST /api/indexing-runs` accepts `{"requestKey":"client-generated UUID","sourceIds":[1]}`. Keys use canonical UUID text (case-insensitive input, lowercase storage); Source IDs must be distinct positive integers, with 1–1,000 Sources per request. New acceptance returns `202` and `Location: /api/indexing-runs/{scanRunId}`. An exact replay, regardless of Source order or terminal state, returns `200` with the same execution and never resubmits it. Reusing a key for another Source set returns `409`. A later attempt after failure needs a new key.

ScanRun, ScanRunSource selections, v3 Job, and DISCOVERY stage commit atomically before background submission. Every requested Source must already have a current supported local macOS/APFS or Windows/NTFS binding and accepted LocationContext authority on the matching host. Unbound, unsupported, or foreign-host Sources cannot start v3 scans. The frontend explicitly prepares first-time Sources; rebinding and automatic remount recognition remain deferred in the UI. Another active SCAN returns `409` without leaving an orphan request. Scheduling rejection returns `503` but retains a failed attempt that can be read or replayed.

`GET /api/indexing-runs/{scanRunId}` returns durable stage/progress/timestamp state and typed final assignment/hash counts. `GET /api/indexing-runs/source-status` returns the active summary plus the latest v2 or v3 run for every registered Source in one response. Both GETs are read-only and send `Cache-Control: no-store`. `completedWithIssues` is derived from completed hashing counts, not stored as a Job status. React `/sources` starts one v3 run and polls this durable state; SSE, cancellation, retry/resume, and multi-Source UI remain unimplemented.

## Status

See [current status](docs/STATUS.md) for validation results, known limitations and the next step. The [historical checkpoint](docs/STATUS_HISTORY.md) preserves earlier migration and indexing evidence.
