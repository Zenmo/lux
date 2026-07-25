# Strategy — LUX v2

*Status: waiting on Auke (adversarial review round 1) · Written 25 July 2026 by Fable, from a 13-agent study of all 56 documentation files in `C:\dev\lux-refactor` (every .md covered, verified by a completeness pass) plus all 14 GitHub issues. This note is meant to outlive the port. Index: [[Plans]] · Plan: [[Marathon 25-26 July and week plan]] · Your worksheet: [[Auke's review checklist]]*

## What v2 is for

**LUX v2 is the team's shared, AnyLogic-free home for the energy twin.** `lux-refactor` proved the thing could exist: the engine ported verbatim and bug-compatible, parity against golden masters, a first web UI. But it was one person's machine, one person's toolchain (15 PowerShell scripts), one person's speed — and it ruffled feathers. `lux2` is the opposite move: Erik laid a Gradle foundation, the team filed 14 issues, and the code becomes something the whole team can read, run, review and extend. The port made it *work*; v2 makes it *theirs*.

Success, concretely: the team develops in this repo without AnyLogic, projects become configuration instead of code, and the new UI-remake (the team's own design, issue [#14](https://github.com/Zenmo/lux2/issues/14)) runs in the browser. The measure is team adoption, not lines — the vision doc's 6-month bar: both demos served, ≥1 paid project, team members shipping features and reviews.

## Where we actually stand (measured, 25 July)

**Done and verified:**
- Engine ported verbatim: 26/26 agents, 138/151 classes (13 missing are provably dead source), ~99.8–99.9% character-identical where measured. In lux2: 243 Java files, 210 of them `model`.
- Parity: 8 golden masters (2.51 GB, SHA-manifested, in `C:\dev\lux-refactor\golden\`), 7/7 scenarios run headless, residual diffs −0.18%…−0.31% quantitatively attributed to RNG stream order (reseed spread ~185 MWh ≫ gap ~35 MWh, decision B5). Balance closes < 1e-10 everywhere.
- lux2 runs end to end on this machine (verified today: backend 8080, 223 GCs, balance 1.46e-11 MWh; frontend 5175, KPIs match engine, 0 console errors).
- A working data-driven web UI exists in lux-refactor: 51 of 213 AnyLogic controls, 13/16 charts, entirely catalog-driven (a new slider = one catalog row, zero frontend code).

**Not done — the honest gap list:**
- **Formal parity sign-off (L9.2) was still open in the 23-July docs.** Team support for cleanup arrived before the signature did. This ordering must be made explicit, not assumed away (→ checklist Q2).
- **The comments Claude removed**: quantified as 74 URLs + 95 descriptions from AVGC `Variables.xml` at 0 in the port, plus abridged narrative comments across the ported files. Ate's claim was confirmed by the port's own audit. Issues [#12](https://github.com/Zenmo/lux2/issues/12)/[#11](https://github.com/Zenmo/lux2/issues/11).
- **lux2 has no regression net.** The 4 bit-anchors, balance sentinel, parity harness and 5 gate tests live in lux-refactor's PowerShell world; lux2's Gradle build has none of them. Today's backend numbers differ from the lux-refactor anchors partly because **lux2 looks for the survey fixture at `C:\dev\lux2\spike\fixtures\` — a path that doesn't exist here — and silently skips the survey branch** ("0 surveys" in today's log). Cleanup without first porting the net is flying blind.
- The UI gap: 162 of 213 old controls unported — and #14 is not about the old UI but the team's **new remake** (branches `main_UI-remake` / `UI_remake`, verified reachable today), which nobody has spec-extracted yet.
- Project modularity (~50 scenario literals in 17 files, 8 `residential()` switches), Excel ingest (0 lines), sessions (one shared ModelSession per dataset — two browsers fight), auth (binds 0.0.0.0, CORS open), `:shared` still a Kotlin template.

## The iron rules that survive the port

These carry from the lux-refactor constitution into v2 — they are what kept modeler trust alive:

1. **Bug-compatible is correct behavior until the team decides otherwise.** The kept-for-parity list is long and deliberate: PVT EASTWEST→SOUTH fall-through, dead `== Double.NaN` guard, warn-only balance check, the 17,023,789 kWh BP pool back-fit (naively "fixing" it to the golden's 10M reopens a ~6.8 GWh gap), ghost-vans read in the car slider, the sacred typo `map_gridOperatorTarrifs`, dead leap-year branch. Fixing any of these is a **Phase 4 behavior choice, decided by Erik/Ate per case — never by an AI during cleanup.**
2. **Ordering is load-bearing.** Enum literal order (`.ordinal()` indexing, `values()[i]`, EnumSet FP-sum iteration), `c_gridConnections` creation order (proven: reordering 8 chargers shifted production 4,835→3,539 MWh), the `c_gridNodeExecutionListReverse` alias, field-initializer order, serial FP summation order. **Any formatter or refactor that reorders these changes physics.**
3. **Reader ≠ writer.** Independent second readers caught a wrong-function slider wiring, a color swap, a stale spec claim — errors the balance gate passed. Physics-adjacent work gets adversarial verification; physics itself gets human sign-off.
4. **Judgement by instruments.** Green = anchors bit-identical + balance closed + build 0 errors, never "the code looks right". Numbers first, faithful-vs-reconstructed always marked.
5. **Two-speed governance.** Frontend/API/tooling: AI builds fast, gates catch errors. Engine: review-gated, Java is the modelers' modeling language. Erik = architecture owner, Ate = code owner (team decisions of 23 July).

## The architecture direction

Ate's three-layer model (endorsed in the 23-July architect doc, sketched in issue [#13](https://github.com/Zenmo/lux2/issues/13)): **(1) a logic-free frontend** — even slider state lives server-side; **(2) a Java middle layer holding state** — the catalog/session layer; **(3) domain logic that knows only variables.** The embryo exists and works: `GET /catalog` + `POST /values` with a declarative, order-carrying SliderDef catalog rendered generically. Erik's use-case list (issue [#2](https://github.com/Zenmo/lux2/issues/2)) is the API's functional spec; **Erik explicitly said he will describe the implementation and hand it over — the API design is his to shape, ours to build.** Known must-fixes when that lands: session-per-user, apply/run split (Ate's wish), results DTOs (the engine's `J_RapidRunData` is `@JsonIgnoreType` on purpose), scalars/duration-curves per scope — never raw 719×35,040 series.

## What carries over from lux-refactor, and as what

| Carry-over | As |
|---|---|
| Golden masters (2.51 GB) + parity harness + anchor/balance gates | **Active instruments** — port the net into lux2's Gradle build before cleanup |
| `_alp` original sources (zero_engine-main etc.) | **Ground truth** for comment reinstatement and any faithfulness dispute |
| `docs/ui/TAB_SPEC.md` method (spec-first, parallel readers, reader≠writer, count reconciliation) | **The method** for spec-extracting the new UI-remake |
| LUX design system (`styleguide\`, tokens, dataviz rules, colorblind-safe rule) | **Live** — already in `frontend\src\lux\` |
| Constitution rules (commit discipline, AT/HT/lead-time, gates, two-speed governance) | **Adopted** into [[Workflow]] |
| Everything else (handoff prompts, recon reports, night-sprint plans) | **Archive to consult** — file:line-cited and trustworthy, but check against lux2's code before acting; stale numbers circulate in the older handoffs |

## The people, because they are the strategy

Erik (the only career coder; architecture owner; lost a day to a repo that wouldn't compile — developer experience is trust for him). Ate (knows the model line by line; code owner; feared losing his Java; his remake becomes the template — **frame the port of it as recognition, not replacement**; his wording preferences matter, see issue #9 which he assigned to himself). Luc (conceptually strongest, AI-skeptical — wins on proof, not persuasion). Bas & Kofi (built the remake). Naud (uses Claude-project-style documentation himself — ally for this vault). The lesson written in the process docs after the feather-ruffling: *proof per step, not persuasion; communicate sequencing before a reviewer trips over it; let colleagues own their pieces.* The two-day marathon exists **because** the team swung to support — the deliverable that keeps them there is reviewable, gate-green work on the things they asked for, plus their own UI running in a browser.

## Answers this note gives to open choices

- **B (what is v2 for)** — answered above; tick it if you sign off on this note.
- **E (what carries from lux-refactor)** — the table above.
- **C (UI language)** — recommendation lives in [[Auke's review checklist]] Q7.
