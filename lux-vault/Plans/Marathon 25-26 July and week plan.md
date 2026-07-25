# Marathon 26–27 July + week plan

*Status: **v4 — GO, 25 July evening.** All three review rounds complete: round 1 (Auke, all eleven answers), round 2 (4 auditors, 52 findings folded), round 3 (Opus executor — pre-executed Phase 0, nine fixes folded below). GO declared on Auke's board note: "IT IS WEEKEND… NO WAITING ON ANYONE UNTIL WE PRESENT THE RESULTS ON MONDAY." Strategy: [[Strategy - LUX v2]]*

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

- **K1 (from GO, its own session, ~3–4 h AT)**: a deep research note — Ate's #13 diagram + Erik's #2 use-case list + the existing embryo (`CatalogServer`, `SliderCatalog`) + **lux2's `:shared` Kotlin-Multiplatform module and root npm-workspace bridge, which is almost certainly Erik's intended skeleton** (it ships typed Kotlin DTOs to TypeScript). Deliverable: what the pattern buys (typed contract, modeler-readable state layer), wrap-vs-rewrite cost measured against the current catalog code, migration path, what Erik would own, and a recommendation.
- **Standing G3 constraint from GO, regardless of the decision**: the interface layer stays **thin, additive and swappable** — no new architecture in `CatalogServer` beyond what the remake screens strictly need; every G3 addition annotated "moves to the middle layer when the design lands." The catalog contract is the stable seam, so weekend work is not wasted under any outcome.
- **Decision point: Sunday evening, with you** (you wanted the option of implementing this weekend). **Default if undecided: defer — the note goes to Erik Monday and the decision is made with him.** This is deliberately the trust-preserving default: the middle layer is the exact ground Erik claimed in #2 ("my task: describe what the implementation should look like"), and Ate's sketch says *Java* middle layer while Erik says Kotlin — that tension is theirs to settle, with your research note making it a decision by numbers.

## The new GUI — what it actually is (issue #14)

*(unchanged from v2 — measured 25 Jul)* Two GUIs exist; the port only ever saw the old one. The **UI-remake** (Bas & Kofi's work) is new AnyLogic code never ported, superseding the old UI: `zero_Interface-Loader@main_UI-remake` **95 commits / 77 files** (UI agents + new `tabArea` agent + `J_InfoText`/`Settings` only — zero loader changes), `zero_results_UI@main_UI-remake` **34 / 64**, `Demo_Bedrijventerrein@UI_remake` **1 / 5** (never adopt its db.script without a table-level diff). Both branches are `main`+UI, behind 0. Ate's "engine unchanged" claim is plausible but 10-July engine commits touch OL enums — **G0 verifies mechanically**.

**Scope honesty (#14 asks "all functionalities we currently have")**: the measured baseline is 51/213 controls ported. Track G is calibrated to the remake *deltas* on top of that baseline, not to closing all 162 in one weekend. Each G4 screen states its expected coverage; Monday's summary says **"#14 is delivered incrementally; coverage X/213, remainder scheduled"** — expectations calibrated before the team sees screens. Chart numbers, reconciled: 16 chart types — 13 wired, 3 unwired (gespreksleidraad, gelijktijdigheid, gto); *separately*, 6 engine modules (tariffs, taxes, CAPEX/OPEX, CO2 factors, EnergyCoop) block financial variants of otherwise-wired charts. Blocked-honest applies to both.

## Track G — the remake pipeline

**G0 — engine-claim check (concrete).** Clone `zero_engine@main` (fourth clone, added to 0.4). Recursive diff of its `_alp\` against the snapshot `C:\dev\lux-refactor\zero_engine-main\zero_engine-main\_alp\` (jar/database noise excluded). For each delta file: run it through the codemod transform (`spike\tools\extract_agents.py` / `codemod_classes.py` define the rename) and diff against the lux2 twin in `energy.lux.model`. Deliverable: `REMAKE_DELTA — engine` note — every delta file verdicted ported / not-ported / **enum-hazard**. ¼ h if empty; **1–2 h if the 10-July commits are missing from the snapshot (the likely case)**. Enum additions end-only; reorders forbidden; nothing G3 merges before its files are verdicted.

**G1 — delta maps** (3 agents, ~1–2 h): per repo, per UI agent: Levels (visual contract) vs Code (behavior contract) vs Variables; the new `tabArea`; `J_InfoText`/`Settings` deltas; chart-selection mechanism; what the demo commit carries.

**G2 — remake specs** (parallel per changed agent, reader≠writer; unchanged agents inherit the existing TAB_SPEC). Page order from `f_initialize*Pages` add-order. Ate's #14 bullets = acceptance columns. **Your spec eyeball is advisory and post-hoc**: G3/G4 start the moment reader≠writer verification passes; your look can only trigger follow-up fixes.

**G3 — backend delta port** into the existing Java catalog layer (per Track K's standing constraint), verbatim discipline, UI tails stripped and declared, reader≠writer per function cluster. **Named units**: the remake Code deltas per tab; `J_InfoText`; `Settings`; **the `/geo` polygon+GC-id endpoint** (screen 2's data path — currently `/geo` serves static-file-era data; the endpoint is provisional and will be reshaped under Erik's API design, said so in Monday's summary); GC-type exposure in `/results` (screen 3). Gate: anchors + balance green per merge — which proves *the engine's totals on both demo datasets are unmoved*, no more; interface-layer merges additionally diff a `/results` KPI snapshot, because anchors are blind to serializer errors (the Zelfvoorziening bug is living proof). The old Track D (Zelfvoorziening fix; Verbruik dossier) **is G3's first warm-up unit** — same files, same session, ends the D/G overlap.

**G4 — screens, one Opus session per screen, in parallel.** Priority order = the order of *your attention*, not build order: ① main shell (slider selection-menu + pages, chart selection menu, scenario buttons, large graph area, LUX colors) — **starts at GO against the existing 51-control catalog**, wiring G3 deltas as they land; ② clickable map + multi-GC picker (default accumulated); ③ GC filter/groups; ④ CompanyUI (select-a-connection paradigm); ⑤ hub configurator last (weakest engine state; needs the map-click channel). Two standing constraints: **screens stay registry/catalog-driven** — slider sets, tab sets, chart sets from data, never hardcoded markup (this is issue #5's future, kept open for free); **every label goes through the string-extraction table** from screen one (i18n-lint in each screen's done-when: zero hardcoded UI strings outside the table). Dutch ships this weekend; the table carries an English column filled opportunistically — **bilingual NL/EN is a named stretch goal** (you, Peter, Kofi) attempted only if screens ①–③ land early, else week-after.

**G5 — per-screen verification, non-blocking for humans.** Merge criterion = the AI browser check against the G2 spec + Ate's #14 list; the screen merges on that alone. Your taste pass is **post-merge, batched, produces fix tickets** — no human on the merge path. Reference material: the batched screenshot-capture session at GO (below); where no reference exists, the screen verifies against spec + #14 material and is marked "no reference screenshot" honestly.

## Phase 0 — restructured (blocks first *merges*, not starts)

**0.0 — Heads-up to Erik and Ate (you, ~5 min, before GO, your own words):** *"I'm running a weekend AI sprint on lux2; PRs self-merged for speed but every unit is a reviewable PR; your named issues (#9, #4, #13, #2) are untouched; Monday you get a numbers-first summary and the new code for review."* The predecessor's retrospective says the unannounced sprint is what invited the verdict — this 5-minute message insures the weekend. It also names Svelte (because everything existing is Svelte 5; the frontend is the cheapest layer to swap; Ate's open question to Erik in #14 is acknowledged, and Track K is where Erik's architectural say lands).

**0.5 → minute zero (your one batched hands-on block, ~1 h):** machine-2 login **plus backup-account login on machine 2** (one account per machine — no mid-weekend identity juggling; if account 1 throttles, machine-2 sessions already run on account 2; a throttle on either simply shifts new sessions to the other machine, no Auke touchpoint needed) **plus the remake capture session**: run `Demo_Bedrijventerrein@UI_remake` in AnyLogic once, one screenshot per screen/tab/chart-type on the G4 priority list, into `assets\` (~45 min). All while you're at the keyboard anyway.

| # | Step | Done-when |
|---|---|---|
| 0.1+0.2 | **One ordered anchor protocol**: (a) capture the pre-fix run (surveys=0, for the record); (b) restore the survey fixture (from lux-refactor), assert surveys-loaded > 0; (c) compare post-fix totals **string-exact against the lux-refactor anchors** (BP 47786.55129723124 / 37983.879497671085, WW 16923.768896245 / 4797.0246915259695). **Match → continuity with the golden-master lineage is proven and the anchors carry over. Mismatch → STOP: attribute the delta (as B5 attributed RNG) before any baseline is declared** — that attribution note gates all A/C/F merges. Then: balance sentinel at **1e-9** (measured worst case 1.46e-11; 100× headroom) with its own injected-imbalance red-check; bit-anchor test; compile gate — as JUnit under `backend\merged\src\test\java` (JUnit is already configured; today `gradlew test` is vacuously green). Port the 4 framework-free gate tests (Smoke/MicroModel/CapacitySharing/Ingest) as cheap JUnit wrappers; `ParityHarness.java` already sits in lux2. **Measure and write down: anchor-run duration and heap floor** (12g on the old harness; try 6g/4g). | `backend\gradlew.bat :merged:test` red on an injected 1-bit regression AND on an injected imbalance; green otherwise; anchor continuity verdict written in the vault |
| 0.3 | **CI**: compile + unit gates per push; the full anchor job on the runner only if the measured heap fits (else: larger named runner, or scheduled/manual full-anchor job). | CI on origin shows compile + anchor + balance jobs **each green by name**, and the 1-bit regression demonstrated red in CI once |
| 0.4 | Clone the three remake branches **+ `zero_engine@main`** (read-only). G0–G2 run from here, in parallel with 0.1–0.3. | Sources on disk |
| 0.6 | **Comment-verifier script** (Track A's instrument): normalized comment-strip diff — strip package decl + the codemod's injected import block, whitelist declared strips/`GERECONSTRUEERD` sites per file (each listed in the commit message), then require byte-identical code. Own red-check: one injected changed token must fail. | Verifier red on injected token, green on a known-good file |
| 0.7 | **File-ownership map with an asset-dependency column** (repo-only / needs lux-refactor / needs goldens / needs AnyLogic) and a machine assignment per track — machine 2 gets repo-self-sufficient tracks (G4 screens, G2, parts of G3) or the small lux-refactor subset (fixture + `_alp`) synced to it. Per-package A-vs-C assignment (below). Session prompts (5-section skeleton) per track. | Map + prompts in `Plans\`; every track names its machine(s) |

**Tracks A/C/F launch at GO on branches** — diffing, formatting, analysis need nothing from Phase 0; only their first *merge* waits on the anchor protocol.

## The cleanup tracks

**Track A — comments back (#12-comment, #11).** Per-package fan-out, but **a package is either A-track or C-track, never both** (C's commit 1 recompiles the original source, comments intact — running A first on a C package is double work). The ownership map assigns; A runs only on packages C won't reach this weekend. Gate per file: the 0.6 verifier; anchors per **batched** merge (several packages at once) + CI on main — not per package. AVGC's 74 URLs + 95 descriptions restored from `Variables.xml`.

**Track C — the formatter that must astound Erik (Q8, rewritten).** Erik's belief to beat: AI can't really clean up code. Your instruction: an **authoritative template of optimally human-readable Java** (grounded in the canon: Google Java Style, *Effective Java*, Fowler's refactoring vocabulary), aggressive reordering based on it — with a **frozen physics floor stated inside the template itself, as engineering, not timidity**: enum literal order, field-initializer order, collection-creation order and serial FP-summation loops never move (the codebase's own history proves reordering 8 chargers shifted production 4,835→3,539 MWh). Pipeline: obtain compilable originals via Erik's own suggestion `github.com/Zenmo/anylogic-compiler` (15-min spike in Phase 0; fallback: the codemod output, declared as mechanically generated) → **Erik's 2-commit workflow verbatim** (his design — following it is itself a trust deliverable): formatted clean baseline = commit 1, port customizations re-applied = commit 2, PR shows exactly the AI's hand → template note committed → **one-package trial** (before/after diff + green anchors + a static pre/post check that enum sequences and initializer order are byte-identical — anchors can't see unexecuted code paths, the static check can) → **full run proceeds on a green trial without waiting for human approval**; you and Erik review template + trial diff Monday. Target set per assumed reading 2; provenance note first. Estimate honestly raised: 2–4 h template + trial, 3–5 h full run.

**Track F — structure, demoted where it's Ate's (#10, #1, #9, #4).** The audit caught what the assignee test missed: #10 is **Ate-authored**, loader-splitting means naming (Ate's turf per #9), and Ate declared his own upcoming work *inside the loader folder* (#4 comment: his Lombok data-records folder). So: the loader split is prepared bit-proven on a branch and delivered as an **open PR for Ate to review and merge** — the one deliberate exception to self-merge, justified in the PR text, class names lifted from AnyLogic-era wording, explicit invitation to rename, and **it does not touch or pre-shape the data-records folder Ate announced**. #9/#4/#1: proposal notes only (per your Q4: executable-in-parallel proposals, execution only after you personally message the owner — that gate is in the session prompts). "Bit-proven" defined: anchors green + per moved class identical bytecode (`javap` compare) or identical normalized source, one commit per step. General rule, now in the risk table: **hands-off test = author OR assignee OR declared-intent-in-comments — not assignee alone.**

**#6 — easy way to run (new, small).** A one-command run script (backend + frontend + browser), verified on machine 2 — which doubles as the clean-machine test *and* the delivery vehicle for Monday's demo (without it, only your machine can show the GUI). 1–2 h AT.

## Capacity, computed (was asserted)

**Assumption: 3–4 concurrent Opus sessions across 2 machines** (2 accounts, one per machine), ~14 usable supervised hours Sat + Sun each + the Saturday-night unattended block ⇒ **~80–110 h AT capacity** against the re-estimated load below (~50–75 h). It fits with margin *because* G4 screens run as parallel sessions, not a sequence — the serial spine is only GO → 0.1/0.2 (1–2 h) → first merges, and G0 → G3-per-tab → G4-wiring per screen.

**Saturday timeline**: GO+0: your 1-h hands-on block (0.0 sent, machine-2 + account logins, remake captures) while sessions launch — K1 research, G0/G1, A-branch diffs, C-template, G4-① shell against the existing catalog. GO+2h: anchor protocol verdict → first A/C merges; G2 specs landing → G3 tab units start. GO+6h: screens ②③ sessions join as their G3 units land; #6 run script; Q1 register drafted. **~22:00: overnight block** — the mechanical fan-outs (remaining A packages, C full run if the trial is green) run unattended, gates as referee, **no-merge-on-red**; Sunday opens by reviewing overnight gate results. Sunday: screens ④⑤, dossiers + your pre-selects, Track K decision point, [[Port completeness register]], Monday packaging.

## Merge and gate policy (the hidden serializer, now explicit)

- **Tiering**: full anchors per merge only for G3/C/F code-touching merges. Comment-only merges (A): verifier per file + batched anchors + CI-on-main. Frontend-only merges (G4/G5): no anchors (no physics surface), `npm run build` 0 errors + browser check instead.
- **Protocol**: gate on branch → rebase on main → merge → CI on main is the referee → red on main = immediate revert, no debate.
- **The anchor-run duration is measured in 0.2 and written into this note**; if it exceeds ~5 min, batch windows widen accordingly.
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
| Phase 0 (anchor protocol, CI, clones, verifier, map) | 2–3 h | 1 h batched at GO (0.0 + logins + captures) |
| Track K research + Sunday decision | 3–4 h | 15 min Sunday |
| G0 engine check | ¼–2 h | 0 |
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
| Anchor mismatch after fixture fix | The 0.1/0.2 STOP rule: attribute before baselining — never enshrine drift |
| Formatter changes physics | Static enum/initializer-order check (anchors are blind on unexecuted paths) + frozen floor in the template |
| A/C double-work on same packages | Per-package A-xor-C assignment in the ownership map |
| Merge gate serializes the weekend | Tiered gates; measured anchor duration; CI referee; revert-not-debate |
| Vault notes collide across sessions | Per-session logs; orchestrator owns shared notes |
| Ate/Erik ground touched | Hands-off test = author OR assignee OR declared intent; #10 as open PR; 0.0 heads-up before GO |
| Monday demo can't run elsewhere | #6 run script, verified on machine 2 |
| Half-done screens embarrass | Demo only G5-passed screens, counts shown; remake credited **as Bas & Kofi's design, ported** — by name |
| Auke becomes critical path | Zero mid-weekend Auke gates: defaults everywhere, captures/logins batched at GO, taste checks post-merge |

## Monday and the week

Monday: numbers-first summary (AT/HT split; faithful-vs-reconstructed; **the self-merge process deviation named as your decision, presented for Erik/Ate's ratification**; #14 coverage X/213; Svelte rationale with Ate's question acknowledged; the remake credited to Bas & Kofi by name); **the start of Ate's review of the weekend's new code — a new iteration, its own issue — with the deviation dossiers + your pre-selects on the table**; the #3/#7 "recreating the project file" design note; Track K note to Erik (or the implemented layer, if Sunday decided); the open #10 PR handed to Ate. **Week spine independent of Erik**: remaining G4 screens toward the #14 acceptance list, top items of the [[Port completeness register]], #6 hardening, the Q4 proposal notes ready for your personal messages. If Erik's #2 description lands: #8 skeleton follows it. Wednesday checkpoint: measure against this table; descope by rule, not mood.

## Round 3 (running next)

A fresh **Opus** session reads this plan as its executor and attacks: can I run each track with the named files, tools and gates; what's underspecified; where do stages serialize in practice (shared files, gate contention, merge queues); and is parallelisation + Auke-decoupling actually maxed. Its objections get fixed in, and its session prompts are written from the result. Then **GO**.
