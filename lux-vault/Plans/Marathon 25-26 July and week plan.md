# Marathon 25–26 July + week plan

*Status: waiting on Auke (adversarial review round 1 of 3) · Written 25 July 2026 by Fable (strategist). Execution by Opus once all three review rounds clear — **nothing in here is executed until then**. Strategy: [[Strategy - LUX v2]] · Your worksheet: [[Auke's review checklist]]*

## Reading "step 2 to 4"

The 23-July architect doc (`docs\prive\2026-07-23\01_ARCHITECT_codekwaliteit_en_route.md`, mirrored in `02_PROCESOPZET_migratie.md`) defines the cleanup route: **Phase 1** = parity sign-off (human, ~0.5–1 day of Erik+Ate ruling on the 4 known deviations) · **Phase 2** = build/CI foundation · **Phase 3** = mechanical cleanup under the net (pure moves, bit-proven before/after, one commit per step) · **Phase 4** = behavior choices (where bug-compatibility ends; Erik decides per case, never AI). I read your "step 2 to 4" as **these** phases. Erik's Gradle work means Phase 2 is half-done; the marathon does the rest of 2, the bulk of 3, and **prepares but never executes** 4. The alternative reading (steps 2–4 of the 13-step week plan: build system → CI → parity dossiers) lands on the same weekend work, so the plan is robust to either. Confirm in checklist Q1.

## Shape of the marathon

- **Who**: Fable = strategist/orchestrator (this session + one on machine 2 if needed). **Opus = all execution sessions.** Auke = decisions, remake screenshots review, and the things only a human with a GitHub account and two computers can do.
- **Mandate**: once the three review rounds clear, full mandate. No per-step approvals. Commit + merge immediately per unit — parallel sessions need a clear way; hanging merges are the traffic jam that kills the weekend. Interrupts to Auke only for genuinely meaningful decisions (the checklist defines what those are).
- **Parallelism**: 2 machines × 2 Max accounts. Sessions are partitioned by **file ownership** (the proven 14-July pattern: worktree/branch per session, disjoint file sets, orchestrator merges at green). Machine 2 coordinates via `origin` — push early, pull often.
- **Verification**: every commit gate-green. Comment work proven **comment-only** mechanically (strip comments+whitespace from before/after, require byte-identical code). Anchors after every merge. UI screens verified in the browser against remake screenshots. Reader≠writer on anything physics-adjacent.
- **Honesty**: no claim without a number. Anything reconstructed is marked. Skipped ≠ silent — every cut is logged.

## Phase 0 — the net first (Sat morning, ~1–2 h AT, blocks everything)

Nothing mechanical is safe until lux2 can prove "behavior unchanged" by itself.

| # | Step | Done-when |
|---|---|---|
| 0.1 | **Survey fixture into lux2** — today's log shows lux2 looks for `spike\fixtures\survey_fixture_businesspark.json` (path from the old repo, absent here) and silently skips the survey branch. Copy the fixture from lux-refactor, or fix the path. | BP run loads surveys; numbers re-baselined |
| 0.2 | **Regression net as Gradle tests**: balance sentinel (<1e-6 both datasets) + bit-anchor test (string-exact totals, both datasets) + compile gate. Port logic from `spike\tools\run_tests.ps1` / `gate.ps1`. **Capture lux2's own baseline anchors** — lux2's totals legitimately differ from lux-refactor's (fixture, Erik's restructuring); the anchors pin *this* repo's behavior. | `gradlew test` red on an injected 1-bit regression, green otherwise |
| 0.3 | **CI stub**: GitHub Action — compile + tests + balance on every push. | First green run on origin |
| 0.4 | **Clone the remake branches** (verified reachable today): `zero_Interface-Loader@main_UI-remake` (0bd8ce0), `zero_results_UI@main_UI-remake` (fa9bf68), `Demo_Bedrijventerrein@UI_remake` (82c901f) into a workspace beside lux2. | Sources on disk, read-only |
| 0.5 | **File-ownership map** for the waves below; machine-2 clone + handoff prompts (5-section skeleton) ready. | Map in this note, prompts in `Plans\` |

## Wave 1 — Saturday (parallel tracks, disjoint files)

**Track A — Comments back + AVGC sources (issues #12-comment, #11).** The measured loss: 74 URLs + 95 descriptions from AVGC `Variables.xml`, plus abridged narrative comments across ~210 model files. Fan out per package: each Opus agent diffs ported file vs `_alp` original (`C:\dev\lux-refactor\zero_engine-main\...`), reinstates original comments verbatim, never touches a code token. Mechanical proof per file (comment-stripped diff = identical) + anchors green per merge. The `// GERECONSTRUEERD:` markers and faithful-vs-reconstructed labels **survive** — they are the trust mechanism. ~½–1 day AT across agents, HT ≈ 0.

**Track B — Remake spec extraction (issue #14 groundwork).** The TAB_SPEC discipline on the *new* UI: parallel source readers (reader≠writer) over the remake branches → `REMAKE_SPEC` note: every screen, control, chart, page order (truth = `f_initialize*Pages` add-order, never XML document order), ranges, labels, colors, and the delta vs the old UI already inventoried in `docs\ui\TAB_SPEC.md`. Includes Ate's #14 wish list as acceptance columns (chart selection menu, slider selection menu + pages, GC filter/group select, hub configurator, CompanyUI, multi-GC building click, clickable map fed only by engine GIS, scenario buttons, LUX colors, large graph area). ~½ day AT. **Spec before port — the one UI lesson lux-refactor paid for twice.**

**Track C — Formatter proof on one package (issue #12, Erik's workflow).** Exactly his 2-commit recipe, trialed small: compile original AnyLogic agents → format → commit 1 (clean baseline, untouched by AI) → re-apply the port's necessary customizations → commit 2 → PR shows precisely what the AI changed. Constraint from the strategy: **member/enum reordering off for model code** (ordering is physics — checklist Q8). Prove on `loader` or one model subpackage, measure, then decide full run. ~2 h AT.

**Track D — Small verified fixes.** The two KPI discrepancies found today (Zelfvoorziening 0% vs engine 54.94%; Verbruik 17,087 vs 26,857 — the serializer's battery-only closure debt from the old repo is the prime suspect for the first). Frontend/serializer only, no physics. Each with a before/after number in [[Log]].

## Wave 2 — Saturday evening → Sunday

**Track E — The remake port (issue #14, the centerpiece).** Catalog-driven, on the existing Svelte 5 + LUX design system. Priority order (visible value first; confirm in checklist Q5):
1. Main interface shell per the remake: slider **selection menu + pages** (kills the long scroll), **chart selection menu**, scenario buttons, **large graph area**, LUX colors.
2. Clickable map wired to selection (engine-provided GIS only — Ate's hard rule), multi-GC buildings → GC picker, default accumulated.
3. **GC filter/group select** → grouped results in charts (needs `/results` to expose GC-type — a known withheld field; small server change, no physics).
4. **CompanyUI** (per-GC sliders — the select-a-connection paradigm the old plan identified as the unlock for all detail screens).
5. **Hub configurator** last — engine-side capacity-sharing state is the least complete; build what the engine can honestly serve.

Each screen: build → browser-verify against remake screenshot → commit → merge. Blocked charts stay blocked honestly (6 need engine modules; never fake data). The 7 company vehicle sliders stay unexposed (source infinite loop — standing decision).

**Track F — Structure (issues #10, #1) — only what's mechanical and unowned.** Loader split (#10, unassigned): `HeadlessLoader`-equivalent (3,677 lines in the old repo) into thematic classes — pure moves, bit-proven, one commit per step. Backend module split (#1, Erik's design question): **prepare a proposal note, don't execute** — it's his architecture call. Ate's #9 (folder naming) and #4 (Lombok): **his; hands off** unless Q4 says otherwise.

## Monday and the rest of the week

- Package the weekend as reviewable artifacts: the formatter 2-commit PR(s), the comments PR, the UI screens, a numbers-first summary for the team (AT/HT split, what's faithful vs reconstructed, what's deliberately untouched and why — the sequencing-communication lesson).
- **Parity sign-off conversation** with Erik + Ate (Phase 1, the missing signature): present the 4-deviation dossier; their ruling per case.
- **Erik's API description** (#2): react when it lands; #8 skeleton follows his shape.
- Ate's #13 architecture diagram: offer the vault as its documentation home.
- Remaining remake-port screens; sessions/apply-run split groundwork if Erik's design points that way.
- Wednesday checkpoint: measure against this plan; descope rule — anything ≥2× its estimate gets cut and logged, not pushed through.

## Estimates (AT = AI wall-clock across parallel agents; HT = Auke's hands)

| Block | AT | HT |
|---|---|---|
| Phase 0 net + fixture + CI + clones | 1–2 h | 15 min (origin push rights, machine 2) |
| Track A comments (~210 files) | 4–8 h fan-out | ~0 |
| Track B remake spec | 3–5 h | 30–60 min (screenshot review) |
| Track C formatter proof → full run | 2 h + 2–4 h | Erik async Monday |
| Track D KPI fixes | 1–2 h | 5 min |
| Track E remake port, screens 1–3 | 8–16 h | 1–2 h (look at screens, taste calls) |
| Track E screens 4–5 | 6–12 h | 30 min |
| Track F loader split | 3–6 h | ~0 |
| **Weekend total** | **~28–55 h AT** (fits 2 machines × 2 days parallel) | **~3–5 h** |

Lead time is the meeting rhythm's property: zero this weekend (nobody waiting), Monday the team review starts.

## Risks

| Risk | Likelihood | Mitigation |
|---|---|---|
| Formatter/refactor silently changes behavior | The reason Phase 0 exists | Anchors + balance per merge; enum/member reordering off; comment-stripped-diff proof |
| lux2 baseline ≠ lux-refactor baseline confuses verification | Certain (fixture, restructuring) | 0.1/0.2: fix fixture, capture lux2's **own** anchors first |
| Parallel sessions collide | Medium | File-ownership map, branch-per-session, **merge immediately**, orchestrator watches |
| Doing Ate's/Erik's items uninvited re-ruffles feathers | Real | Q4: default hands-off #9/#4/#1-execution; proposals instead |
| Remake spec misread (new UI, nobody's inventoried it) | Medium | Spec-first with reader≠writer; Auke eyeballs spec vs remake screenshots before port |
| Blocked engine modules stall UI screens | Known (6 charts, hub state) | Build what the engine serves; blocked = visibly blocked, never faked |
| Weekend push model surprises the team Monday | Medium | Q3; whatever the answer, Monday summary is numbers-first and complete |

## The three review rounds (process, not nicety — execution waits on all three)

1. **Auke, adversarial** — [[Auke's review checklist]]: the 10 decisions that are actually yours, each with context and a recommendation. Attack the plan; write answers in the note or say them in chat.
2. **Fable, adversarial** — I re-read strategy + plan against your changes, hunting for: promises without instruments, trust hazards, sequencing errors, anything that contradicts the digests. Changes logged in the plan notes.
3. **Opus, adversarial executability** — a fresh Opus session reads the final plan as the executor and must answer: can I do each track with the named files and gates, what's underspecified, where will I stall? Its objections get fixed into the plan (and its session prompts get written from the result).

Then: GO, and the plan's status flips to *running*.
