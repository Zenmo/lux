# Architecture review — LUX v2 forward plan

*Status: **sitting 1 GO** (Auke, 25 Jul 23:50, "A — of course"): Arcs A/D/E + the §5 tool ports are cleared; A1 and the Arc E contract inventory started that night, the build-touching rest queues behind the wave-2 overnight run ([[Task board]]). §7 sitting 2 (the letters) still open. · Written 25 Jul 2026 evening by Fable on Auke's instruction: "build on the marathon plan, sketch what should happen in the near future to make this port all it could be and the code future-proof — all the architectural insight you can muster." · Audience: Auke, Erik, Ate. · Index: [[Plans]] · Builds on: [[Marathon 25-26 July and week plan]] (v4) and [[Strategy — LUX v2]] — nothing there is re-derived here.*

*Method, measured: 30 read-only agents in two fleets (6 source-census + 12 code readers + 7 comparative/industry researchers + 5 adversarial judges), 3.24 M tokens, ~35 min research wall-clock, 0 errors. 164 findings; 102 passed all five judges, 60 were corrected by a judge (corrections folded in below), 2 were killed as stale/duplicate. Every number was measured on `main@317c645` unless a different sha is named. This repo merges many times a day — re-verify a count before building on it.*

---

## 0. TL;DR — the ten calls that matter

1. **The port is further along than our own boards say.** Four of the "6 blocked engine modules" (tariffs, taxes, CAPEX/OPEX, CO₂) have been ported and rendering since the first commit; GTO and gelijktijdigheid charts are already served by the backend. The week-after backlog re-measures at **~18–32 h AT, not ~31–61 h** (§2).
2. **The engine's architecture is healthy and already library-shaped.** The model package imports nothing above it (0 imports, measured); exactly **3 process-wide mutable statics** exist; the AnyLogic compat stub is **405 lines in 12 files** and should be declared *permanent and frozen* — strangler-fig "modernization" of it would be wrong (§4.2).
3. **The real structural debt is the untyped seam**, and it compounds: 248 hand-built JSON keys (**+150 % in one weekend**), 61 hand-copied frontend types, every API call `Promise<any>`, three error shapes across 21 sites, no versioning. The design is Erik's (#2); the groundwork — a contract inventory and endpoint snapshot fixtures — is safe now and serves every design outcome (§5 Arc E).
4. **A new fact reorders deployment:** the committed woonwijk dataset contains **address-level personal data** (street + number + postcode + per-address kWh/gas + energy label, 711 rows). Under Dutch AVG guidance that makes auth a **compliance gate**, not a convenience, before any shared URL (§5 Arc F).
5. **The verification net is deep on one path and blind elsewhere:** anchors pin 2 of 5 headline totals; scenario switching has **zero** coverage; 1,886 lines of serializer/API code are untested; the frontend has **0** tests; enum order (F1) has no standing CI guard. §5 Arc D ranks the fixes by protection-per-hour — all test-only, floor untouched.
6. **Two measured predecessor fixes were re-lost in the port:** `/geo` blocks under the run lock again (was fixed 18 Jul: 12.5 s → 0.05 s) and woonwijk loads cold (~16–30 s first click). Cheap restores, one RNG caveat (§5 Arc A).
7. **The parity evidence can be lost in one disk failure:** the 2.4 GB golden archive lives only in `C:\dev\lux-refactor\golden\` on machine 1, and lux-refactor's master is **20 commits ahead of the remote, unpushed**. Highest preservation risk in the project; Auke's hands, ~1 h (§5 Arc A).
8. **Auke's open decisions concentrate into one sitting** (~60–90 min): the letters batch in §7 unblocks five workstreams at once. Nothing in this note interrupts him beyond §7's two sittings.
9. **Hands-off becomes mechanical:** before any build unit starts, diff its file list against open PRs #39 and #42 (one `gh` command). PR #42 verifiably contains **App.svelte, main.js and lang.svelte.ts** besides labels.ts — three planned frontend items queue behind its merge because of this check (§8).
10. **§6 of this note is the seven-day master list Prompt 4 asked for** — categorized, evidence-linked, sized, strike-ready. No separate Prompt-4 session is needed unless Auke wants the standalone note anyway.

## 1. Corrections to our own record — write these into the register and boards

Our boards drifted from the code. Each row: the circulating claim → the measured truth.

| Circulating claim | Measured truth (evidence) |
|---|---|
| "6 engine modules block financial charts, 10–20 h" | **4 of 6 ported and rendering since `ed7021e`**: tariffs (`RapidRunSerializer.java:964`, `J_GridOperatorTariffsEnexis_2025`), taxes (`J_AVGC_Economic_data.java:113-127`), CAPEX/OPEX (`:925-952`), CO₂ (`:631-709`); all four economic charts + CO₂ `available:true` in `results.ts:104-120`. Only **EnergyCoop finance** is unported (9 functions ≈ 455 lines) — and its finance loop is **commented out upstream**, so porting it now adds dead code. Residual: 0–4 h, optional. |
| "3 chart types wired to nothing" | Only **gespreksleidraad** is real (0 backend matches). GTO and gelijktijdigheid are **already served** (`RapidRunSerializer.java:278-299`); the frontend notes claiming otherwise (`results.ts:93-101`) are measurably stale. |
| "~37 loader functions unported across 7 subsystems" | **43 measured by name-diff** (133 in the original, 43 with no lux2 counterpart, ~6 renamed): 9 `f_reconstruct*` + 6 GIS-drawing are candidates-for-never-port (dead AnyLogic machinery — Ate confirms), 3 are the Excel path, the rest misc. |
| "~50 scenario names hardcoded in 17 files" | **83 occurrences in 27 runtime files** (backend 73/23, frontend 10/4). Load-bearing: `SliderCatalog.java:476-478`, `BusinessparkScenario.java:43-58`, `App.svelte:740`, `ResultsPanel.svelte:59`. |
| "9 missing sliders, 2–4 h port" | A **re-port, not a port**: all 9 exist fully implemented in lux-refactor's spike `SliderCatalog.java` (1,215 lines, 38 rows vs lux2's 29). 1–2 h — **after** a one-time collision check: two agents located the transplant differently (catalog-side vs `HeadlessLoader:969`, a PR #39 file). Settle by diffing the transplant's file list against PR #39 before starting. |
| "3 future scenarios have no goldens" | The goldens **exist on disk** (3 × ~150 MB, SHA-256'd in `golden/MANIFEST.md`, captured 14 Jul). What's missing is the 3 anchor tests — and because lux2 uses its own seed `20240714L`, they pin lux2's own outputs as regression floors, **never** as an AnyLogic-parity claim. |
| "7 endpoints" | **9** (`createContext` ×9, `CatalogServer.java:107-115`); the class javadoc lists 6. |
| Week-after total "~31–61 h" | **~18–32 h AT** re-measured ([[Marathon progress board - the 25-26 July run]] rows corrected per above). |

Also corrected in passing: 10 committed `.class` files (not 12); `Plan - GUI proven complete (dummy data declared).md` now exists (Prompt 1 delivered during this review); svelte-check is already CI job 3.

## 2. Where the port stands — marathon v4 audit

Everything below is measured against the plan's own names (PR states via `gh`).

**Done:** Phase 0 (0.1/0.2/0.3a/0.3b/0.6), Track A (#26/#32/#35/#36 — issue #11 closed, 74/74 URLs + 95/95 descriptions), Track C (#34 trial + #41 full run, order_check 210/210), Track G (5/5 screens, PRs #17/#25/#37/#38/#40, 0 reverts), Track K research, #6 run script (machine 1, 42 s cold), 4 dossiers written, commit gates, RNG per-load reset, PRs #43/#44/#45 beyond plan.

**Open, with owners:** PR #39 waits on Ate (green on `f6a6f524`); PR #42 is Auke's own; A-04 letters + Track K decision (Auke); [[Port completeness register]] still the 16-line stub and the #14 coverage census doesn't exist (both helpers were stopped by Auke — restart needs his go-word); Monday summary unwritten (Fable writes it personally); proposal notes #1/#9/#4 never written; remake reference material gone (clones lost with a closed session, 0 screenshots); laptop cold-start of `start-lux.bat` never recorded; plan prompts: 1, 2, 3 fulfilled — 4 is served by §6 here.

**Calibration, measured both columns:** day-1 estimates overshot — mechanical fan-out ran **4–8× faster than planned** (safety net 2–3 h → 1 h 20; delta maps + specs 6–9 h → 48 min; behaviour layer 6–10 h → 1 h 05). Caveat verbatim from the board: extrapolated from 2 h 20 of data; judgement work and Auke-gated work have **no measured precedent**. §6 therefore shows plan-style numbers and marks which rows are the mechanical kind.

## 3. The architecture today, layer by layer

Each layer: what is, then the verdict. Full file:line evidence lives in the findings (see §9).

**3.1 Build system — current and healthy, with loose screws.** Gradle 9.6.1 (latest stable), Kotlin 2.4.10, JDK 25 pinned in three aligned places, config+build cache on, test task deliberately uncacheable so anchors always run. Debts: the root `package.json` (Erik's file, `d1cb...`) offers a broken second entry point (`./gradlew` fails on cmd.exe; root `npm start` calls a script that doesn't exist; the workspace points at a gitignored build output) — a 3-option proposal for Erik, not a unilateral edit; no `java { toolchain }` block anywhere (the pin is implicit — one commit fixes it, heads-up to Erik); version split-brain (hardcoded versions beside a half-used catalog); 10 committed `.class` files; the 28 MB vendored vallum jar (Erik could publish it to GitHub Packages).

**3.2 Engine — a cleanly layered verbatim port; modernize around it, never in it.** 249 files; ten largest: HeadlessLoader 3,721 · EnergyModel 1,558 · J_RapidRunData 1,450 · EnergyCoop 1,390 · RapidRunSerializer 1,343 · GridConnection 1,288 · SliderCatalog 1,143 · SliderEffects 1,062 · VehicleScenario 874 · CatalogServer 743. Dependency direction strictly one-way (model imports **zero** classes from loader/catalog/server). Exactly three process-wide mutable statics: `Agent.RNG`, `SliderEffects.publicChargersStubDiverged`, two never-written doubles in `J_HeatingFunctionLibrary` — one-model-per-instance is *three statics away*, and the RNG one is A-04 dossier option C. The **F1–F6 floor now has street addresses** (41 `OL_*` enums; `EnergyModel.java:18-293` field region; `createChargingStations` `HeadlessLoader.java:1017-1093` where the 8-charger reorder once cost 4,835→3,539 MWh; `ZeroAccumulator.java` += loops; 5 reflection files) — these belong in [[Repo map]] so a dev can know a file is untouchable *by name*. Five stub quirks look like bugs and are bit-faithful on purpose (planar `getNearestAgent`, `roundToInt=floor(x+0.5)`, radius `6378137.000000001`, rewinding `TextFile.close()`, `randomTrue(1.0)` consuming a draw) — same Repo-map table. The stub (405 lines) is the seam that makes the engine testable without AnyLogic: **permanent, frozen, hands-off like the floor.** EnergyModel's God-object shape is F2/F5-frozen — encapsulation refactors there are structurally impossible without a dossier; cleanup budgets belong in catalog/results/server/loader instead.

**3.3 Loader & data — one 3,389-line class that Ate is rewriting; everything queues.** PR #39 splits HeadlessLoader (+36/−2,881) into 7 classes — **all loader build-side work is frozen until Ate lands it** (the free lane: ZeroDatabase, ProjectConfig, CatalogServer, fixtures, tests). Onboarding a new customer project today costs **9 steps in 6 places and still needs AnyLogic** to produce the db.script — the exact dependency v2 exists to shed; this is the business-case blocker and the shared motivation for Erik's #1/#3/#7. Projects-as-configuration's hard part is **scenarios, not data**: a `project.toml` can carry names and presets in a week; it cannot carry "activate GB1 and convert 3 trucks to H₂" (`BusinessparkScenario.java:43-58`) — that config-vs-code line is Erik+Ate's Monday conversation, and an inventory table should exist before it. The survey fixture fails **silent** (absent file → 0 surveys, one stdout line, plausible wrong totals) — a per-project `surveysRequired` flag is proposal-input for Erik.

**3.4 API — an honest prototype that grew 150 % in a weekend; Erik's design decides, groundwork is safe now.** One 743-line file on the bare JDK HttpServer: 4 threads, CORS `*`, wildcard bind, no auth, no versioning (one hardcoded string), sessions keyed **per dataset** (two browsers share one mutable model), same exception → 404/400/500 depending on endpoint, `/values` silently swallows unknown slider ids yet echoes them as applied (the `/company` endpoint was deliberately built the opposite, honest way), request bodies unbounded, and a 4-thread starvation shape (one recompute under the per-dataset lock can occupy the pool). The weekend's "thin, additive, swappable" constraint **verifiably held**: +303/−2 non-comment lines in CatalogServer, all 12 additions annotated PROVISIONAL — Erik can adopt, reshape or discard without unwinding anything; cite this Monday.

**3.5 Frontend — conventional, registry-driven, one hub too heavy; the blocked-honest pattern is the crown jewel.** Svelte 5 runes throughout, zero `svelte/store` imports — **already the 2026-convention state model, no migration debt**. Registry claims verified true for controls and modes (a new slider = a catalog row, zero frontend code; all 29 slider ids appear 0 times in the frontend — proof the payload-describes-itself pattern works here). The **blocked-honest pattern** — server emits all 43 company controls with 13 live / 30 blocked + verbatim reasons, test-asserted, rendered disabled with lock icon + label, never colour-alone — is the codebase's best architectural asset and should be ratified as a one-page team convention. Debts: App.svelte is a 1,371-line orchestrator (44 `$state` runes, six unrelated jobs) — and **App.svelte is in PR #42's file list**, so extraction queues behind Auke's merge *and* behind a test floor; `api.js` erases all payload types (`Promise<any>` ×12); the chart layer is the one non-data-driven screen (14-branch `{#if}` chain, per-project list a hardcoded constant — the seam comments already mark where Erik's #5 `projectSettings` would land); 206 hardcoded hex colours vs the token layer; i18n is 239 table rows + ≥345 strings outside (card A-19's ground, PR #42 hands-off).

**3.6 Verification — deep on one path, absent elsewhere.** What each instrument proves: anchors = 2 bit-exact totals per dataset + balance 1e-9, blind to compensating import/export drift, to per-agent misassignment, to every serializer field, and to all unexecuted paths; order_check = F1–F4, but only pairwise during formatting runs, wired into no CI job; svelte-check = types only; gates = convention (branch protection returns 403 on the free tier — a 3-option decision for Auke: Pro / public / accept). Zero tests on: SliderCatalog + CatalogServer (1,886 lines), applyScenario, all future scenarios, WW ingest counts, the whole frontend.

**3.7 Geo/map pipeline — works, bus-factor 1.** 20 static files (6.8 MB) all landed in one commit; the generators live only in flex-lab (`build_area_roofs.py` etc.) and **nothing documents that** — a third dataset blocks on Auke's memory. The static fallback snapshots are three engine revisions stale (a demo without the engine shows Zelfvoorziening ~0 % where the engine says 30.40 %). Two blocked overlays are one serialized field each away (`p_energyLabel` exists in the model, is never serialized). Only roofs declare source/licence; the outage layer's "12 months" claim ages silently.

**3.8 Security, ops, licences.** Personal-data finding (§0.4) is the headline. Bind/CORS/no-auth as in 3.4. Secrets scan: clean (0 real hits in 53 loose matches), but nothing guards the future — a gitleaks CI job is cheap. No LICENSE file; the predecessor's carefully-established position (zero_engine GPL-3, no AnyLogic jar ever committed, Zenmo copyright) never graduated into lux2 — one issue writes it down. HOLON fonts ship with unverified rights (letter F on card A-20 + one written question to HOLON). The "6 GB per model" folklore is debunked: measured in-use heap is **0.46 GB (BP) / 1.89 GB (WW)** — 6 GB is the parity CLI's envelope; measure server RSS before anyone sizes a VM.

## 4. The two structural bets for the future

Everything in §5 serves one of two bets — worth stating so the team can veto them consciously:

**Bet 1 — the engine stays a frozen library; the product grows around it.** One-model-per-instance (3 statics), the stub permanent, F1–F6 mapped, characterization tests over refactors inside the floor. New capability = new layers (catalog, serializer, API, UI), never edits inside the floor without a lettered dossier. This matches Ate's three-layer sketch (#13) and the iron rules; it also means "modernize the engine" proposals are permanently out of scope unless the team reopens the freeze.

**Bet 2 — the seam becomes typed and owned by Erik, and until his design lands we only do groundwork that serves every outcome.** Inventory, fixtures, error-taxonomy tables, session/RAM tables, measured payloads — descriptive artifacts. The one deliberate framing gift: the DTO question comes **before** the emitter question (every option needs the ~1,400 lines of hand-built maps to become declared types; KMP vs records+generator vs OpenAPI is secondary, and the Erik-vs-Ate "language war" dissolves into two separate questions — contract-module language, near-consensus; service-layer language, genuinely open inside #2).

## 5. What should happen — seven arcs

Per item: what · evidence/first step · size (AT; HT where human hands are needed) · gate. Owner markers: **[E]** Erik's design ground (proposal-input only) · **[A]** Ate's ground · **[AU]** Auke's decision · unmarked = Claude-buildable under the standing mandate once §7 sitting 1 says go.

### Arc A — Truth and preservation (start now; nothing here waits on anyone else)

| # | Item | Size | Gate |
|---|---|---|---|
| A1 | **Rebuild the register + #14 census with §1's corrections** — the two stopped helpers, restarted; every line done/partial/missing + evidence; gates the Monday summary | 1.5–2.5 h | Auke's go-word (he stopped them — silence is not consent) |
| A2 | **Preserve the parity evidence**: push lux-refactor master (20 commits), copy the 2.4 GB goldens off-machine (storage = Auke's pick), commit the SHA manifest into lux2 | HT ~1 h (Auke) | none |
| A3 | **Hygiene batch** (doc/test-only, one session): delete 10 `.class` files + gitignore; README — `npm ci --no-workspaces`, 12-line developer-checks section, `RemoteSigned -Scope CurrentUser` instead of Unrestricted; hook exec bit (`update-index --chmod=+x`); Machine-2 doc 3 fixes (223→225 etc.); CatalogServer javadoc 6→9 endpoints; stale CI job label; regenerate the 4 static fallback snapshots (sha in commit msg); toolchain block (heads-up Erik); Monday-pull recipe + which-OS question into the debrief note | 4–6 h | gate-commit + anchors green |
| A4 | **Monday packaging**: Fable writes the summary personally (embeds the two mandated say-out-loud items: PR #39 broke/fixed; RNG description); the 3 unwritten proposal notes (#1 with the measured import graph — the split is topologically ready, 0 model→upper imports; #9 AnyLogic-era wording; #4 not pre-shaping Ate's folder); the 9-step "what a customer costs today" slide; the additivity proof (+303/−2) | 3–5 h; HT: Auke reads 30 min, sends 3 personal messages | none |
| A5 | **Restore the two lost fixes**: serve `/geo` from a snapshot taken at session load (lock-free; was 12.5 s → 0.05 s) and warm woonwijk in the background — **with the RNG caveat**: the warm must serialize after the BP load completes (one static stream; a concurrent warm would interleave draws), or wait for A-04's letter | 1–2 h | Auke go (shipped behaviour) + Erik heads-up (`/geo` is PROVISIONAL) |

### Arc B — The letters sitting (§7 sitting 2 — Auke, once, ~60–90 min)

Unblocks: RNG option C + `/values` guard (A-04) · cleanup wave 2 (six letters, §1 of its plan) · visual redesign (A-20: F/R/go) · i18n hardening (A-19: B/C/D/E) · Track K disposition (default: note to Erik Monday) · playback decisions A4–A7 (fold into the A-20 sitting; predecessor defaults pre-marked) · UI_Battery bug-compat question. All letters are already carded — §7 just batches them into one sitting.

### Arc C — Finish the port (after #39 merges and the letters land)

| # | Item | Size | Gate |
|---|---|---|---|
| C1 | ~~9 sliders re-port from the spike catalog~~ **CLOSED 26 Jul — already done before this review was written**: all 38 rows landed id-identical to the spike in `933ab2d` (25 Jul 20:04, after the review's measurement sha). Measured in [[Port completeness register]]. | 0 h | — |
| C2 | Gespreksleidraad: serializer addition (daily-average series + benuttingsgraad) + 6-panel frontend | 2–4 h (port half unprecedented — range soft) | serializer keys routed via Erik [E]; screen needs Auke's go; Ate sanity-checks benuttingsgraad once |
| C3 | GTO + gelijktijdigheid chart wire-ups (backend already serves them) + fix the two stale `results.ts` notes | 1–2 h | Auke go (shipped UI) |
| C4 | Controls backlog in six measured clusters (UI_company remainder, settings-tabs, results micro-controls, shell remainder, Battery+Hydrogen after their dossier) — **~14 controls are decision-blocked, not build-blocked** (7 vehicle sliders vetoed 17 Jul) | 12–22 h | per-cluster Auke go; per-GC writes use PR #38's restore-exactly pattern |
| C5 | EnergyCoop finance: register as "dead upstream — port only when a coop-finance chart is commissioned" | 0 h now | — |
| C6 | Woonwijk money charts: blocked upstream (LIANDER has no tariff sheet in the AnyLogic source — authoring one is new model content) [A] | HT: Ate decides | — |

### Arc D — Verification hardening (test-only; ranked by protection-per-hour)

| # | Item | Size |
|---|---|---|
| D1 | Anchor tests assert all 5 totals (import/export/ΔStored are printed, never asserted — compensating drift is invisible today) | 0.3–1 h |
| D2 | Endpoint snapshot fixtures: sha-compare `/results` + `/catalog` JSON vs committed snapshots, both datasets (turns PR #45's one-off md5 discipline into a standing gate; the Zelfvoorziening bug is the proof this class of bug ships green) + one-command regeneration script | 2–4 h |
| D3 | Scenario anchors: pin every scenario on both datasets (applyScenario has zero coverage; BP-future reference floors self-baselined, sha named, never a parity claim) | 2–3 h |
| D4 | Enum-order (F1) characterization test: 41 `OL_*` `values()` sequences vs one committed golden, red-proved by swapping two literals | 1–3 h |
| D5 | order_check + formatter fixed-point wired into CI **before cleanup wave 2 starts** (its own docstring proves anchors can't see reorders) | 1–2 h |
| D6 | Woonwijk ingest pins (BP has 11 pinned counts, WW none — triage asymmetry) | 0.5–1 h |
| D7 | Frontend test floor, one merged unit: vitest on the pure modules (filters.ts 429 lines, results.ts slot rules, uimode dispatch, charts.ts transforms) + one Playwright smoke against **static-fallback mode** (no engine needed) asserting KPI text = anchor totals + empty-console check | 4–8 h; HT: Auke approves the new dev-deps (~5 min) |
| D8 | JaCoCo one-off census: which of the 43,814 lines the suite executes — turns "anchors are blind to unexecuted paths" into a per-package map | 1–2 h |
| D9 | SpotBugs one-off, report-only, top-10 findings curated **into the dossier format** (on verbatim code, true positives are exactly what bug-compat freezes — never auto-fix) | 2–4 h |
| D10 | gitleaks CI job (repo clean today; nothing keeps it that way) | 0.5–1 h |
| D11 | Rule for every future module port: lands **with its own pinned reference numbers in the same commit** (all current gates are MWh-blind to money/CO₂ code paths) | plan rule, 0 h |

### Arc E — The seam: Erik's #2 design pack [E]

Everything here is descriptive groundwork or proposal-input; nothing pre-empts the design. Deliver as one bundle on issue #2:
- **Contract inventory** (the flagship groundwork): all 9 endpoints' request/response key trees — 248 keys, observed types, nullability, consuming frontend file per key; neutral markdown, not OpenAPI (schema language is part of Erik's choice). 3–5 h.
- **Error-taxonomy table**: 21 measured send-sites, 3 shapes, the status matrix (same exception → 404/400/500) + a draft envelope generalizing `/capacity-sharing`'s `kind` pattern. 1–2 h.
- **Coverage map**: Erik's ~11 use-case families — 5 covered, 6 missing, and every missing one is *state/session-shaped*, so deferring the contract doesn't block #2 and adopting it doesn't deliver #2.
- **Session-model table with RAM prices**: (a) declared single-driver 0 GB · (b) per-user queueing over snapshots ~0 GB · (c) per-user models at measured in-use heap. Includes the 4 session members that accrued in ModelSession this weekend.
- **Payload/latency measurements** (needs a running server): bytes + cold/warm latency for all 9 endpoints, recompute time under lock. 2–4 h.
- **The DTO-first framing** (§4 Bet 2) + emitter fork: KMP `@JsExport` (Zenmo production precedent in lux-data-portal; four day-one rules: `@JsNoRuntime` interfaces, `Array` not `List`, no `Long`, `NON_EXPORTABLE_TYPE=error`) vs Java records + typescript-generator (no new language) — OpenAPI positioned as the later Ktor-era option; zod skipped in favour of D2's fixtures.
- Smaller proposal seeds: apply/run split + run button (both teammates' stated preference, validated in the predecessor); `/values` echo fix to the `/company` convention; `apiVersion` envelope field; `/datasets` as the real registry (4 hardcoded places today); the 2 one-field overlay unlocks; provenance stamp on results (git sha + seed + dataset sha); `RepoRoot` fallback → loud failure when packaging starts.
- HT: Erik ~2–3 h total to read and rule; that decision unblocks DTOs, error envelope, versioning, #8's skeleton.

### Arc F — Deployment, in dependency order [team]

F1 personal-data ruling on woonwijk (deploy behind auth always / businesspark-only on open links / confirm-in-writing the kWh are modeled) → F2 auth at the edge, not in CatalogServer (Cloudflare Access free ≤50 / Tailscale free 6 / oauth2-proxy if self-hosted; app-level auth would be throwaway code in a server #2 will reshape) → F3 session decision (from Arc E) → F4 issue-#6 packaging proposal [E]: compose file, temurin-25 + Caddy same-origin (kills CORS `*` and the build-time API base), loopback-default bind with `--host` opt-in (**check first** whether machine 2 reaches machine 1's server over LAN) → F5 measure server RSS with both datasets warm (12g/16g protocol) → F6 VM sizing from the measured number (Hetzner-class EU VM; usage-billed platforms cost 3–6× for an always-warm JVM). HT: one team decision each for F1/F2; Auke ~30 min account setup.

### Arc G — Cleanup wave 2 + visual redesign (already planned; queue relationships)

Both plans exist ([[Plan — AnyLogic cleanup wave 2]], [[Plan — visual redesign of the five screens]]) and wait on letters. This review adds only sequencing + tools: D5 (order_check CI) lands **before** wave 2; the loader trio stays frozen behind #39; the redesign's header/ControlPanel unit stays behind #42; port flex-lab's `byte-diff.js` (42 lines — move-proofs) and `shot.js` (screenshots as instruments) into `tools\`; write the English DESIGN.md adaptation (MUST/NEVER + Definition-of-Done; 206 hardcoded hex measured) into the redesign's execution; `git-hygiene.js` (stale worktree/branch audit — three finished marathon worktrees still stand) ported without flex-lab's auto-commit machinery.

## 6. The seven-day pick list (this is Prompt 4's master list — strike rows, reorder freely)

Totals first. "Mech" = the kind of work measured 4–8× faster than plan-style estimates; unmarked rows have no measured throughput precedent.

| Category | Items | Plan-style AT | Auke HT |
|---|---|---|---|
| Arc A truth & preservation | 5 | 10–16 h | ~1.7 h |
| Arc C finish the port | 6 | 16–30 h | ~0.5 h + letters |
| Arc D verification | 11 | 15–25 h (mech-heavy) | ~10 min |
| Arc E seam groundwork | 8 | 10–16 h | 0 (Erik 2–3 h) |
| Arc F deployment | 6 | 4–8 h + decisions | ~1 h team |
| Arc G wave 2 + redesign | (own plans) | 10–16 + 9–14 h | per their notes |
| **Total visible backlog** | **~40** | **~74–125 h plan-style** | **~3.5 h Auke, all batched** |

Reading: at marathon throughput the mechanical majority of this fits inside one focused week of parallel sessions; the calibration caveat from §2 applies (2 h 20 of data is not a law, and judgement/decision-gated rows don't accelerate). The genuinely serial spine is: **letters → #39 → seam decisions → deployment** — everything else parallelizes.

What this list deliberately excludes (so nothing is silently missing): everything already merged this weekend (§2 "Done"); PR #42 and #39 themselves (owners'); the four dossiers' options (Auke's letters, counted as gates not work); Erik's design work itself (#1/#2/#3/#5/#7 — only *inputs* are listed); Ate's #4/#9/#10/#13; the vetoed 7 vehicle sliders; EnergyCoop finance (dead upstream); the B5-buried randomness-replay manifest (L9.2-sealed — the E3 stream-documentation note documents *current* code and must never be read as re-raising parity).

## 7. What Auke actually does — two sittings, everything else rides Monday

**Sitting 1 — now, ~10 min.** Read §0 and this section. One word "go" starts: Arc A (A1's go-word + A3/A4), Arc D's test floor (D1–D10 as sessions free up), Arc E's descriptive groundwork, and the §5 tool ports. Strike anything. (A proposal is not permission — nothing above has started.)

**Sitting 2 — the letters, ~60–90 min, whenever it suits.** Cards A-04 (4 dossiers + Track K), A-19 (letters B/C/D/E), A-20 (F, R, go — plus playback A4–A7 folded in), wave-2's six letters (§1 of its plan), and A-21's own go. Every recommendation is pre-marked on the cards; typing the letters unblocks Arcs B, C, G and half of F.

**Monday, already planned (A-05):** the debrief carries the Erik items (Arc E pack, #1 import graph, root package.json options, branch-protection choice, OS question), the Ate items (43-function never-port verdicts, Liander tariff question, portfolio checklist, #39 handover + the broke-and-fixed sentence), and the team items (F1 data ruling, F2 auth choice, LICENSE issue).

**Auke's total HT for everything in this note: ≈ 3–3.5 h**, all batched (sittings 1+2 ≈ 1.5 h; goldens hour; laptop cold-start 10 min; Monday extras ~30 min).

## 8. Hands-off compliance — and one new mechanical rule

This review touched no code, no PRs, no GitHub writes; research was read-only. The markers hold everywhere: **PR #42 is Auke's own** — and its file list verifiably includes `App.svelte`, `main.js`, `lang.svelte.ts` beyond `labels.ts`, which queues the App.svelte extraction, the overlay-paint completion (the half-done G3-U5 TODO) and any header work behind its merge. **PR #39 + loader files are Ate's**; issues #4/#9/#10/#13 Ate's, #1/#2/#3/#5/#7 Erik's — they appear above only as proposal-input. **F1–F6 never move; no engine number moves without a lettered answer.** Must-not-claim list respected: the port is *not* finished (§6 is the remainder), *no* AnyLogic-parity claim anywhere (L9.2 sealed; new anchors self-baseline), the RNG problem is *half*-solved (cross-thread stream = A-04).

**The new rule, adopted from this review's own near-misses:** before any build unit starts, run one `gh pr view <n> --json files` diff of the unit's file list against open PRs #39 and #42. Three findings in this fleet planned edits to PR #42 files unaware; the check is one command and would have caught the PR #39 breakage class too. Second rule from the same evidence: **CatalogServer.java is a merge hotspot** — six separate recommendations touch it; they land as one coordinated sequence, never as parallel sessions.

## 9. Coverage, caveats, and where the evidence lives

Sources mined: all 12 sources Prompt 4 named (census measured each; all exist, 0 access failures) + the full lux2 tree + `gh` state + lux-refactor docs (6 largest plans deep-read; handoffs/recon sized and skimmed) + flex-lab (scoped to CLAUDE/README/styleguide/verify/tools/hooks) + industry sources with URLs in the findings (reproducibility, contracts, Svelte 5, legacy-Java, deployment). Known partials: issue bodies were fetched for #1/#2/#3 and #13 but not every issue's comment thread; lux-refactor's `prive\` folder was sized, not read. Dedup: the judges merged ~40 duplicate findings (session model ×5, RNG ×4, fixtures ×3, frontend tests ×4) — §5 books each once. Two findings were killed as stale. The full 164-finding set with per-judge verdicts is in the session record; this note carries everything that survived, deduplicated.

*Freshness warning: counts name `317c645`; between research and writing, main advanced (board automation, root lockfile). Anything in §5 that a session picks up re-verifies its own premise first — the same courtesy this review's judges paid its researchers, which is how the four stale-board rows in §1 were caught.*
