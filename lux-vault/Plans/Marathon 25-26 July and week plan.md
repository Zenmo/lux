# Marathon 25–26 July + week plan

*Status: waiting on Auke (adversarial review round 1 of 3) · Written 25 July 2026 by Fable (strategist), v2 with the new-GUI integration made explicit and the critical-path audit added to rounds 2–3. Execution by Opus once all three review rounds clear — **nothing in here is executed until then**. Strategy: [[Strategy - LUX v2]] · Your worksheet: [[Auke's review checklist]]*

## Reading "step 2 to 4"

The 23-July architect doc (`docs\prive\2026-07-23\01_ARCHITECT_codekwaliteit_en_route.md`, mirrored in `02_PROCESOPZET_migratie.md`) defines the cleanup route: **Phase 1** = parity sign-off (human, ~0.5–1 day of Erik+Ate ruling on the 4 known deviations) · **Phase 2** = build/CI foundation · **Phase 3** = mechanical cleanup under the net (pure moves, bit-proven before/after, one commit per step) · **Phase 4** = behavior choices (where bug-compatibility ends; Erik decides per case, never AI). I read your "step 2 to 4" as **these** phases. Erik's Gradle work means Phase 2 is half-done; the marathon does the rest of 2, the bulk of 3, and **prepares but never executes** 4. The alternative reading (steps 2–4 of the 13-step week plan: build system → CI → parity dossiers) lands on the same weekend work, so the plan is robust to either. Confirm in checklist Q1.

## The new GUI — what it actually is (issue #14, stated explicitly)

**There are two GUIs, and the port only ever saw the old one.** Everything ported so far — the 51-control Svelte frontend, TAB_SPEC, the catalog — derives from `zero_Interface-Loader@main` / `zero_results_UI@main`: the *old* AnyLogic UI. Meanwhile Bas and Kofi built the **UI-remake** on branches that were never part of any port: this is **new AnyLogic code that exists nowhere in lux2**, and it **supersedes** the old UI as the thing to port. Issue #14 (Ate, assigned to you) is the order to bring it over.

Measured today (`gh api compare`, live):

| Repo | Branch | Delta vs `main` | Where the delta lives |
|---|---|---|---|
| `zero_Interface-Loader` | `main_UI-remake` (0bd8ce0) | **95 commits ahead, 0 behind, 77 files** | Almost entirely UI agents: `Zero_Interface` main screen (12,622 line-changes in Levels + 6,838 in Code), the four tabs (`tabMobility` 3,756 / `tabElectricity` 3,065 / `tabHeating` 2,171 / `tabEHub` 1,289), `UI_EnergyHub` 2,574, `UI_company` 1,172, `UI_Tabs`, **one new agent `tabArea`**. Outside the UI agents only: `Class.J_InfoText.java` (help texts), `Class.Settings.java` (per-project UI config), ~40 icon PNGs, `ModelResources.xml`. **Zero Zero_Loader changes.** |
| `zero_results_UI` | `main_UI-remake` (fa9bf68) | **34 commits ahead, 0 behind, 64 files** | `UI_Results` shell (7 files) + per-chart agents: Netbelasting 5, Profielen 5, Sankey 4, Bars 3, Area/Balans/Batteries/CAPEX/CO2/ConnectionCosts/EnergyCosts 2 each, GTO/Gelijktijdigheid/GespreksLeidraad 1 each |
| `Demo_Bedrijventerrein` | `UI_remake` (82c901f) | **1 commit, 5 files** | The `.alp` + `database/db.script` + cache — demo config to run the remake |

Two facts bound the risk, one needs verification:
- **`behind: 0` on both branches** — the remake is `main` *plus* UI work; there is no divergent base underneath it.
- **The delta is interface-layer only** — no loader logic changed; the integration surface in lux2 is the catalog/effects/serializer layer and the frontend, **not** the engine and **not** the loader.
- **Ate's claim "engine unchanged since the port" is plausible but unverified**: `zero_engine@main`'s last commits are 10 July ("HVHV bij OL", "hydrogen+petrolForTransport asset-flow categories", AVGC changes) — likely already in the port (inventory dated 17 July), but new `OL_*` enum literals are precisely the `.ordinal()` ordering hazard. **Stage G0 verifies this mechanically; nothing is assumed.**

## How the new GUI integrates — the pipeline (Track G)

Runs **in parallel** with everything else from minute one: it shares no files with Tracks A/C/D/F (they own `model\` comments, formatting, KPI fixes; Track G owns clones, spec notes, `catalog`/`server`/frontend). Stages pipeline per agent/screen — **no barriers between stages except the one G0 gate**.

**G0 — Ground the engine claim (¼ h, the only serial gate).** Diff `zero_engine@main` against the engine snapshot the port used (`C:\dev\lux-refactor\zero_engine-main\`). Expected: empty or already-ported. If deltas exist (e.g. new asset-flow-category enum literals): each becomes a review-flagged engine item — additions at the **end** of an enum are safe; any reorder is forbidden; nothing merges without anchors green. Output: `REMAKE_DELTA — engine` note, even if it just says "0 deltas, claim verified".

**G1 — Delta maps (3 agents in parallel, ~1–2 h).** One agent per repo produces a `REMAKE_DELTA` note from the compare data + file reads: per UI agent, what changed in **Levels** (layout, pages, controls — the visual contract) vs **Code** (`f_set*`, `f_initialize*Pages`, selection/filter logic — the behavior contract) vs **Variables** (state). Explicitly covered: the new `tabArea` agent (nobody has ever inventoried it), the `J_InfoText` delta (which help texts are new/changed), the `Settings` delta (new per-project config fields), the chart-selection mechanism in `UI_Results`, and what the demo's `.alp`/`db.script` commit actually carries. **The demo `db.script` is NOT adopted into lux2 data without a table-level diff — it's a parity-sensitive input.**

**G2 — Remake spec (parallel per changed agent, reader≠writer).** The TAB_SPEC discipline applied to the remake: page structure from `f_initialize*Pages` **add-order** (never XML document order — the known trap), control inventory with ranges/steps/defaults/labels/actions, chart selection model, count reconciliation per agent. Agents G1 marks as *unchanged* inherit the existing `docs\ui\TAB_SPEC.md` — no wasted re-extraction. Ate's #14 bullet list becomes the acceptance columns: chart selection menu · slider selection menu + pages · GC filter/group select · hub configurator · CompanyUI · multi-GC building click → GC picker (default accumulated) · clickable map fed **only** by engine-provided GIS · scenario buttons · LUX colors · large graph area.

**G3 — Backend delta port (the "code not ported yet" lands here).** The remake's *Code* deltas — new/changed effect functions, selection/filter/group logic, chart data requirements, `J_InfoText` texts, `Settings` fields — are ported into lux2's interface layer (`catalog`/`SliderEffects`-equivalents/serializer/`CatalogServer`), following the established conventions: **verbatim bodies, UI tails stripped, every strip declared, `// GERECONSTRUEERD:` markers on deviations, reader≠writer verification per function cluster.** The engine is not touched (G0 guards the one exception path). Anchors + balance green per merge prove the interface layer shifted no physics. Where the remake's UI needs data the engine can't serve yet (the 6 known blocked chart modules, hub state) the gap is recorded in the spec note as *blocked-honest* — never faked.

**G4 — Frontend build (per screen, pipelined).** Svelte 5 screens from G2 specs on the existing catalog-driven pattern + LUX design system. A screen starts the moment **its** spec and **its** backend needs are met — no waiting on sibling screens. Priority order (= checklist Q5): main shell (slider selection-menu + pages, chart selection menu, scenario buttons, large graph area, LUX colors) → clickable map + multi-GC picker → GC filter/groups (needs `/results` to expose GC-type — small server change, no physics) → CompanyUI (the select-a-connection paradigm) → hub configurator last (weakest engine state).

**G5 — Verification (per screen, immediately after its G4).** Browser check against the remake: acceptance = Ate's #14 list + the G2 spec row by row; side-by-side with remake screenshots (from #14 and any captures you make from AnyLogic with `Demo_Bedrijventerrein@UI_remake`). Every verified screen: commit, merge, one Log line with counts (controls present/total, charts wired/total).

**Why this is safe AND fast**: the only human on the critical path is you at G5 taste-checks (batched, whenever you look); the only serial gate is G0 (¼ h); everything else pipelines per agent/screen across however many Opus sessions the two machines carry.

## Phase 0 — the net first (Sat morning, ~1–2 h AT, blocks Tracks A/C/F — *not* Track G's G0–G2)

| # | Step | Done-when |
|---|---|---|
| 0.1 | **Survey fixture into lux2** — today's log shows lux2 looks for `spike\fixtures\survey_fixture_businesspark.json` (old-repo path, absent here) and silently skips the survey branch. Copy from lux-refactor or fix the path. | BP run loads surveys; numbers re-baselined |
| 0.2 | **Regression net as Gradle tests**: balance sentinel (<1e-6, both datasets) + bit-anchor test (string-exact totals, both datasets) + compile gate, ported from `spike\tools\run_tests.ps1`/`gate.ps1` logic. **Capture lux2's own baseline anchors** — inherited lux-refactor numbers are not valid here. | `gradlew test` red on an injected 1-bit regression, green otherwise |
| 0.3 | **CI stub**: GitHub Action — compile + tests + balance on every push. | First green run on origin |
| 0.4 | **Clone the three remake branches** beside lux2 (read-only). *Track G's G0–G1 start here, in parallel with 0.1–0.3.* | Sources on disk |
| 0.5 | **File-ownership map + machine-2 setup** (clone, handoff prompts, 5-section skeleton). | Prompts in `Plans\` |

## The other tracks (parallel with Track G)

**Track A — Comments back + AVGC sources (issues #12-comment, #11).** The measured loss: 74 URLs + 95 descriptions from AVGC `Variables.xml`, plus abridged narrative comments across ~210 model files. Fan out per package: diff ported file vs `_alp` original, reinstate original comments verbatim, never touch a code token. Proof per file: comment-stripped diff = byte-identical code; anchors green per merge. `// GERECONSTRUEERD:` markers and faithful-vs-reconstructed labels survive. ~½–1 day AT fan-out, HT ≈ 0. *Waits only on Phase 0.2 (the net).*

**Track C — Formatter proof on one package (issue #12, Erik's 2-commit workflow).** Compile original AnyLogic agents → format → commit 1 (clean baseline, no AI hand) → re-apply the port's customizations → commit 2 → PR shows exactly what the AI changed. Member/enum reordering **off** for model code (checklist Q8). Trial on one package, measure, then full run. ~2 h + 2–4 h AT.

**Track D — Small verified fixes.** Zelfvoorziening 0% vs engine 54.94% (serializer's battery-only closure is the prime suspect); Verbruik 17,087 vs 26,857 gets a definition dossier, not a silent choice (Q10). Frontend/serializer only.

**Track F — Structure (issues #10, #1) — mechanical and unowned only.** Loader split (#10, unassigned): pure moves, bit-proven, one commit per step. Module split (#1): **proposal note only** — Erik's call. Ate's #9/#4: hands off (Q4).

## Monday and the rest of the week

- Package the weekend reviewably: formatter 2-commit PR(s), comments PR, the GUI screens, a numbers-first team summary (AT/HT split, faithful-vs-reconstructed, what was deliberately not touched and why).
- **Parity sign-off conversation** with Erik + Ate (Phase 1): the 4-deviation dossiers (prepared Sunday, ~1 h AT).
- **Erik's API description** (#2): react when it lands; #8 skeleton follows his shape.
- Remaining G4 screens; sessions/apply-run groundwork if Erik's design points there; Ate's #13 diagram offered a home in the vault.
- Wednesday checkpoint: measure against estimates; descope rule ≥2× → cut and log.

## Estimates (AT = AI wall-clock across parallel agents; HT = Auke's hands)

| Block | AT | HT |
|---|---|---|
| Phase 0 net + fixture + CI + clones + machine 2 | 1–2 h | 15 min |
| G0 engine-claim check + G1 delta maps | 1–2 h | 0 |
| G2 remake specs (changed agents only) | 3–5 h | 30–60 min spec eyeball vs remake screenshots |
| G3 backend delta port | 4–8 h | 0 (reader≠writer is AI-side) |
| G4+G5 screens 1–3 (shell, map, filter/groups) | 8–16 h | ~1–2 h taste checks, batched |
| G4+G5 screens 4–5 (CompanyUI, hub) | 6–12 h | 30 min |
| Track A comments (~210 files) | 4–8 h fan-out | ~0 |
| Track C formatter proof → full run | 2 h + 2–4 h | Erik async Monday |
| Track D KPI fix + dossier | 1–2 h | 5 min |
| Track F loader split | 3–6 h | ~0 |
| Parity dossiers (Sunday) | 1 h | 0 |
| **Weekend total** | **~34–66 h AT** (fits 2 machines × 2 days, parallel) | **~3–5 h, all batchable** |

Lead time: zero this weekend (nobody waiting); Monday the team rhythm resumes.

## Risks

| Risk | Likelihood | Mitigation |
|---|---|---|
| **Remake integration misread** (new code, never inventoried) | The reason Track G is staged | G1 delta maps before specs; G2 reader≠writer; G5 side-by-side per screen; new `tabArea` explicitly on the list |
| **Engine delta hides behind Ate's "unchanged" claim** (10-July commits: OL enum additions) | Low but high-impact | G0 mechanical diff before any G3 merge; enum additions end-only, reorder forbidden |
| Demo `db.script` adopted blindly → parity data shifts | Medium | Table-level diff first; adoption is its own reviewed commit |
| Formatter/refactor silently changes behavior | Known | Anchors + balance per merge; reordering off; comment-stripped-diff proof |
| lux2 baseline ≠ lux-refactor baseline | Certain (fixture, restructuring) | 0.1/0.2 first; lux2's **own** anchors |
| Parallel sessions collide | Medium | File-ownership map; branch-per-session; **merge immediately**; orchestrator watches |
| Ate's/Erik's items done uninvited | Real | Q4 default: hands off; proposals only |
| Blocked engine modules stall screens | Known (6 charts, hub state) | Blocked-honest in spec; build what the engine serves |
| Auke becomes the critical path | The failure mode you named | Defaults-at-GO on every checklist question; G5 checks batched; zero mid-track approval points |

## The three review rounds (process, not nicety — execution waits on all three)

**Defaults-at-GO rule (new, to keep you off the critical path)**: every checklist question carries a recommendation; **any question unanswered at GO resolves to its recommendation**. Your round-1 review is veto-style — read, strike what's wrong, ignore the rest — not a 10-answer obligation.

1. **Auke, adversarial** — [[Auke's review checklist]]: attack the plan; answer or veto; silence = the recommendation stands.
2. **Fable, adversarial** — re-read strategy + plan against your changes, hunting: promises without instruments, trust hazards, sequencing errors, contradictions with the digests — **plus, explicitly: is parallelisation maxed out and is Auke off the critical path?** Audit questions: does any track wait on another without a file-level reason? Is every Auke touchpoint batchable or defaulted? What is the longest serial chain in hours, and can it be split? Changes logged in this note.
3. **Opus, adversarial executability** — a fresh Opus session reads the final plan as its executor: can I do each track with the named files and gates; what's underspecified; where will I stall — **plus the same critical-path audit from the executor's seat**: which stages will actually serialize in practice (shared files, gate contention, merge queues), where does the plan overstate parallelism, and what would it re-order for wall-time? Its objections get fixed into the plan and become the session prompts.

Then: GO, and the plan's status flips to *running*.
