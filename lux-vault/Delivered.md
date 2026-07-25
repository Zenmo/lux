# Delivered

*Which output exists, where it is (full path), and which version is "the good one". Attachments (images, screenshots) go to `lux-vault\assets`, kept out of git.*

## The repository

- **`C:\dev\lux2`** — git, branch `main`, seven commits (all 23 July 2026, all by Erik van Velzen) plus this vault's commits. Structure in [[Repo map]].

## Contents

| What | Where (full path) | Note |
|---|---|---|
| Documentation vault | `C:\dev\lux2\lux-vault\` | This vault. Open in Obsidian as a folder-vault at exactly that path. |
| Working agreement | `C:\dev\lux2\lux-vault\Workflow.md` + `C:\dev\lux2\CLAUDE.md` | `CLAUDE.md` is only the loading hook; the agreement itself is the note. |
| Backend | `C:\dev\lux2\backend\` | Gradle, rootProject `lux`: `:shared` (Kotlin Multiplatform), `:merged` (Java engine + loader + API), `:anylogicstub`. |
| JSON API | `C:\dev\lux2\backend\merged\src\main\java\energy\lux\server\CatalogServer.java` | Seven endpoints on port 8080. Start: `cd backend` then `.\gradlew.bat :merged:runCatalogServer`. |
| Frontend | `C:\dev\lux2\frontend\` | Svelte 5 + Vite 8 + Tailwind v4, port 5175. Start: `npm install --include=dev` then `npm run dev`. |
| Design system | `C:\dev\lux2\frontend\src\lux\` | LUX tokens, components, dataviz tokens, fonts. |
| Model input data | `C:\dev\lux2\backend\merged\data\` | `Demo_Bedrijventerrein-main\` and `Demo_Woonwijk-main\`, each with its own README. |
| Map data | `C:\dev\lux2\frontend\public\data\` | GeoJSON per dataset (buildings, chargers, congestion, feeders, net, outages) plus `*.roofs.glb` 3D roof meshes. |
| Commit gates (4 instruments) | `C:\dev\lux2\tools\gate-commit.sh` · `C:\dev\lux2\tools\gate-chain.sh` · `C:\dev\lux2\tools\wait-for-ci.sh` · `C:\dev\lux2\.githooks\post-commit` | Prove the *commit*, not the open files. Compile-only (3–19 s, no anchors, no RAM mutex). Red/green proved on PR #39's chain; rules in [[Workflow]], reasoning in [[Proposal - gate the commit, not the desk]]. Activate the hook per clone: `git config core.hooksPath .githooks` |
| Human entry point | `C:\dev\lux2\README.md` | Prerequisites and start instructions. "Run containerized" is still `(todo)`. |
| Machine-2 install guide | `C:\dev\lux2\lux-vault\Machine 2 setup.md` | [[Machine 2 setup]] — click-by-click for a fresh Windows machine: winget lines, GitHub + Claude logins, clone, the gitignored survey fixture (sha256-checked), backend/frontend verification, Obsidian vault, optional AnyLogic. |
| UI term worksheet (NL-EN) | `C:\dev\lux2\lux-vault\Plans\Worksheet - UI terms NL-EN.md` | [[Worksheet - UI terms NL-EN]] — all 238 rows from PR #42 (`labels.ts` @ `53a4278`), editable by typing over a cell; ingest workflow + frozen-Dutch rule at the top. Master stays `C:\dev\lux2\frontend\src\lib\i18n\labels.ts`. |
| UI text management research | `C:\dev\lux2\lux-vault\Plans\Research - UI text management (NL-EN).md` | [[Research - UI text management (NL-EN)]] — industry practice (translator context, formats, client-vs-server, Kotlin/KMP verdict), the measured ≥345-string gap, options A–E for card A-19. |
| Architecture review + forward plan | `C:\dev\lux2\lux-vault\Plans\Architecture review - LUX v2 forward plan.md` | [[Architecture review - LUX v2 forward plan]] — 30-agent review (164 findings, 5 adversarial judges, measured on `317c645`): record corrections, layer-by-layer architecture verdicts, seven arcs of advice, the seven-day pick list (serves Prompt 4). Sitting-1 GO given 25 Jul 23:50 (card A-21, "A"); the letters sitting (§7 sitting 2) still open. |
| API contract inventory (groundwork for Erik's [#2](https://github.com/Zenmo/lux2/issues/2)) | `C:\dev\lux2\lux-vault\Plans\Contract inventory - the 9 API endpoints.md` | [[Contract inventory - the 9 API endpoints]] — all 9 endpoints' request/response key trees, measured on `bc04574`: **245 distinct key names, 1,093 key paths** (`/capacity-sharing` 224 · `/company` 216 · `/scope` 170 · `/values` 165 · `/results` 165 · `/coop` 73 · `/catalog` 45 · `/geo` 32 · `/datasets` 3), with Java-side type, nullability and consuming frontend file per key. 59 paths no frontend file reads; 3 error shapes over 6 status codes. Neutral markdown, deliberately not OpenAPI. Delivered `708ca20`. |
| Visual-redesign plan (Prompt 3 deliverable) | `C:\dev\lux2\lux-vault\Plans\Plan - visual redesign of the five screens.md` | Measured baseline on `317c645` (104 hex / 49 inline styles / Mulish body font never loads), font letter F, reference letter R, units E0–E8 with per-unit gates, AT 9–14 h est. Waiting on card A-20. |
| GUI proven complete - proof note | `C:\dev\lux2\lux-vault\Plans\Proof - GUI tour 25 July.md` | [[Proof - GUI tour 25 July]] - the executed result of [[Plan - GUI proven complete (dummy data declared)]]. Measured on `933ab2d` (backend) + `adac25b` (frontend): **8 of 8** map layers live, **13 of 14** filters, **15 of 17** charts, **40 of 43** company controls (was 13), **1** badged element in the whole app. Vehicle sliders and the trip configurator wired and proved end-to-end in the browser. No screenshots - the note says why. |
| Dummy-data register | `C:\dev\lux2\frontend\src\lib\demoData.ts` + `DemoBadge.svelte` | The one place that lists every element on screen not fed by real engine output - today exactly **one** row (the CUSTOM map layer's example fill). Its row count is asserted at TYPE level, so a leftover dummy or an undeclared badge fails `npm run build`, not memory. Badge is text + glyph, never colour alone. |
| Trip configurator (engine side) | `C:\dev\lux2\backend\merged\src\main\java\energy\lux\scenario\TripConfiguration.java` | Port of `f_confirmVehicleTripsConfiguration` + the `J_CustomTripTrackerGenerator` week-grid arithmetic + the tracker swap + reset-to-original. Reached through the additive `tripConfig` key on `POST /company`. Measured: 70 CAR trackers replaced and restored on connection 1122; 13 on 1115 from the browser. |
| Neighbourhood polygons (read-only) | `C:\dev\lux2\backend\merged\src\main\java\energy\lux\loader\NeighbourhoodRegions.java` | The client-side half of `f_createGISRegions`, done in the API layer because the loader files are PR #39's ground. Feeds `/geo.regions[]` + a per-connection `regionId`. Bedrijventerrein: Dordtse Kil III = 219 connections; Woonwijk: Waldijk = 711. |
| Marathon board updater | `C:\dev\lux2\tools\board.sh` | The one writer path for [[LIVE - marathon progress board]] + [[Marathon 25-26 July and week plan]]: `refresh` (machine heartbeat between the AUTOBEAT markers; commits only on substance, `[skip ci]`) · `land "msg"` (hand edits) · `digest` (instruments for prose refreshes) · `watch [s]`. Pathspec commits — only ever the two notes; lock that only board-writers take. Measured on `52c1c05`: refresh 6.2 s, digest 4.4 s, land 2.6 s. |
| End-of-day janitor | `C:\dev\lux2\tools\sweep.sh` | Auke runs it on Claude's prod (chat Run button or any terminal): `bash tools/sweep.sh`. Kills stray vite dev servers, removes orphaned worktree folders, safe-deletes branches merged into `main`, prints a number per step; never force-deletes — squash-merged leftovers become advisories naming the hand command. Proven 25 Jul: planted dummy folder + dummy branch removed, both open-PR worktrees untouched. Kill path with live targets unverified in-script (the identical query killed 12 from Auke's console the same evening). |

## Neighbours (not part of this repo)

- **`C:\dev\lux-refactor`** — the predecessor: headless AnyLogic-free port with its own `CLAUDE.md`, `docs\` tree, golden master and parity harness. Archive to consult, not active v2 content. See question E in [[Decision archive]].

## The "good" versions

- **The full stack runs on this machine, verified 25 July 2026**: backend on 8080 (businesspark loads in 10.6 s, 223 GCs, year run 9.6 s, balance closes at 1.5e-11 MWh), frontend on 5175 (KPIs match the engine log, zero console errors). Measurements in [[Log]]. Start the frontend via `.claude\launch.json` (config `lux-frontend`) or the README commands.
