# Session log — svelte-check in CI (K1 no-regret item 1)

**Date:** 25 Jul 2026 · **AT:** ~35 min · **PR:** [#43](https://github.com/Zenmo/lux2/pull/43), merged 14:58 UTC as `7a2f2a8` · **Branch:** `ci/svelte-check` (deleted) · **Files changed:** 1 — `.github/workflows/ci.yml`

## What was delivered

A third CI job, `frontend types (svelte-check)`, parallel to `compile + fast tests` and `anchors`. Node only, no Java, no Gradle.

## Numbers first

Baseline measured before the change, fresh checkout in CI, `svelte-check --tsconfig ./tsconfig.json` in `frontend/`:

| files | errors | warnings |
|------:|-------:|---------:|
| 161 | 0 | 1 |

The one warning is `frontend/src/lib/components/ControlPanel.svelte:21` — `state_referenced_locally` — the known one the day-1 sessions accepted. (A warm local run reported 166 files; the cold CI number 161 is the one written into the workflow.)

Job durations, final green run [30162423213](https://github.com/Zenmo/lux2/actions/runs/30162423213) on `0eb33e0`:

| job | duration |
|-----|---------:|
| frontend types (svelte-check) | 20 s |
| compile + fast tests | 3 m 09 s |
| anchors | 7 m 16 s |

Cold-cache first run [30161913507](https://github.com/Zenmo/lux2/actions/runs/30161913507): svelte-check 26 s, build 3 m 14 s, anchors 6 m 50 s. Post-merge run on main [30162706431](https://github.com/Zenmo/lux2/actions/runs/30162706431): 27 s / 2 m 57 s / 6 m 24 s, all green.

## Threshold chosen: strict, and why

The tree is clean apart from that one warning, so the job fails on **any error** and on **any warning above the baseline of 1**. There was no pile of pre-existing warnings, so the "errors only" fallback would have given away the stricter half for nothing. The baseline lives in the workflow as `BASELINE_WARNINGS: 1` — raising it is a visible line in a diff, and the step prints a note when the real count drops below it, so a fix can be locked in.

Mechanics: `svelte-check`'s own exit code covers errors (measured: 0 on the clean tree, 1 with a type error, identical with and without `--threshold error`). It does **not** fail on warnings — measured, `--threshold warning` still exits 0 with the ControlPanel warning present. So the step parses the machine-output `COMPLETED … N ERRORS … M WARNINGS` line and compares the counts itself. A missing `COMPLETED` line (crash, truncated output) is also red, so a broken tool cannot pass as green.

## Red proof — it provably goes red

Scratch commit `56586a2` added `frontend/src/__ci_redproof.ts` containing `export const answer: number = "forty-two";`

Run [30162168778](https://github.com/Zenmo/lux2/actions/runs/30162168778) — failure, and only in the new job:

```
ERROR "src/__ci_redproof.ts" 1:14 "Type 'string' is not assignable to type 'number'."
COMPLETED 162 FILES 1 ERRORS 1 WARNINGS 2 FILES_WITH_PROBLEMS
files checked: 162 | errors: 1 | warnings: 1 (baseline 1)
RED: 1 type error(s). The gate allows 0.
```

svelte-check red in 28 s; `compile + fast tests` (2 m 25 s) and `anchors` (6 m 52 s) both stayed green in the same run — which is exactly the independence the job was added for. Reverted in `c58356c`; the file is not on main.

## Thing worth knowing: `--no-workspaces`

The repo-root `package.json` declares an npm workspace at `backend/shared/build/dist/js/developmentLibrary` — a Gradle build output that does not exist in a fresh clone. Plain `npm ci` inside `frontend/` therefore resolves to the workspace root and dies with `EUSAGE: The npm ci command can only install with an existing package-lock.json` (the root lockfile is untracked). The job installs `frontend/` standalone from its own committed `frontend/package-lock.json` with `npm ci --no-workspaces`: 88 packages in 5 s, and 0 errors, so the frontend genuinely does not import the shared JS dist at type level.

`actions/setup-node@v4` with `cache: npm` keyed on `frontend/package-lock.json` does the caching.

## Not done, on purpose

- Not registered as a required status check — branch protection is unavailable on this plan (403, measured 25 Jul). The job runs and is visible.
- No file under `frontend/src/` and no line of `frontend/package.json` was changed in the final state (agent A-16 was concurrently working there on `a16/bilingual`).
- The ControlPanel warning was not fixed — out of territory. If it ever gets fixed, drop `BASELINE_WARNINGS` to 0 in the same PR.

## Follow-up worth putting on the Task board

None required by the threshold choice (the strict gate is already in place). Optional: once `ControlPanel.svelte:21` is fixed, lower `BASELINE_WARNINGS` from 1 to 0 — the job prints a reminder when the real count is below the baseline.
