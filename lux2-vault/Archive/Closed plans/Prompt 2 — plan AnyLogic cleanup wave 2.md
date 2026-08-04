# Prompt 2 — plan AnyLogic cleanup wave 2

*Written 25 Jul evening by Fable on Auke's instruction. Paste this whole note into a fresh Opus session as its first message. It is one of four parallel plan-making prompts (Prompts 1–4 in `Plans\`), one per priority Auke set.*

---

## Mission — a PLAN, not the work

Auke's priority 2: keep cleaning up the AnyLogic-derived code so that Erik — whose stated belief is that AI can't really clean up code — is amazed. Wave 1 (the formatter run) is done and merged. Your job is to plan **wave 2: everything further that can be cleaned safely**, measured first. You do not execute any of it.

## Permission boundary — read this twice

You have permission for **exactly one deliverable**: write `lux2-vault\Plans\Plan - AnyLogic cleanup wave 2.md` and commit **that single file** (`git add` it by name, numbers-first English commit message, push; if push is rejected: `git pull --rebase`, push again). Nothing else changes: no code edits, no other file writes or renames, no PRs, no merges, no branches, no worktrees, no installs, no GitHub writes. Research is read-only (running read-only measurement scripts from `tools\` and `git log`/`git show` is fine); any helper agents you hire must be read-only and never run git. **A plan is not permission** — execution starts only after Auke has read the plan and explicitly said go. When your note is committed and pushed, say so in one sentence and stop.

## Read first (in this order)

1. `CLAUDE.md` → [[Workflow]] (auto-loads; the working agreement)
2. [[Fable session brief — conduct the rest of the weekend]] — roles, what is finished, the hands-off list
3. [[Readable Java template — Track C]] — the template wave 1 was held to, **including its frozen physics floor F1–F6** and what the template itself defers
4. [[Format provenance — Track C]] and the Track C session log (`Log-sessions\track-c.md`)
5. `tools\` — `format_pipeline.py`, `reorder_members.py`, `order_check.py`, `comment_verifier.py`, the `format-targets*.txt` lists
6. [[Marathon 25-26 July and week plan]] — the Track C section (Erik's 2-commit workflow, the `anylogic-compiler` research task)

## The measured starting position (with sources)

- **Wave 1 is merged**: [PR #41](https://github.com/Zenmo/lux2/pull/41), 138 files / 18,263 lines, three gated batches, `order_check` 210/210, anchors bit-exact, CI green on `main` after merge. Measured effect: tab-indented lines 5,924 → 0, trailing whitespace 2,088 → 0, mixed-indent files 104 → 0, double blank lines 158 → 0, over-long lines 1,343 → **80 remaining**. The pipeline has a fixed point (10 trial files re-processed to zero diff), so it can become a **CI check** rather than a migration.
- **Deliberately excluded from wave 1, still uncleaned**:
  - The **26 agent classes** — no `_alp` original to verify against by construction; two of them hold the collection-creation order that once cost 1,296 MWh. The **gate-mode verifier already covers them** (`tools\comment_verifier.py`: self-diff before/after, comments stripped, token-identical — the merge invariant of PR #18/#41).
  - The **files held back to keep Ate's [PR #39](https://github.com/Zenmo/lux2/pull/39) clean** (the brief says 15; the LIVE board's 14:31 row says 3 + 3 by name — the discrepancy is exactly the kind of thing your census must settle by naming them from `tools\format-targets*.txt` and the PR #41 diff).
- **Erik's own tool**: `anylogic-compiler`, a private Kotlin repo, status "can convert an ALPX to .java files" — a 1–3 h research task was planned and never run. Exercising his own tool and telling him so Monday is itself a trust deliverable.
- Comment state, so wave 2 doesn't re-claim finished work: 95 descriptions + 74 URLs restored (PR #32); of 135 plain Java classes, 135 comment-complete (PR #26); the remaining 208 comments sit on **unported** agents — they follow porting, not cleanup.

## What the plan must contain

1. **A census first**: the plan's first unit is measurement, not editing — name the held-back files, count remaining over-long lines per file, count public classes/methods without javadoc, list dead-code candidates (unused imports, unreachable members) with the tool that found each number.
2. **Wave-2 units, each with its gate**: agent-class treatment under the gate-mode verifier + `order_check` + full anchors; the over-long-line tail; javadoc where it adds information (never boilerplate); dead code as its own reviewable unit. Erik's 2-commit workflow (mechanical commit 1, judgement commit 2) for anything with judgement in it.
3. **The frozen floor, restated inside the plan as engineering**: F1–F6 (enum literal order, field-initializer order, collection creation, serial FP-summation loops…) never move; the static pre/post order check runs on every unit because anchors are blind to unexecuted paths.
4. **The fixed-point CI check**: a unit that turns the wave-1 pipeline into a CI job (re-run formatter → zero diff required), so the cleanup can never silently rot.
5. **The `anylogic-compiler` research task** as a timeboxed unit (1–3 h): what it would prove, what Monday's note to Erik says if it lands and if it doesn't.
6. **What to show Erik Monday**: the before/after numbers ready to paste, honest about what was NOT touched and why.
7. **Sizes**: AT per unit, HT = Erik's async review Monday.
8. **Decision points for Auke**, lettered (e.g. javadoc depth, whether dead-code removal waits for team ratification since deletions are the one thing a diff can't prove harmless to a reader).

## Hands-off list (identical in all four prompts — the plan must respect it and say so)

- **[PR #42](https://github.com/Zenmo/lux2/pull/42) is Auke's own — hands off entirely.**
- **[PR #39](https://github.com/Zenmo/lux2/pull/39) and its loader files are Ate's to merge** — the held-back files stay held back until he has; the plan schedules them as a conditional unit "after #39 merges", never before.
- Issues #4, #9, #10, #13 are Ate's ground; #1, #2, #3, #5, #7 are Erik's design ground — proposals at most, never built.
- **No engine number moves.** The frozen physics floor F1–F6 never moves. Bug-compatible behaviour stands until the team rules otherwise (behaviour changes only via a lettered A-04 dossier answer from Auke).

## Style of the plan note

Numbers first; every claim carries its evidence (file:line, PR link, or measured value with the sha it was measured on); AT/HT split, never human-time equivalents; English; simple language, jargon in parentheses; sized units with done-when and gate.
