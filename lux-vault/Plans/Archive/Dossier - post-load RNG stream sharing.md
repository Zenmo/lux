# Dossier — post-load RNG stream sharing

*One-pager for Auke's pre-select (card **A-04**). Sibling dossiers: [[Dossier - Verbruik KPI scope-mix]] · [[Dossier - setCapacities_kW writes before validate]] · [[Dossier - getTotalProduction_kWh guard + inert asset-flow categories]]. Status: open.*

## In one paragraph

The engine's random-number story is half-fixed. On 25 July the compat stub's one process-wide `Random(20240101L)` was made to restart at its seed at the top of every model build, which killed the 0.35 % spread that came from build order alone. The half that was deliberately left open: draws made *after* a load, and the fact that the stream is one static field shared by every thread in the process. Reading the code today, the second half is smaller and differently shaped than the fix note said. **The engine stream is barely reachable after a load at all** (one narrow path, and that path resets it first). **What is genuinely path-dependent after a load is a different thing** — the catalog layer's own three seeded slider streams — and that path-dependence is faithful to AnyLogic, so changing it is a team behaviour choice, not a bug fix. The one live, un-argued risk left is **two datasets served concurrently sharing one static stream**.

## What is measured (the facts)

Pre-fix order-dependence, BUSINESSPARK `consumed_MWh`, same code / data / machine ([[Log]] 25 Jul, [[Log-sessions/phase0]] §2):

| position in the JVM | consumed_MWh | Δ vs anchor |
| --- | --- | --- |
| first model in a fresh JVM (= the anchor) | 47786.55129723124 | 0 |
| after one earlier BUSINESSPARK build | 47665.876366483215 | −120.675 MWh |
| after one earlier WOONWIJK build | 47954.4487810076 | +167.897 MWh |

That is a **0.35 % spread from execution order alone**. WOONWIJK moved **4429 → 4430** energy assets the same way.

After the fix, measured: `:merged:test` **12 tests, all passed, 2m15s**. The gate test `energy.lux.parity.RngResetOrderIndependenceTest` builds **three models in ONE JVM** (BP, WW, BP); all three hit their anchors bit-exact — BP #1 and #3 both `consumed = 47786.55129723124`, WW #2 `16923.768896245` with **4429** assets. Balance closes in all three (−7.276e-11 / 1.455e-11 MWh, tolerance 1e-9). Red-proof run and reverted: with the switch off, build 2 came out at **16909.606163049913** against anchor 16923.768896245 (**−14.163 MWh, −0.084 %**) with **4430** assets — the phase-0 number reproduced on demand.

Code, read today. The switch: `Agent.RESET_RNG_PER_MODEL_LOAD` at `C:\dev\lux2\backend\anylogicstub\src\main\java\com\anylogic\engine\Agent.java:49`; the reset at `:57-60`; the one call site at `C:\dev\lux2\backend\merged\src\main\java\energy\lux\loader\HeadlessLoader.java:150`.

**Every call site that touches the shared engine stream — 6 in total:**

| file:line | draw | when it runs |
| --- | --- | --- |
| `...\loader\InterfaceStartup.java:178` | `randomTrue` (fixed-seed shuffle) | during load only (called from `HeadlessLoader.java:231`) |
| `...\model\GridConnection.java:913` | `uniform_discr(2,300)` cooking tracker | **unreachable today** — needs a `J_EAConversionHob`, and `new J_EAConversionHob` occurs **0 times** in `backend\merged\src\main\java` |
| `...\model\GridConnection.java:960` | `uniform_discr(1,7)` truck trips | load, and post-load via a brand-new vehicle |
| `...\model\GridConnection.java:963` | `uniform_discr(1,7)` van trips | idem |
| `...\model\GridConnection.java:967` | `uniform_discr(0,200)` car trips | idem |
| `...\model\GridConnection.java:969` | `uniform_discr(0,200)` car-trip retry | idem |

The only post-load producers of a null-tracker vehicle (the condition at `GridConnection.java:1183-1187` that triggers a draw) are `...\scenario\VehicleScenario.java:341` (EV), `:520` (petroleum) and `:699` (hydrogen) — all inside a Bedrijventerrein scenario apply. **And that path reloads first**: `CatalogServer.java:586` does a `freshLoad(...)` (→ `loadAndBuild()` → reset) immediately before `BusinessparkScenario.applyScenario(...)` at `:587`. So the shared stream is at a known state each time.

The Woonwijk path applies in place (`CatalogServer.java:581`) and reaches the shared stream **not at all**: the EV slider effect (`...\catalog\SliderEffects.java:827, :845`) hands the *existing* trip tracker to the new vehicle, so no draw.

What *is* path-dependent post-load is the catalog layer's own streams, created once per catalog build and captured in the slider lambdas: `SliderCatalog.java:185` (cooking, seed 20240701), `:187` (airco, 20240701), `:381` (private-parking EV, 20240701). Move a slider 30 → 50 → 30 and you do not get the model back that you started with. This is documented as intended: `SliderEffects.java:799-800` — the slider "is NOT bit-reversible … faithful to the source".

Thread sharing: `CatalogServer` serializes with `synchronized (s)` on the **per-dataset** session (`:56`, `:137`…`:573`). Two *different* datasets (BP and WW) can therefore run at the same time and interleave their draws on the one static `Random`. **Unverified** — no test exercises two datasets concurrently; this is read from the code, not measured.

## Why it is like this (provenance)

The stub was written to give the ported AnyLogic agents somewhere to draw from, with one fixed seed so runs were self-consistent. Phase 0 discovered the cross-load order-dependence while chasing red anchors ([[Log-sessions/phase0]] §2) and left it: "engine/stub ground, and the fix is a behaviour choice". Auke ordered the per-load reset the same day, with a one-word rollback. The three things above were named out of scope in the same commit and written into the code as a Monday item (`Agent.java:41-47`). None of this is AnyLogic *parity* — the seed makes us self-consistent, not AnyLogic-equal; that still needs the pinned-randomness manifest (FABLE §6).

## What it costs us today

- **Reproducibility for one user, one dataset, one browser: nothing measurable.** No path found where the shared stream drifts. Slider path-dependence exists but reproduces AnyLogic.
- **Reproducibility with two datasets open at once: unquantified risk.** Same customer, same scenario, different answer, no bug to point at — the exact failure mode the per-load reset was bought to prevent, one level up. Not measured.
- **A stale statement in the code and in [[Log]]**: both say slider effects that "add hobs" continue the stream. Measured today, no hob path reaches the shared stream at all.

## Options

### A — keep (do nothing)
**Changes**: nothing. **AT**: 0. **Risk**: the concurrent-dataset case stays unmeasured; the stale hob wording stays in the code. **Breaks**: nothing. **Bug-compatible**: yes, by definition.

### B — reseed the catalog slider streams at the start of every apply
**Changes**: reset the three `LoaderRandom.Seeded` streams (`SliderCatalog.java:185/187/381`) at the top of `applyValues`/`applyScenario`, so a slider *value* determines the model regardless of the route taken to it. **AT**: 1–2 h *(estimate, not measured)*, plus a new gate test. **Risk**: medium. **Breaks**: any Woonwijk scenario artifact built by a second-or-later apply on a live model; the first apply on a fresh catalog is unaffected, so the anchors and `ParityHarness.java:391` should stay bit-exact — **unverified until run**. **Bug-compatible**: **no.** It deliberately overrides documented faithful behaviour (`SliderEffects.java:799-800`), so iron rule 1 makes this Erik's/Ate's call, not ours.

### C — give the engine stream one owner per thread
**Changes**: turn the static `Random` in `Agent.java:19` into a `ThreadLocal` seeded at `RNG_SEED`, and have `resetRandomStream()` reset the calling thread's copy. One file, ~10 lines, **0 call sites move** (the 6 above keep their exact draw sequence). **AT**: 2–4 h including the gate re-run *(estimate)*. **Risk**: low. **Breaks**: nothing in a single-threaded load — the sequence per thread is identical to today's, so the 4 anchors must stay bit-exact; the existing 2m15s gate proves or disproves it in one run. Caveat: if a future load is ever parallelised *within* one build, draws would split per worker and results would change — that would need its own decision. **Bug-compatible**: yes for every execution shape we run today.

B and C are independent; either, both, or neither.

## Recommendation

**C, and not B — with A as the acceptable answer if we would rather spend the hours elsewhere.** Reasoning, marked as opinion: C removes the only exposure that is live and un-argued (two datasets, one static stream) at no behaviour change, and the existing gate is a sufficient instrument to prove that. B is not a fix — it overrides behaviour the code documents as faithful to AnyLogic, which iron rule 1 reserves for Erik and Ate; if Auke wants it, it should travel as a proposal to them, not as cleanup. Regardless of the choice, the stale "slider effects that add hobs" wording in `Agent.java:41-47` and in the [[Log]] entry should be corrected to what is measured here (~10 min AT).

## Auke's pre-select

**Answer:** _(A / B / C — type here)_
