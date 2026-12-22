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

Media Compare v2 follows the [Master Operating Guide](https://docs.google.com/document/d/1i16b3yHZZ5vMqV0MN_Cz3OBC6q2y7Z9_HLwuH00WSd8/edit) (Version 1.1, December 21, 2026) with the project rules here. Codex leads planning and implementation. The owner decides product direction, architecture, scope and approvals and conducts manual acceptance. Stay in discussion until explicitly authorized. Resolve material questions one at a time.

After workspace verification, read this file and [current status](docs/STATUS.md) first. Inspect local code and configuration for actual behavior and durable documentation for approved decisions. Flag discrepancies. Chat history and summaries are context only. Ask before external research. GitHub can supply pushed context only. Never use remote writes to bypass local approvals.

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

Protect originals and persistent data. Use disposable fixtures. Never commit secrets, local databases, caches or private machine state.

### Keeping work focused

Use the [roadmap](docs/ROADMAP.md) for sequencing and [current status](docs/STATUS.md) for the next action. Prefer small tasks that improve a user's ability to find, compare or review media safely. State the user-visible outcome or concrete risk and the stopping point. Defer speculative abstractions and unrelated edge cases. Preserve original-file safety, ownership, recovery and acceptance requirements.

Before substantial work, estimate elapsed time as a range, identify major uncertainties and separate manual checks. Warn up front about potentially multi-hour runs. Include the target machine, recommended model and effort with estimates in task prompts. Discuss splitting unexpectedly large work before proceeding.

Use focused tests for routine changes. Broaden coverage for shared contracts, high-risk work and release milestones. Reuse applicable recorded evidence and explain why a costly rerun is needed. Keep every mandatory acceptance gate. Report simulated, skipped and unverified scenarios separately.

## Codex Model Selection

Prefer Astra 6.3 for planning, implementation and independent review. Match effort to risk. Use medium for routine work and high for complex design, filesystem safety, concurrency, recovery or critical reviews. Reserve exceptional effort for rare cases. Luna remains suitable for simple edits and Sol for routine coding or tests (medium) and complex implementation (high). The owner makes the final selection. All models follow the same gates.

## Incremental Change Rules

- Make the smallest coherent change that completes the requested task.
- Avoid speculative architecture and abstractions intended only for hypothetical future needs.
- Do not refactor working code unless the task calls for it or the refactor is necessary to complete the scoped change safely.
- Do not install or modify system software without explicit authorization.
- Require explicit authorization to reset, clean, rebase, stash, overwrite work, create branches or clones, change global Git settings or access another workspace. Protected originals remain off limits.
- Follow the mandatory review and Git approval process below; implementation authorization never permits staging, committing, or pushing.

## Mandatory Review and Git Approval Process

Apply these gates to every development task unless the owner explicitly changes them.

1. **Summary review.** Complete the authorized slice, validate it and update affected docs. Check Markdown links and anchors, run `git diff --check` and verify the changed-file inventory. Report files, changes, results, limitations, unfinished work and Git state for owner review. Stop before staging.
2. **Independent diff review.** After summary approval, use a fresh read-only Codex session in the same checkout. Verify the workspace and inspect status, staged and unstaged diffs, untracked files, binaries and documentation against scope and acceptance criteria. Report correctness, safety, architecture and coverage findings and gaps. Return corrections to the implementation session and independently recheck affected changes before approval.
3. **Commit.** Only after independent review and explicit owner approval of the actual changes, stage only reviewed changes, verify the staged diff and commit. Report the full SHA and remaining changes. Stop before pushing.
4. **Push.** Confirm the SHA and obtain separate owner approval for that commit. Recheck remote and branch, push only approved work and verify the remote branch points to the approved SHA.
5. **Handoff.** Record the verified baseline and remaining risks. Discuss the next roadmap task without starting it.

## New Session Handoff

Supply the project, checkout, remote, branch, owner-approved pushed SHA, milestone, exact authorization or discussion mode, and any expected local changes or risks missing from the docs. Verify locally on every restart.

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

`docs/STATUS.md` must remain trustworthy enough that a completely fresh Codex session can understand the current implementation, what works, what is missing, and the recommended next step without reconstructing project history. Maintain one unambiguous current checkpoint and one authoritative next recommended action; historical milestone instructions must not compete with them. Explicitly distinguish implemented but uncommitted, reviewed but not committed, committed locally, successfully pushed, validated or accepted, and deferred or blocked states. Avoid transient review instructions that expire on commit. Never infer review approval, validation, or acceptance from a commit or push, or treat these states as interchangeable.
