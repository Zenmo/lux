# Session log — `:shared` production dist (K1 no-regret item 2)

*25 July 2026. Branch `build/shared-production-dist`, commit `39b292a`, merged as `e969d4b` via [PR #44](https://github.com/Zenmo/lux2/pull/44). Worked in an isolated worktree; the shared checkout at `C:\dev\lux2` was never switched or committed from.*

## What changed

Two lines in `C:\dev\lux2\package.json` — the npm workspace path and the Gradle task `build:shared` calls:

- `backend/shared/build/dist/js/developmentLibrary` → `…/productionLibrary`
- `:shared:jsBrowserDevelopmentLibraryDistribution` → `:shared:jsBrowserProductionLibraryDistribution`

No other file in the repo referenced `developmentLibrary` (measured; only vault notes, left as historical record).

## Measured — both dists built from a clean `:shared` in this worktree

| | `.mjs` bytes | files | on disk incl. `.map` |
|---|---|---|---|
| development | **1,450,551** | 13 | 2,180,514 |
| production | **53,727** | 13 | 93,076 |
| saving | **−1,396,824 (−96.3%)** | | −2,087,438 (−95.7%) |

Reproduces the figures in [[Kotlin middleware — Track K research]] §3 exactly. The development dist's bulk is debug copies of libraries the template never calls — Kotlin stdlib 709 KB, kotlinx-coroutines 458 KB, kotlin-browser 190 KB — which the production build dead-code-eliminates to 51 KB of stdlib.

**Build time: no penalty.** Both Gradle tasks 1 s warm and 1 s from a clean `:shared`.

## The honest caveat — shipped bundle delta is zero

`frontend\dist` is **byte-identical before and after**: 10,230,546 bytes both ways, same md5 on the main chunk (`6c80008c0553d6c056d423f657d0eac1`). Nothing under `frontend\src` imports `sharedLogic` (0 references, measured — matches the research note).

So the −96% is real but lands in what `npm install` materialises and what `build:shared` produces, **not** in what a browser downloads. It converts into a page-weight saving the day the frontend actually imports the module. Recorded so no one reads the headline as a −96% page weight.

## Verified

| Check | Result |
|---|---|
| `npm install` at root | OK — `node_modules/sharedLogic` → `productionLibrary` |
| `import 'sharedLogic'` from Node | OK — `new Greeting().greet()` returns a string; the 54 KB artifact works through workspace resolution |
| `npm run build` in `frontend\` | **green** — `svelte-check` + `vite`, 761 modules, 2.05 s |
| Dev server (vite, port 5199) + browser | page renders, title `LUX energy twin`, 37 controls, 3 chart canvases, **0 console errors** |
| `bash tools/gate-commit.sh` | **GREEN on `39b292a`**, 21 s |
| CI on the pushed head | **both green on `39b292a`** — compile + fast tests 3 m 19 s, anchors 7 m 34 s. No `svelte-check` job existed at push time |

**Not checked:** the backend on 8080 was down, so the app served its built-in static snapshot and no live `/catalog` or `/results` call was exercised. No screenshot — the browser pane was not compositing in this session, so the render was verified through page DOM text and the console instead of an image.

The two dist manifests are identical (same package name `sharedLogic`, same `main` and `types`), so this was a drop-in swap needing no import changes.

## Finding, not fixed here

`npm run build` and `npm run build:shared` **at the repo root** fail on Windows, before and after this change: `'.' is not recognized as an internal or external command` — `./gradlew` does not resolve under `cmd.exe`. Confirmed identical on `main` with the development task by stashing the change and re-running, so it is untouched by this work and was out of scope. A separate one-line fix (`gradlew` instead of `./gradlew`, or a `.bat` shim) would make the root chain work. `npm run build` inside `frontend\` — the actual gate — is green.

## Scope

Build hygiene on a **45-line Kotlin Multiplatform template** module. **Not** the Kotlin middleware decision — that is Auke's card **A-04**, and nothing here pre-empts it: no DTOs, no `jvm()` target, no architecture chosen. The PR body says so explicitly.
