# Marathon 25–26 July + week plan

*Status: **v4 — GO, Saturday 25 July 11:30.** All three review rounds complete: round 1 (Auke, all eleven answers), round 2 (4 auditors, 52 findings folded), round 3 (Opus executor — pre-executed Phase 0, nine fixes folded below). GO declared on Auke's board note: "IT IS WEEKEND… NO WAITING ON ANYONE UNTIL WE PRESENT THE RESULTS ON MONDAY." Project clock per Auke: today Sat 25 Jul = day 1, Sun 26 Jul = day 2. Strategy: [[Strategy - LUX v2]]*

<!-- AUTOBEAT:BEGIN — machine-written by tools/board.sh; edit anything outside these markers, never inside -->
*⏱️ Live (auto, Sun 26 Jul 01:25): **38 PRs merged** since GO · open #61, #60, #59, #58, #53, #50, #42, #39 · last work landed `70c974a` (3 min ago) — the follow-along screen is [[LIVE - marathon progress board]].*
<!-- AUTOBEAT:END -->

## Two assumed readings (confirmed — Auke ticked both, 25 Jul)

1. **Q3 merge clicks**: sessions open a PR per unit **and click merge themselves immediately**; Auke merges nothing all weekend.
2. **Q8 formatter target**: the aggressive-template treatment targets the **AnyLogic-derived ported model code**. Excluded: Claude-authored new-build code (Erik's caveat) and team-authored lux2-era files (Auke's caveat). Classification from git provenance, committed as a note before the first formatting commit.

## Round 3 — the executor measured it, and it is green

The round-3 Opus session **pre-executed the anchor protocol end to end**: with the three-file restore in place, **all four lux-refactor anchors reproduce string-exact from lux2's engine** (BP 47786.55129723124 / 37983.879497671085 · WW 16923.768896245 / 4797.0246915259695). The STOP rule will not fire; continuity with the golden-master lineage is *measured*, not hoped. Re-confirmed at GO on a fresh restore (BP, 13 surveys, exact). Other measured facts now baked into this plan: anchor gate = **61 s** both projects (so gate tiering is deleted — full anchors on every code-touching merge); heap floor **6 GB** (WW; OOM at 4 GB) → **RAM, not time, is the merge mutex**: max 2 anchor-gated sessions until an `--anchors-only` flag on `ParityHarness` (~30 min, skips the ~500 MB doc build) lifts it to 4; balance headroom at 1e-9 is **13.7×** (worst case −7.28e-11 *with* fixture), ample and stated honestly; goldens (2.1 GB) are **not needed** — anchors self-diff with `golden = "-"`; `npm run build` baseline = exit 0, 7.1 s, one known pre-existing warning (`ControlPanel.svelte:20`) no session should chase. Known non-bugs, pre-empted: `runResidentialElectricity` legitimately prints **17052.48 / 2462.59** (no scenario arg — *not* a WW regression; anchors come only from `ParityHarness … "Huidige situatie"`); the CSV and db.script diffs vs lux-refactor are CRLF/identity-counter artifacts — **0 real lines** differ.

## Reading "step 2 to 4" (Q1, answered)

Your answer: it meant *everything Fable identified as still needed after phase 1 (engine port + golden parity)* — the acknowledgement that identical calculations were only step one. So the marathon covers the concrete cleanup phases (build/CI foundation → mechanical cleanup under the net → behavior choices prepared), **and Sunday produces the [[Port completeness register]]**: the thorough list you asked for of everything still missing before the port counts as complete — synthesized from the measured gaps (the ~37 unported loader functions in 7 subsystems, 6 blocked engine modules, 162 unported controls, missing goldens, sessions/auth, Excel path, project modularity), each line marked done/partial/missing with evidence. ~1–2 h AT, non-blocking, doubles as the backbone for the 14-issue disposition table below.

## Parity: closed (Q2 answered; formally signed off 25 July)

**Parity of the migration is formally signed off and closed** — by Auke, 25 July, with Ate concurring on first look; recorded in [[Decision archive]] (L9.2 entry). Cleanup stays unblocked. Ate's deeper look is a **new iteration on the weekend's new code**, starting Monday as its own issue — it does not reopen the closed one. The 4 **deviation dossiers** still get written (Sunday, ~1 h) as forward-looking keep-vs-fix choices on the current code, with your pre-selects; no behavior fix merges this weekend — behavior choices are taken with the team from Monday.

## Track K — the Kotlin middleware question (Q0, new; the weekend's most important research)

Erik's design: a **Kotlin middle layer** between the Java engine and the Svelte/TypeScript frontend, readable and writable by the Java-fluent modelers. Your instruction: research deeply in parallel; decide this weekend *or* defer; "very important for Erik's support."

- **K1 (from GO, its own session, ~3–4 h AT)**: a deep research note — Ate's #13 diagram + Erik's #2 use-case list + the existing embryo (`CatalogServer`, `SliderCatalog`) + lux2's `:shared` Kotlin-Multiplatform module and root npm-workspace bridge. **Stated honestly (round-3 M7): the skeleton is scaffolded but empty** — 5 unmodified template files, no domain types, and the npm workspace points at a build output that doesn't exist until `:shared` builds. The note's framing for Erik is "here is the measured cost of filling it", never "it already exists". Deliverable: what the pattern buys (typed contract, modeler-readable state layer), wrap-vs-rewrite cost measured against the current catalog code, migration path, what Erik would own, and a recommendation.
- **Standing G3 constraint from GO, regardless of the decision**: the interface layer stays **thin, additive and swappable** — no new architecture in `CatalogServer` beyond what the remake screens strictly need; every G3 addition annotated "moves to the middle layer when the design lands." The catalog contract is the stable seam, so weekend work is not wasted under any outcome.
- **Decision point: Sunday evening, with you** (you wanted the option of implementing this weekend). **Default if undecided: defer — the note goes to Erik Monday and the decision is made with him.** This is deliberately the trust-preserving default: the middle layer is the exact ground Erik claimed in #2 ("my task: describe what the implementation should look like"), and Ate's sketch says *Java* middle layer while Erik says Kotlin — that tension is theirs to settle, with your research note making it a decision by numbers.

## The new GUI — what it actually is (issue #14)

*(unchanged from v2 — measured 25 Jul)* Two GUIs exist; the port only ever saw the old one. The **UI-remake** (Bas & Kofi's work) is new AnyLogic code never ported, superseding the old UI: `zero_Interface-Loader@main_UI-remake` **95 commits / 77 files** (UI agents + new `tabArea` agent + `J_InfoText`/`Settings` only — zero loader changes), `zero_results_UI@main_UI-remake` **34 / 64**, `Demo_Bedrijventerrein@UI_remake` **1 / 5** (never adopt its db.script without a table-level diff). Both branches are `main`+UI, behind 0. Ate's "engine unchanged" claim is plausible but 10-July engine commits touch OL enums — **G0 verifies mechanically**.

**Scope honesty (#14 asks "all functionalities we currently have")**: the measured baseline is 51/213 controls ported. Track G is calibrated to the remake *deltas* on top of that baseline, not to closing all 162 in one weekend. Each G4 screen states its expected coverage; Monday's summary says **"#14 is delivered incrementally; coverage X/213, remainder scheduled"** — expectations calibrated before the team sees screens. Chart numbers, reconciled: 16 chart types — 13 wired, 3 unwired (gespreksleidraad, gelijktijdigheid, gto); *separately*, 6 engine modules (tariffs, taxes, CAPEX/OPEX, CO2 factors, EnergyCoop) block financial variants of otherwise-wired charts. Blocked-honest applies to both.

## Track G — the remake pipeline

**G0 — engine-claim check (budget 2 h — round 3 confirmed the non-empty case).** The snapshot provably predates `zero_engine@main`: main's head is 10-July "HVHV bij OL" (an OptionList change — the exact hazard class) and PR #308's `UIUtil` exists in **neither** the snapshot nor lux2. Procedure: recursive `_alp\` diff (fresh clone vs snapshot, jar/database noise excluded); for each delta file, run the codemod transform — **scripts copied to scratch and parameterised first** (`extract_agents.py`/`codemod_classes.py` hardcode SRC/OUT/PKG and would otherwise overwrite lux-refactor's tree; OUT pre-populated with `OL_*` so the static-import block matches; package line normalised for the diff) — and diff against the lux2 twin. **Named sub-step: every `OL_*` enum compared literal-by-literal, position-by-position.** Deliverable: `REMAKE_DELTA — engine` note, every delta file verdicted ported / not-ported / **enum-hazard**. Enum additions end-only; reorders forbidden; nothing G3 merges before its files are verdicted.

**G1 — delta maps** (3 agents, ~1–2 h): per repo, per UI agent: Levels (visual contract) vs Code (behavior contract) vs Variables; the new `tabArea`; `J_InfoText`/`Settings` deltas; chart-selection mechanism; what the demo commit carries.

**G2 — remake specs** (parallel per changed agent, reader≠writer; unchanged agents inherit the existing TAB_SPEC). Page order from `f_initialize*Pages` add-order. Ate's #14 bullets = acceptance columns. **Your spec eyeball is advisory and post-hoc**: G3/G4 start the moment reader≠writer verification passes; your look can only trigger follow-up fixes.

**G3 — backend delta port** into the existing Java catalog layer (per Track K's standing constraint), verbatim discipline, UI tails stripped and declared, reader≠writer per function cluster. **Named units**: the remake Code deltas per tab; `J_InfoText`; `Settings`; **the `/geo` polygon+GC-id endpoint** (screen 2's data path — currently `/geo` serves static-file-era data; the endpoint is provisional and will be reshaped under Erik's API design, said so in Monday's summary); GC-type exposure in `/results` (screen 3). Gate: anchors + balance green per merge — which proves *the engine's totals on both demo datasets are unmoved*, no more; interface-layer merges additionally diff a `/results` KPI snapshot, because anchors are blind to serializer errors (the Zelfvoorziening bug is living proof). The old Track D (Zelfvoorziening fix; Verbruik dossier) **is G3's first warm-up unit** — same files, same session, ends the D/G overlap.

**G4 — screens, one Opus session per screen, in parallel.** Priority order = the order of *your attention*, not build order: ① main shell (slider selection-menu + pages, chart selection menu, scenario buttons, large graph area, LUX colors) — **starts at GO against the existing 51-control catalog**, wiring G3 deltas as they land; ② clickable map + multi-GC picker (default accumulated); ③ GC filter/groups; ④ CompanyUI (select-a-connection paradigm); ⑤ hub configurator last (weakest engine state; needs the map-click channel). Two standing constraints: **screens stay registry/catalog-driven** — slider sets, tab sets, chart sets from data, never hardcoded markup (this is issue #5's future, kept open for free); **every label goes through the string-extraction table** from screen one (i18n-lint in each screen's done-when: zero hardcoded UI strings outside the table). Dutch ships this weekend; the table carries an English column filled opportunistically — **bilingual NL/EN is a named stretch goal** (you, Peter, Kofi) attempted only if screens ①–③ land early, else week-after.

**G5 — per-screen verification, non-blocking for humans.** Merge criterion = the AI browser check against the G2 spec + Ate's #14 list; the screen merges on that alone. Your taste pass is **post-merge, batched, produces fix tickets** — no human on the merge path. Reference material: the batched screenshot-capture session at GO (below); where no reference exists, the screen verifies against spec + #14 material and is marked "no reference screenshot" honestly.

## Phase 0 — executed at GO (round-3-corrected recipe)

**0.0 — heads-up: overtaken by events.** Auke's board note: the team is gone for the weekend — no waiting on anyone; the Monday summary carries everything the heads-up would have (self-merge as Auke's decision for ratification, Svelte rationale with Ate's #14 question acknowledged, Track K as where Erik's architectural say lands).

**0.5 — Auke's optional accelerator block (~1 h, whenever he surfaces; nothing gates on it):** machine-2 login + backup-account login on machine 2 (one account per machine; a throttle on either → new sessions shift to the other machine, no touchpoint) + the remake capture session — **needs all three remake clones linked as AnyLogic libraries** (demo + both `main_UI-remake` library repos), one screenshot per screen/tab/chart into `lux-vault\assets\remake\` (un-gitignored so machine 2 sees them). **Abort rule: model not open within 30 min → stop**; G5 then verifies against spec + #14 material and marks "no reference screenshot" honestly. G1/G2 read `_alp` directly and never need the screenshots — this affects verification quality only, never building.

| # | Step (status at GO) | Done-when |
|---|---|---|
| 0.1 | **Three-file restore — DONE at GO**: fixture → `spike\fixtures\` + `inputTruckTripPatterns.csv` + `inputECookerPatterns.csv` → both demos' `data_Generic\` (fixture alone NPEs at `J_ActivityTrackerTrips` via `f_addPetroleumFuelVehicle` — round-3 B1). `spike/` gitignored (anchor runs write `spike\ui\data\*.json` uncontrollably — M2). | 13 surveys load, no NPE — **verified**; BP anchors exact — **verified** |
| 0.2 | **Gate tests as JUnit (first executor unit, 1.5–2 h)**: anchors come **only** from `java -Xmx6g … energy.lux.parity.ParityHarness <db> - <project> <out> "Huidige situatie"` — never the Gradle run tasks (`runResidentialElectricity` prints 17052.48/2462.59 by design; B2's phantom-STOP trap). Port the 5 gate tests to `backend\merged\src\test\java` (rewrite `com.zenmo.zero.*` → `energy.lux.*`; `RunTest` expects **225 GCs / 1491 assets — with fixture**); balance sentinel **1e-9** (13.7× measured headroom) + injected-imbalance red-check; **`--anchors-only` on `ParityHarness`** (skip the ~500 MB doc build → <4 GB heap, faster, concurrency 2→4). | `backend\gradlew.bat :merged:test` red on injected 1-bit AND injected imbalance, green otherwise |
| 0.3a | **CI referee — landed at GO**: `.github\workflows\ci.yml`, compile + `:merged:test`, JDK 25 pinned. | Green run on origin |
| 0.3b | **Anchor CI job — afternoon PR, off the critical path** (`ubuntu-latest` 16 GB vs 6 GB need; goldens not required — self-diff). | Anchor job green by name; 1-bit regression red in CI once |
| 0.4 | Clone the three remake branches **+ `zero_engine@main`** (read-only). | Sources on disk |
| 0.6 | **Comment verifier, two modes** (v3's single mode measured 45/138 false positives — B4): **gate mode = lux2 self-diff** (file before vs after edit, comments stripped, token-identical — total, zero whitelist, covers the 26 agent classes that *cannot* be compared to `_alp` by construction) — **the merge invariant**; *provenance mode* (`_alp`↔lux2, Classes only: symmetric package/import strip + declared `zero_engine.`-qualifier rule + token compare — measured 119/138 clean, 18 files one declared rule, exactly **one** whitelist entry: `J_AVGC_data`) for sourcing comment text. AVGC source: `…\zero_Interface-Loader-main\_alp\Agents\AVGC_data\Variables.xml`. | Gate mode red on injected token; provenance mode reproduces 119/138 |
| 0.7 | **Ownership map**: packages are **A-xor-C-xor-F-xor-G3, four-way exclusive** (C↔G3 share catalog files, F↔C share loader files); **≤2 anchor-gated sessions concurrently** (RAM mutex: 6 GB heap × sessions against 18.7 GB free; 4 after `--anchors-only`); Track C's full run owns an **exclusive slot** (overnight — no other code merge lands during it); machine 2 = repo-self-sufficient tracks + the 9.6 MB lux-refactor subset synced; `lux-vault\Log-sessions\` created. | Map in `Plans\`; every track names machine + exclusivity class |

**All tracks launch at GO on branches; only code merges wait on 0.2.** Measured serial spine: **GO+40 min to first merge** with these fixes (vs GO+3–6 h without — NPE debugging, a phantom-STOP hunt, CI-from-zero).

## The cleanup tracks

**Track A — comments back (#12-comment, #11).** Per-package fan-out, but **a package is either A-track or C-track, never both** (C's commit 1 recompiles the original source, comments intact — running A first on a C package is double work). The ownership map assigns; A runs only on packages C won't reach this weekend. Gate per file: the 0.6 verifier; anchors per **batched** merge (several packages at once) + CI on main — not per package. AVGC's 74 URLs + 95 descriptions restored from `Variables.xml`.

**Track C — the formatter that must astound Erik (Q8, rewritten).** Erik's belief to beat: AI can't really clean up code. Your instruction: an **authoritative template of optimally human-readable Java** (grounded in the canon: Google Java Style, *Effective Java*, Fowler's refactoring vocabulary), aggressive reordering based on it — with a **frozen physics floor stated inside the template itself, as engineering, not timidity**: enum literal order, field-initializer order, collection-creation order and serial FP-summation loops never move (the codebase's own history proves reordering 8 chargers shifted production 4,835→3,539 MWh). Pipeline: **start on the codemod output from GO, declared as mechanically generated** — round 3 verified Erik's `anylogic-compiler` is a private Kotlin repo needing hand-copied AnyLogic jars, status "can convert an ALPX to .java files": a 1–3 h research task, not a 15-min spike. It runs as an independent **1-h-timeboxed background session** (AnyLogic 8.9 is installed and `Zero_engine.alpx` is on disk); if it lands, Track C's second pass uses it and Monday's note tells Erik his own tool was exercised → **Erik's 2-commit workflow verbatim** (his design — following it is itself a trust deliverable): formatted clean baseline = commit 1, port customizations re-applied = commit 2, PR shows exactly the AI's hand → template note committed → **one-package trial** (before/after diff + green anchors + a static pre/post check that enum sequences and initializer order are byte-identical — anchors can't see unexecuted code paths, the static check can) → **full run proceeds on a green trial without waiting for human approval**; you and Erik review template + trial diff Monday. Target set per assumed reading 2; provenance note first. Estimate honestly raised: 2–4 h template + trial, 3–5 h full run.

**Track F — structure, demoted where it's Ate's (#10, #1, #9, #4).** The audit caught what the assignee test missed: #10 is **Ate-authored**, loader-splitting means naming (Ate's turf per #9), and Ate declared his own upcoming work *inside the loader folder* (#4 comment: his Lombok data-records folder). So: the loader split is prepared bit-proven on a branch and delivered as an **open PR for Ate to review and merge** — the one deliberate exception to self-merge, justified in the PR text, class names lifted from AnyLogic-era wording, explicit invitation to rename, and **it does not touch or pre-shape the data-records folder Ate announced**. #9/#4/#1: proposal notes only (per your Q4: executable-in-parallel proposals, execution only after you personally message the owner — that gate is in the session prompts). "Bit-proven" defined: anchors green + per moved class identical bytecode (`javap` compare) or identical normalized source, one commit per step. General rule, now in the risk table: **hands-off test = author OR assignee OR declared-intent-in-comments — not assignee alone.**

**#6 — easy way to run (new, small).** A one-command run script (backend + frontend + browser), verified on machine 2 — which doubles as the clean-machine test *and* the delivery vehicle for Monday's demo (without it, only your machine can show the GUI). 1–2 h AT.

## Capacity, computed (was asserted)

**Assumption: 3–4 concurrent Opus sessions across 2 machines** (machine 1 measured: 31.7 GB RAM / 16 cores — the cap is the ≤2-concurrent-anchor-gate RAM rule, not session count; frontend/docs/research sessions are heap-free and stack freely), ~14 usable supervised hours Sat + Sun + the overnight block ⇒ **~80–110 h AT capacity** against ~50–75 h load. Round-3-measured spine: **GO+40 min to first merge**; longest chain (G0 2 h → G1 1.5 → G2 2 → G3 tab 2 → G4 wiring 5 → G5 1) ≈ **13.5 h — screen ① lands late Saturday**; screens ④⑤ are genuinely Sunday work.

**Timeline from GO**: GO+0: sessions launch — Phase-0 executor (0.2 gate tests), K1 research, G0 engine check, G1 delta maps, C-template authoring, G4-① shell against the existing catalog; Auke's accelerator block whenever he surfaces. GO+40min: first A/C merges (anchors already confirmed). Then: G2 specs → G3 tab units → screens ②③ join; #6 run script; Q1 register drafted. **~22:00: overnight block** — mechanical fan-outs (remaining A packages, C full run in its exclusive slot) unattended, gates as referee, **no-merge-on-red**; Sunday opens by reviewing overnight gate results. Sunday: screens ④⑤, deviation dossiers + Auke's pre-selects, Track K decision point, [[Port completeness register]], Monday packaging.

## Merge and gate policy (the hidden serializer, now explicit)

- **One simple rule (tiering deleted — measured 61 s makes it unnecessary)**: every merge touching backend code runs the full both-project anchors (61 s; ~20 s once `--anchors-only` lands). Frontend-only merges: `npm run build` 0 errors + browser check, no anchors. Comment merges: gate-mode verifier per file + anchors like any code merge.
- **Protocol**: gate on branch → rebase on main → merge → CI on main is the referee → red on main = immediate revert, no debate.
- **Checkout discipline (learned Sat 12:15, two G1 commits stranded on a Phase-0 branch)**: background **doc** agents never run git — they write their named files only; the orchestrator commits batches on main. Background **code** agents run in **isolated worktrees**, never in the shared checkout, and never switch the shared checkout's branch.
- **Watchdog (learned Sat ~14:20, a process restart killed 6 workers and cost ~45 min before Auke noticed)**: when the harness reports stopped agents, the orchestrator's first move is recovery — resume every dead worker from its transcript via message (worktrees survive restarts). A standing fallback wakeup (~25 min) runs while the fleet is out, so a silent death can never cost more than one interval.
- **RAM is the real mutex, not time**: ≤2 concurrent anchor runs (6 GB heap each, 18.7 GB free) until `--anchors-only` lifts it to 4 — encoded in the ownership map, not left to 02:00 judgement.
- **Vault collision rule (weekend amendment)**: executor sessions append to per-session log files (`lux-vault\Log-sessions\<session>.md`) and touch **nothing else shared**; the **orchestrator session** — now an explicit role: ownership map, task reassignment, shared vault notes (Log/Start here/Delivered/Task board), merge arbitration, throttle response — folds session logs into [[Log]] on its own rhythm. No executor edits shared vault notes; no coordination decision reaches you.

## The 14 issues — dispositions (nothing silently missing)

| Issue | Disposition |
|---|---|
| #1 module split (Erik) | Proposal note only — his design call |
| #2 API design (Erik+you) | Wait for Erik's description; G3's `/geo` + GC-type exposure marked provisional under it |
| #3 Excel ingest (Erik) | **Deferred, stated reason**: db.script path works and swapping it is numbers-sensitive; a design note (Erik's `ExcelProfileReader` example + fixture-vs-script bit-proof plan) ships Monday as part of the "recreating the project file" answer |
| #4 Lombok (Ate) | Hands off; proposal note at most |
| #5 pluggable frontend (Erik) | Layout design deferred; **weekend constraint honored**: screens registry-driven, nothing hardcoded against it |
| #6 easy run (Erik) | **In scope** — the Monday demo vehicle |
| #7 project template (Erik) | Deferred; covered in the same Monday design note as #3 (it depends on #1, Erik's call) |
| #8 skeleton (you) | Follows Erik's #2 shape; groundwork = Track K constraint keeping the seam clean |
| #9 folder naming (Ate) | Hands off; proposal note with AnyLogic-era wording at most |
| #10 loader split (Ate-authored) | Prepared as **open PR for Ate**, never self-merged |
| #11 AVGC sources (Ate) | Track A (the 74 URLs + 95 descriptions) |
| #12 formatter (Erik→you) | Track C, Erik's own 2-commit workflow |
| #13 architecture diagram (Ate) | **Ate's, hands off** — he said he'll write it in English next week; the vault's [[Repo map]] is offered as its home when he's ready |
| #14 UI remake (you) | Track G — incremental, coverage stated per screen |

**"Help with recreating the project file"** (your team-section edit): read as #3+#7 — the Monday design note above serves it visibly. **If you meant something else (e.g. the `.alp` demo config), say one word and it re-targets.**

## Estimates (re-computed; AT = wall-clock across parallel sessions, HT = your hands)

| Block | AT | HT |
|---|---|---|
| Phase 0 (0.2 gate tests, 0.3b, verifier, map — 0.1/0.3a done at GO) | 2–3 h | ~1 h optional accelerator block (logins + captures) |
| Track K research + Sunday decision | 3–4 h | 15 min Sunday |
| G0 engine check | 2 h | 0 |
| G1+G2 delta maps + specs | 4–7 h | 0 (your eyeball post-hoc) |
| G3 backend units (incl. /geo, GC-type, Zelfvoorziening warm-up, Verbruik dossier) | 6–10 h | 0 |
| G4+G5 screens ①–③ | 8–16 h | ~1–2 h taste checks, post-merge, batched |
| G4+G5 screens ④–⑤ | 6–12 h | 30 min |
| Track A comments (A-only packages) | 3–6 h | 0 |
| Track C template + trial + full run | 5–9 h | Erik async Monday |
| Track F loader-split PR + 3 proposal notes | 4–7 h | 0 |
| #6 run script | 1–2 h | 0 |
| Deviation dossiers (keep-vs-fix) + your pre-selects | 1 h | 30–60 min Sunday |
| [[Port completeness register]] (Q1) | 1–2 h | 0 |
| Monday packaging + summary | 2–3 h | 30 min |
| **Total** | **~47–74 h AT** vs ~80–110 h capacity | **~4–6 h, all batched** |

Bilingual stretch goal: only from slack after screens ①–③. Descope rule stands: ≥2× estimate → cut and log.

## Risks (updated)

| Risk | Mitigation |
|---|---|
| Q0 stalls G3/G4 mid-weekend | Track K default: defer to Monday-with-Erik; G3 thin/additive/swappable from GO |
| Anchor drift introduced by a merge | 61-s full anchors on every code merge; CI referee; revert-not-debate (pre-existing continuity already measured green) |
| Formatter changes physics | Static enum/initializer-order check (anchors are blind on unexecuted paths) + frozen floor in the template |
| Package collisions between tracks | **A-xor-C-xor-F-xor-G3**, four-way exclusive, in the ownership map; C's full run in an exclusive slot |
| Merge gate serializes the weekend | RAM mutex encoded (≤2 anchor runs, 4 after `--anchors-only`); 61-s gate; revert-not-debate |
| Vault notes collide across sessions | Per-session logs; orchestrator owns shared notes |
| Ate/Erik ground touched | Hands-off test = author OR assignee OR declared intent; #10 as open PR; Monday summary presents the deviations for ratification |
| Monday demo can't run elsewhere | #6 run script, verified on machine 2 |
| Half-done screens embarrass | Demo only G5-passed screens, counts shown; remake credited **as Bas & Kofi's design, ported** — by name |
| Auke becomes critical path | Zero mid-weekend Auke gates: defaults everywhere, captures/logins batched at GO, taste checks post-merge |

## Monday and the week

Monday: numbers-first summary (AT/HT split; faithful-vs-reconstructed; **the self-merge process deviation named as your decision, presented for Erik/Ate's ratification**; #14 coverage X/213; Svelte rationale with Ate's question acknowledged; the remake credited to Bas & Kofi by name); **the start of Ate's review of the weekend's new code — a new iteration, its own issue — with the deviation dossiers + your pre-selects on the table**; the #3/#7 "recreating the project file" design note; Track K note to Erik (or the implemented layer, if Sunday decided); the open #10 PR handed to Ate. **Week spine independent of Erik**: remaining G4 screens toward the #14 acceptance list, top items of the [[Port completeness register]], #6 hardening, the Q4 proposal notes ready for your personal messages. If Erik's #2 description lands: #8 skeleton follows it. Wednesday checkpoint: measure against this table; descope by rule, not mood.

## Round 3 (complete — folded into this v4)

The executor session verified every named tool and path on disk, pre-executed the anchor protocol (green, exact), rated every track, and returned 9 fixes — all folded above. Its full report lives in the session record. Track ratings after fixes: everything READY or READY-WITH-FIXES-now-applied; the two NOT-EXECUTABLE items (0.3 CI-from-zero, 0.6 single-mode verifier) were respecified and 0.3a/0.1 executed at GO. **GO declared 25 July evening on Auke's board note.**
