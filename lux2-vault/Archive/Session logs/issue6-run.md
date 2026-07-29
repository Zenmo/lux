# Session log — #6 easy way to run (`start-lux.bat`)

Marathon session for issue #6, the Monday demo vehicle. Isolated worktree, branch
`issue6/one-command-start`, rebased on `origin/main` (4d665bc). No backend or frontend source was
touched; the only files added are the two start scripts in the repository root.

## What was built

| File | What it is |
|---|---|
| `start-lux.bat` (repo root) | The thing you double-click. Picks a PowerShell, passes options through, and keeps the window open on a failure so the message stays readable. |
| `start-lux.ps1` (repo root) | The actual work: 9 prerequisite checks → always compile → engine window → web UI window → wait until both answer → open the browser → stop both on Ctrl-C. |

Options: `-NoBrowser`, `-BackendPort` / `-FrontendPort` (or `LUX_BACKEND_PORT` /
`LUX_FRONTEND_PORT`), `-TimeoutSeconds`, `-Stop`.

The README's "Run locally" gained the one-command block **above** Erik's manual instructions, which
stay verbatim; "Run containerized" now says in one sentence that no container setup exists yet and
that it is the remaining follow-up on issue #6.

## Numbers (measured 25 Jul, machine 1, during the marathon — 15 other java processes, CPU 73–83 %)

Measured on ports 8090/5190: port 8080 was held by another marathon session's catalog server
(worktree `agent-aea727af2114aa8de`) for the whole window, and killing another session's server was
not on the table. That collision is itself a measurement — see the prerequisite check below.

| Run | State | Total to browser-open | compile | npm install |
|---|---|---|---|---|
| cold 1 | empty worktree (no `node_modules`, no `build/`) | **42.5 s** | 20.5 s | 15.7 s |
| cold 2 | same, after rebase on latest main | **42.2 s** | 13.9 s | 17.7 s |
| warm 1 | second start | **31.7 s** | 2.2 s | skipped |
| warm 2 | second start | **46.3 s** | 4.1 s | skipped |
| warm 3 | second start | **39.3 s** | 2.6 s | skipped |

**Reuse is proven; total wall-clock is not the place to see it.** The part reuse touches — compile +
install — goes from **31.6 s cold to 2.6–4.1 s warm** (Gradle: `3 actionable tasks: 3 up-to-date`,
configuration cache reused; npm install skipped because `frontend\node_modules` exists). What
dominates the total is the engine loading the demo data set (~25–40 s), and that varies with machine
load, which during these runs was heavy. In a cold run that load overlaps with the npm install, so a
cold total *hides* it; in a warm run nothing overlaps it any more, and warm 2 (46.3 s) therefore came
out slower in total than cold 2 (42.2 s) on a busier machine. Numbers on an idle machine will be
lower across the board.

## Verification

- **9 of 9 prerequisite checks pass** on this machine: Java present, Java ≥ 17 (measured 25), Node
  present, Node ≥ 20 (measured v26.4.0), npm present, `backend\gradlew.bat` present,
  `frontend\package.json` present, engine port free, web UI port free.
- **Port-in-use path fired for real**, twice, on the very first attempt: `[FAIL] port 8080 is already
  in use by java.exe (pid 19984)` plus the fix hint, `1 of 9 checks failed - nothing was started`,
  exit 1, window held open by `pause`. The other session's server was left running.
- **Red compile stops everything** (the predecessor's documented trap — a start script that quietly
  runs yesterday's classes). Injected a syntax error into
  `backend\merged\src\main\java\energy\lux\app\RunCatalogServer.java` with compiled classes present
  from an earlier run, then started: Gradle printed `RunCatalogServer.java:23: error: class,
  interface, enum, or record expected`, the script printed *"Nothing was started: LUX will not run an
  old build behind your back"*, exit code 1, **ports 8090 and 5190 stayed free** — no window opened.
  Error reverted afterwards (`git checkout --`, tree clean).
- **The app is live, not a static fallback.** Browser on `http://localhost:5190/`: network shows
  `GET /catalog`, `/results`, `/geo` on `localhost:8090` all 200, zero console errors, and the page
  reads Productie **37.984 MWh** — the BUSINESSPARK anchor (37983.879…) — with Balanssluiting ≈ 0.
- **Stop works.** `start-lux.bat -Stop` named and killed exactly the two servers
  (`stopping java.exe (pid …) on port 8090`, `stopping node.exe (pid …) on port 5190`, `both ports are
  free again`), and left the other session's process on 8080 untouched. The launcher then noticed its
  engine was gone, ran its cleanup block (`Stopping LUX ... Stopped.`) and exited 0 — the same
  `finally` block Ctrl-C runs.

## One bug found and fixed inside this session

First cold run set the frontend's engine URL through cmd (`set VITE_ENGINE_API=http://localhost:8090 &
call npm …`). cmd hands the value **everything up to the `&`, including the space**, so Vite served
`"VITE_ENGINE_API": "http://localhost:8090 "` — a URL with a trailing space. Every engine call from
the browser would fail and the UI would fall back to its static snapshot *without saying so*: exactly
the silent-stale-build failure class, one layer up. Fixed by setting `$env:VITE_ENGINE_API` in
PowerShell before `Start-Process` (children inherit it), re-measured: value is now clean and the
browser check above proves the live path.

## Honest limits

- Windows only. Linux/macOS keep the manual README steps; the `.bat` says so.
- Measured on machine 1 only, on ports 8090/5190 (8080 was occupied by another session all session
  long). The default-port path differs only in the two numbers.
- Ctrl-C cleanup is the same `finally` block that was measured running end to end (via the
  server-died path above); a keystroke-level Ctrl-C injection was not run.
- Closing the launcher window with the X does **not** run the cleanup: PowerShell gets no chance.
  The two server windows then stay up, and `start-lux.bat -Stop` clears them; the next start also
  detects the busy port and says exactly that. Documented rather than hidden.
- `npm install` hoists packages to a root `node_modules` and writes an untracked root
  `package-lock.json` — npm workspace behaviour from the existing root `package.json`, identical to
  running Erik's manual instructions. Not committed, not changed.
