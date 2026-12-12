# Media Compare Agent Guide

## Mandatory Workspace Verification

At the start of every work session, verify the workspace before making any changes. The authorized development checkouts are:

- macOS — `/Users/chris/Code/Personal/Projects/media-compare-dev`
- Windows — `D:\Dev\projects\ai-projects\media-compare-dev`

1. Verify that the absolute working directory and Git repository root both match the authorized checkout for the current machine and the checkout expected for the task.
2. Verify that the configured Git remote points to `topher6835/media-compare` and that the current branch matches the branch authorized for the task.
3. Verify the full `HEAD` commit SHA against the applicable owner-approved baseline for the task.
4. Check the working-tree status, including staged, unstaged and untracked files. Preserve previously authorized uncommitted changes during follow-up work. A clean working tree is only required when no in-progress changes are expected.

If any required check cannot be verified or reveals an unexpected discrepancy, stop and report it before doing implementation work. Do not automatically switch checkouts or perform corrective Git operations. Do not inspect, modify or synchronize the protected original `media-compare` workspaces, which contain uncommitted exFAT work.

## Purpose and Sources of Truth

This repository is the fresh v2 Media Compare project. The repository and its durable documentation are the authority for implemented technical state. A separate planning/ideas ChatGPT conversation is the authority for high-level product decisions.

Do not silently convert tentative ideas into confirmed requirements or architecture. If a choice has not been made, record it as undecided or TODO rather than making the choice during an unrelated task.

Before changing anything, inspect the existing implementation and the relevant documentation. Keep work within the requested scope, and do not change unrelated code.

## Development Philosophy

The project is being built incrementally by a developer returning to coding after a hiatus. Code should be:

- Conventional, readable, and easy to learn from.
- Explicit rather than clever.
- Organized so responsibilities are understandable.
- Developed in small, understandable increments.
- Free of unnecessary abstraction, premature architecture, unnecessary enterprise patterns, and giant generated-looking classes.

Prefer small, understandable classes and functions. Preserve clear boundaries between `backend/` and `frontend/`. Do not introduce frameworks, libraries, dependencies, or patterns casually; add one only when the current task has a concrete need and its cost is justified.

Tests should cover meaningful behavior and important failure cases. Do not add tests merely to inflate the test count.

Use Codex deliberately for meaningful implementation work. Straightforward work may be handled manually when that conserves usage without compromising correctness.

### Keeping work focused

Use the [roadmap](docs/ROADMAP.md) for sequencing and [current status](docs/STATUS.md) for the next action. Prefer small tasks that improve a user's ability to find, compare or review media safely. State the user-visible outcome or concrete risk and the stopping point. Defer speculative abstractions and unrelated edge cases. Preserve original-file safety, ownership, recovery and acceptance requirements.

When preparing a Codex prompt, include the target machine, recommended model and reasoning level, a rough elapsed-time range and major uncertainties. Warn about potentially multi-hour runs up front. Identify manual checks separately so the owner can plan around them.

Use focused tests for routine changes. Broaden coverage for shared contracts, high-risk work and release milestones. Reuse applicable recorded evidence and explain why a costly rerun is needed. Keep every mandatory acceptance gate. Report simulated, skipped and unverified scenarios separately.

## Codex Model Selection

Prefer the least expensive model that can reliably complete the task. Select reasoning effort according to actual complexity and risk:

- Luna: Preferred for simple, low-risk tasks such as straightforward documentation updates, wording corrections, small mechanical changes, and other well-defined tasks.
- GPT-6.1 Sol — Medium: Routine coding, documentation reconciliation, focused implementation/tests, and moderate reasoning tasks.
- GPT-6.1 Sol — High: Complex implementation, architecture, concurrency, process lifecycle, and filesystem-related work.
- Astra: Selective use for critical architectural decisions, security, filesystem identity/authority, original-file safety, complex failure recovery, difficult filesystem races, and high-risk independent reviews where additional reasoning adds meaningful value.

Use Luna when the task is sufficiently simple and well-defined; escalate to Sol when implementation complexity or reasoning demands justify it. Astra may perform focused design or code reviews without implementing an entire milestone.

The ChatGPT planning conversation recommends the model and reasoning level; the developer makes the final selection, and Codex executes the authorized task using that selection. Avoid unnecessary model usage and expensive validation without compromising safety. Independent review, testing, and Git approval requirements apply regardless of the model used.

## Incremental Change Rules

- Make the smallest coherent change that completes the requested task.
- Avoid speculative architecture and abstractions intended only for hypothetical future needs.
- Do not refactor working code unless the task calls for it or the refactor is necessary to complete the scoped change safely.
- Do not install or modify system software without explicit authorization.
- Follow the mandatory review and Git approval process below; implementation authorization never permits staging, committing, or pushing.

## Mandatory Review and Git Approval Process

This sequence applies to every development task unless the project owner explicitly changes it.

### Stage A — Codex implementation and summary

Complete only the authorized task, perform appropriate focused validation, and update affected documentation before reporting completion. Report changed files, implementation details, testing results, limitations, and unfinished work. Stop without staging, committing, or pushing.

### Stage B — Independent diff review

The developer sends the Codex summary to ChatGPT for review. After summary approval, ChatGPT requests the actual Git comparison and provides appropriate `git diff` commands using `pbcopy` on macOS. Review all relevant code and documentation, including untracked new files that ordinary `git diff` omits. Implement requested corrections and submit them for review again. Summary approval does not authorize a commit.

### Stage C — Commit authorization

Only after explicit approval of the actual changes may ChatGPT provide targeted `git add` and `git commit` instructions. The developer executes them and returns the resulting SHA. Never stage unrelated or unapproved changes.

### Stage D — Push authorization

Commit approval does not authorize pushing. After SHA confirmation and separate push approval, ChatGPT provides the appropriate `git push` command for the verified branch and remote. Only successful push verification establishes the approved remote baseline.

### Stage E — Next milestone

Identify the next planned milestone from verified repository status and the approved roadmap. Do not automatically begin implementing it.

## Short New-Chat Handoff

Use a short seed prompt instead of reproducing the complete project history. Include the project and active development repository, latest owner-confirmed approved SHA and branch, milestone/completion status, immediate objective or authorized task, authoritative document references, and exceptional risks, protected work, or unresolved decisions not adequately documented. Default to discussion unless implementation is explicitly authorized.

ChatGPT should prefer the connected GitHub repository `topher6835/media-compare` (`main`) at the latest owner-approved and pushed commit. Verify that baseline rather than assuming the branch is current. Retrieve `AGENTS.md` and `docs/STATUS.md` first, then consult other relevant project documents. GitHub exposes pushed changes, not uncommitted local modifications; a new chat must not assume access to local work. Codex continues inspecting documentation and implementation in the local `media-compare-dev` checkout.

If GitHub access is unavailable, report the limitation and request the necessary documents or verified context. Distinguish supplied summaries from direct inspection; never claim to have read inaccessible documentation. Reading repository documentation grants no authorization to modify GitHub files or bypass the established local review, commit, and push workflow.

This template supplements the living documentation; it does not replace it or override project decisions. Fill in the changing information:

```markdown
Project: Media Compare (v2).
Active development repository: <repository path>.
Latest owner-confirmed approved baseline: <commit SHA> on <branch>.
Current milestone and completion status: <milestone/status>.
Immediate objective or explicitly authorized task: <objective/task>.
Mode: <discussion only, or exact implementation authorization>.
Remain in discussion unless implementation is explicitly authorized.

ChatGPT: verify the latest owner-approved pushed SHA in connected topher6835/media-compare (main).
Retrieve AGENTS.md and docs/STATUS.md first. Consult docs/ROADMAP.md for priorities.
Read README.md and docs/DECISIONS.md as relevant.
Consult docs/ARCHITECTURE.md and docs/DATA_MODEL.md as relevant.
GitHub omits uncommitted local work; Codex inspects local documentation and implementation.
If GitHub is unavailable, report it and request needed documents/verified context; never claim unread access.
Exceptional risks, protected work, unresolved decisions: <details or none beyond docs>.

Before implementation, verify repository/branch/baseline and preserve existing changes.
During authorized implementation, validate appropriately and update affected documentation.
Preserve independent gates: summary review → actual diff review (including untracked files)
→ explicit commit authorization → developer commits and returns SHA → SHA confirmation
→ separate push authorization → successful push verification, as defined in AGENTS.md.
Codex must not stage, commit, or push without authorization; follow AGENTS.md.
Do not begin another milestone automatically.
```

## Cross-Platform Requirement

Support for both macOS and Windows is a hard requirement.

- Never hard-code macOS-only filesystem paths.
- Use Java NIO for filesystem work when practical.
- Keep platform-specific path separators, executable lookup, quoting, and process invocation in mind.
- The implemented bounded `FfprobeProcessRunner` uses the optional `media-compare.ffprobe.executable` absolute path or, when absent, `ffprobe` from PATH. Preserve this cross-platform configuration; do not assume `/opt/homebrew/bin/ffmpeg`, `/opt/homebrew/bin/ffprobe`, or any other machine-specific executable path.
- Durable video metadata integration and real-Windows runner qualification remain deferred. Future FFmpeg discovery, packaging, or changes to ffprobe discovery require an explicitly scoped design task.

## Documentation Maintenance

Document responsibilities:

- `AGENTS.md`: Persistent development instructions, workflow, safety rules, and approval gates.
- `README.md`: Accurate project overview, supported functionality, setup, and operating instructions.
- `docs/STATUS.md`: Current implementation checkpoint, validation state, outstanding work, and authoritative next step.
- `docs/ROADMAP.md`: Ordered product priorities, V1 outcomes and open review findings. Update when priorities or dispositions change.
- `docs/STATUS_HISTORY.md`: Archived checkpoint and prior evidence. Keep the active status concise and link to detailed reports instead of repeating them.
- `docs/DECISIONS.md`: Durable approved technical/product decisions and rationale where recorded.
- `docs/ARCHITECTURE.md`: Actual architecture and boundaries, with planned designs clearly distinguished.
- `docs/DATA_MODEL.md`: Implemented persistence structures and contracts, with future models clearly identified.
- Investigation, test, and acceptance reports: Historical evidence and outstanding qualification requirements; do not rewrite evidence merely to align an old report with current implementation.

At the end of every meaningful implementation task:

1. Update `docs/STATUS.md` so it accurately states where development stopped.
2. Update any durable documentation made inaccurate by the change.
3. Record an important new technical or product decision in `docs/DECISIONS.md` when appropriate.
4. Update `docs/ARCHITECTURE.md` if system boundaries or data flow materially changed.
5. Update `docs/DATA_MODEL.md` if persistent data structures or schema changed.
6. Keep documentation concise and factual.
7. Do not record speculative ideas as implemented state.

Update affected documentation before submitting the task summary. Documentation changes belong in the same independent diff review as code changes.

`docs/STATUS.md` must remain trustworthy enough that a completely fresh ChatGPT or Codex session can understand the current implementation, what works, what is missing, and the recommended next step without reconstructing project history. Maintain one unambiguous current checkpoint and one authoritative next recommended action; historical milestone instructions must not compete with them. Explicitly distinguish implemented but uncommitted, reviewed but not committed, committed locally, successfully pushed, validated or accepted, and deferred or blocked states. Never infer review approval, validation, or acceptance from a commit or push, or treat these states as interchangeable.
