# Phase 0 executor — session log

*Append-only, one session. Owner: the Phase-0 executor of the marathon plan ([[Marathon 25-26 July and week plan]] §Phase 0). This file only; no other vault note is touched by this session.*

Working copy: **`C:\dev\lux2-wt-phase0`** — a separate git worktree, not the shared `C:\dev\lux2` checkout. Reason below (unit 1, §0).

---

## Unit 1 — gate tests as JUnit (plan 0.2)

**Result: green. 11 tests, 1 min 29 s, all four anchors bit-exact, both red-proofs demonstrated.**

| project | consumed_MWh | produced_MWh | balance closure | tolerance |
|---|---|---|---|---|
| BUSINESSPARK | 47786.55129723124 | 37983.879497671085 | −7.276e-11 MWh | 1e-9 |
| WOONWIJK | 16923.768896245 | 4797.0246915259695 | +1.4552e-11 MWh | 1e-9 |

Structure, BUSINESSPARK: 225 grid connections / 1491 energy assets / 38 grid nodes / 230 connection owners — i.e. the fixture loaded (13 surveys). WOONWIJK: 719 grid connections / 4429 energy assets.

### 0. Why a separate worktree

The shared checkout `C:\dev\lux2` has one HEAD and several sessions committing into it. Measured at 12:0x: two commits from other sessions (`841fcbe` G1 delta map, `630d2d5` machine-2 guide) landed on this session's feature branch because HEAD happened to point there. Fixed without losing anything:

- `main` in the shared checkout fast-forwarded to `origin/main` (`a014d98`) and left there;
- `841fcbe` — the G1 delta map, the only work that exists **nowhere else** (not on `origin/main`) — preserved as local branch **`rescue/g1-remake-delta`** in `C:\dev\lux2`. Two vault files: `lux2-vault/Plans/REMAKE_DELTA - demo.md`, `lux2-vault/Log-sessions/G1-demo.md`. *Whoever owns G1 should push or cherry-pick it; this session did not.*
- `630d2d5` needed no rescue: the same content is on `origin/main` as `a014d98`.

All Phase-0 work now happens in the worktree `C:\dev\lux2-wt-phase0` on its own branch, so no other session's commit can land in it.

### 1. What was ported

The 5 gate programs from `C:\dev\lux-refactor\spike\src\test\java\com\zenmo\zero\` became JUnit tests under `C:\dev\lux2\backend\merged\src\test\java\energy\lux\`, `com.zenmo.zero.*` → `energy.lux.*`, `System.exit(1)` → failed assertion:

| gate program | JUnit test | asserts |
|---|---|---|
| `spike.SmokeTest` | `energy.lux.spike.SmokeTest` | profile sampler, `LUXMath`, asset-flow aggregation |
| `spike.MicroModelTest` | `energy.lux.spike.MicroModelTest` | 2-asset connection stepped a day; peak 9.000 kW |
| `loader.IngestTest` | `energy.lux.loader.IngestTest` | 11 ingest counts + upsampler interpolation and year-wrap |
| `loader.RunTest` | `energy.lux.loader.RunTest` | BP structure + BP anchors on the RAW loader path |
| `catalog.CapacitySharingTest` | `energy.lux.catalog.CapacitySharingTest` | 5 tests: window, night-wrap, weekend split, radio indices, throw |

Two additions beyond the port, both needed to make `:merged:test` the actual merge gate:

- **`energy.lux.parity.BusinessparkAnchorTest` + `WoonwijkAnchorTest`** — the anchors on the *parity* path, i.e. `ParityHarness` with scenario `"Huidige situatie"`, which is the only sanctioned anchor source. Without these the gate covered one project and one code path.
- **`ParityHarness.buildAndRun(...)`** — the loader + scenario-preset + `f_runRapidSimulation` block lifted verbatim out of `main` so the tests measure the *same* code as the CLI instead of a look-alike copy. Body unchanged line for line; only `return em;` is new. Nothing in `energy.lux.model` was touched.

**`CapacitySharingEffects` did not exist in lux2** (lux2's snapshot predates it; `CatalogServer` is 444 lines here vs 581 in lux-refactor). Its 5 model dependencies all exist, so the class was copied verbatim from `C:\dev\lux-refactor\spike\src\main\java\com\zenmo\zero\catalog\CapacitySharingEffects.java` (package/import rename only) to give the 5th gate test a target. **The `POST /capacity-sharing` endpoint was deliberately NOT ported** — that is G3's call, and this session did not want to pre-shape it.

### 2. The finding that cost the most time: the engine is order-dependent within a JVM

First full run: BP consumed **47665.876366483215**, WW consumed **16909.606163049913** — both anchors red, both *produced* anchors exactly right. Not a regression: `com.anylogic.engine.Agent` (the AnyLogic-compat stub) holds **one process-wide random stream**, `private static final Random RNG = new Random(20240101L)`, never reset. The loader's discrete draws (charger-profile / DHW / pattern-row assignment) consume from it, so the second model built in a JVM continues the stream where the first stopped.

Measured, BUSINESSPARK `consumed_MWh`, same code, same data, same machine:

| position in the JVM | consumed_MWh | Δ vs anchor |
|---|---|---|
| first model in a fresh JVM | 47786.55129723124 | 0 (the anchor) |
| after one earlier BUSINESSPARK build | 47665.876366483215 | −120.675 MWh |
| after one earlier WOONWIJK build | 47954.4487810076 | +167.897 MWh |

That is a **0.35 % spread from execution order alone**, and it is not a test artifact: any process that builds a second model — `CatalogServer` reloading, a batch of scenarios in one JVM — inherits it. The stub's own comment already flags the seed as parity-incomplete; what it does not say is that it is not even *self*-consistent across two loads. **Not fixed here** (engine/stub ground, and the fix is a behaviour choice), flagged for a separate unit.
> **Fixed later the same day** (25 Jul, on Auke's instruction — see [[Log]]): the stream is now restarted at its seed at the top of `HeadlessLoader.loadAndBuild()`, with a one-word rollback (`Agent.RESET_RNG_PER_MODEL_LOAD`). The three rows above are exactly what the new gate test `energy.lux.parity.RngResetOrderIndependenceTest` now collapses onto the anchor. The numbers in this entry stay as measured — they are the record of the pre-fix engine.

Gate consequence, applied: `forkEvery = 1` in `merged/build.gradle.kts` (one JVM per test class) and one anchor test class per project. With that, all four anchors reproduce bit-exact.

WOONWIJK energy assets also move with the order: **4429** in a clean JVM, 4430 in a polluted one. The clean number is what the test pins.

### 3. Two more things the gate needed

- **`maxHeapSize = "6g"`** on the test task, per plan. Measured actual need: the tests peak at **0.46 GB (BP)** and **1.89 GB (WW)** heap in use, because they read the totals off the model and never build the ~500 MB parity document. The 6 GB floor is inherited from the CLI, not required by these tests — relevant to the RAM mutex and to unit 2.
- **`outputs.upToDateWhen { false }` + `outputs.cacheIf { false }`.** The demo databases and the survey fixture are not declared inputs of the test task, so Gradle happily reports a cached green for data it never read. Measured: right after reverting an injected regression, `:merged:test` returned **"BUILD SUCCESSFUL in 5s"** having run zero tests. A gate must measure, not remember. Full honest run: ~95 s.
- **`spike/fixtures/` un-gitignored and committed** (3 318 939 B, sha256 `c23cfb5c…`). The BP anchors need the fixture and CI runs on a fresh clone; `spike/ui/` and `spike/out/` stay ignored (`spike/*` + `!spike/fixtures/`).

### 4. Red-proofs (plan 0.2 done-when), both run and both reverted

**Injection A — one bit.** `EnergyModel.java:681`, `v_totalEnergyConsumed_MWh = Math.nextUp(...)` — a single ULP.

```
RunTest > businessparkLoadsRunsAndHitsItsAnchors() FAILED
    AssertionFailedError: BUSINESSPARK consumed anchor (bit-exact)
        ==> expected: <47786.55129723124> but was: <47786.55129723125>
BusinessparkAnchorTest > anchorsAreBitIdenticalAndBalanceCloses() FAILED
    AssertionFailedError: BUSINESSPARK consumed anchor (bit-exact)
        ==> expected: <47786.55129723124> but was: <47786.55129723125>
WoonwijkAnchorTest > anchorsAreBitIdenticalAndBalanceCloses() FAILED
    AssertionFailedError: WOONWIJK consumed anchor (bit-exact)
        ==> expected: <16923.768896245> but was: <16923.768896245005>
11 tests completed, 3 failed — BUILD FAILED in 1m 24s
```

**Injection B — imbalance.** `EnergyModel.java:684`, `v_totalEnergyExport_MWh = … + 1e-8`.

```
RunTest > businessparkLoadsRunsAndHitsItsAnchors() FAILED
    AssertionFailedError: balance closure -1.007e-08 MWh exceeds tolerance 1e-09
BusinessparkAnchorTest > anchorsAreBitIdenticalAndBalanceCloses() FAILED
    AssertionFailedError: BUSINESSPARK balance closure -1.0070e-08 MWh exceeds tolerance 1e-09 MWh
        (import 33259.622299 + produced 37983.879498 − export 23456.804699 − consumed 47786.551297 − Δstored 0.145800)
WoonwijkAnchorTest > anchorsAreBitIdenticalAndBalanceCloses() FAILED
    AssertionFailedError: WOONWIJK balance closure -9.9826e-09 MWh exceeds tolerance 1e-09 MWh
        (import 12532.209420 + produced 4797.024692 − export 393.720025 − consumed 16923.768896 − Δstored 11.745190)
11 tests completed, 3 failed — BUILD FAILED in 1m 31s
```

Note the anchors stayed green under injection B (consumed still 47786.551297 / 16923.768896): the balance sentinel catches what the anchors cannot see, which is the point of having both.

Both injections reverted; `git status` on `energy/lux/model/` clean; the green run above is *after* the reverts with caching disabled.

### 5. Two claims the gate now settles by measurement

- BUSINESSPARK `"Huidige situatie"` really is an **idempotent no-op**: the raw loader path (`RunTest`) and the scenario path (`BusinessparkAnchorTest`) both land on 47786.55129723124 / 37983.879497671085, bit for bit.
- The balance headroom quoted in the plan is confirmed on the nose: **−7.276e-11 MWh** worst case against a 1e-9 tolerance, 13.7×.

---

## Unit 2 — `--anchors-only` on ParityHarness (plan 0.2 tail)

**Result: green, anchors bit-identical with and without the flag on both projects. The flag buys memory, not time — the plan's "~20 s" expectation does not survive measurement.**

Usage: the flag may sit anywhere among the arguments.

```
java -Xmx3g -cp <cp> energy.lux.parity.ParityHarness <db> - <project> <outDir> "Huidige situatie" --anchors-only
```

### Measured, 2026-07-25, JDK 25, one run each

| run | wall clock | heap | artifact written |
|---|---|---|---|
| BUSINESSPARK full | 15.1 s | — | 158 280 629 B |
| BUSINESSPARK `--anchors-only` | 13.4 s | fits `-Xmx3g`, 0.52 GB in use | none |
| WOONWIJK full | 46.3 s | **6 GB; OOM at 4 GB** (`ParityHarness.java:516`, after 48.4 s) | 524 356 944 B |
| WOONWIJK `--anchors-only` | 41.6 s | fits `-Xmx2g`, 1.84 GB in use (even `-Xmx1500m` passes, 50.3 s — GC-bound) | none |

Anchors, all four runs, bit-identical: BP 47786.55129723124 / 37983.879497671085 · WW 16923.768896245 / 4797.0246915259695. The full-run values were read back out of the written parity document, not off the console, so the flag is verified against the artifact it skips.

### What this does and does not change

- **Time: 61.4 s → 55.0 s for both projects, about 10 %.** The plan predicted ~20 s. That was wrong: the cost is the model build plus the simulated year, not the document. Anyone planning around a 20-second gate should replan around ~55 s.
- **Memory: 6 GB → 2 GB.** This is the real win and it is the one the plan actually needs — the RAM mutex was 6 GB × sessions against 18.7 GB free, so 2 concurrent anchor-gated sessions. At a 2 GB floor that is 4+, as intended.
- **No `spike/` output.** The flag writes nothing, so a gate run no longer touches the ignored artifact tree.
- Passing a golden master together with `--anchors-only` prints a warning that the diff is skipped, rather than silently reporting a pass that diffed nothing.

Nothing outside `energy.lux.parity.ParityHarness` changed; `energy.lux.model` untouched. `:merged:test` green after the change (11 tests, 1 min 24 s).

---

## Unit 3 — comment verifier, two modes (plan 0.6)

**Result: green. Provenance batch reproduces the plan's expected split exactly — 119 identical / 18 qualifier-rule-only / 1 declared difference. Both modes red-check from a built-in self-test.**

Tool: `C:\dev\lux2\tools\comment_verifier.py` (Python 3, standard library only, no dependencies).

### Gate mode — the merge invariant

```
python tools/comment_verifier.py gate <before.java> <after.java>
```

Strips comments with a real Java lexer, tokenizes, requires the token streams to be identical. No whitelist, no declared rules. Comment stripping is lexical, not textual: `//` and `/*` inside a string literal, a character literal or a triple-quoted text block stay part of the code, and an escaped quote does not end a string. This is the only mode that covers the 26 agent classes that cannot be compared to `_alp` by construction.

### Provenance mode — for sourcing comment text

```
python tools/comment_verifier.py provenance <_alp original> <lux2 file>
python tools/comment_verifier.py provenance --batch [--known-different Class.X.java] <alp dir> <lux2 dir>
```

Same comparison plus two relaxations, both declared and both reported rather than silently applied:
1. `package` and `import` statements dropped from **both** sides;
2. the `zero_engine.`-qualifier rule — the original may write `zero_engine.Foo` where lux2 writes `Foo`.

A pair that needed the qualifier rule is reported as `QUALIFIER_ONLY`, never as "identical".

### Batch acceptance run — measured

```
python tools/comment_verifier.py provenance --batch --known-different Class.J_AVGC_data.java \
    C:/dev/lux-refactor/zero_engine-main/zero_engine-main/_alp/Classes \
    backend/merged/src/main/java/energy/lux/model

pairs compared      : 138   (of 151 Class.*.java, 13 without a lux2 twin)
identical           : 119
qualifier-rule only : 18
really different    : 0
declared different  : 1   (--known-different: Class.J_AVGC_data.java)
```

That is the plan's expected split, on the nose: **119 / 18 / 1**. The 18 qualifier-rule files each need it exactly once: `J_ActivityTrackerCooking`, `J_ConnectionContract`, `J_DeliveryContract`, `J_EAAirco`, `J_EABuilding`, `J_EAChargingSession`, `J_EAConversion`, `J_EAConversionElectrolyser`, `J_EAConversionGasBurner`, `J_EAConversionGasCHP`, `J_EAConversionHeatDeliverySet`, `J_EAConversionHeatPump`, `J_EAConversionHydrogenBurner`, `J_EAProduction`, `J_EAStorageGas`, `J_EAStorageHeat`, `J_TaxContract`, `J_TransportContract`.

The one real difference, printed in full even though it is allow-listed:

```
Class.J_AVGC_data.java
  token 162: original 'p_avgRatioRoofPotentialPV' vs lux2 'p_avgFullLoadHoursPV_hr'
    (context original: p_avgAnnualProductionPV_kWhpWp ; public double p_avgRatioRoofPotentialPV ; public double
     | lux2:           p_avgAnnualProductionPV_kWhpWp ; public double p_avgFullLoadHoursPV_hr    ; public double)
```

— the two reconstructed fields the plan already names. An allow-list here excuses a difference from the exit code; it never hides it. Naming a file that turns out not to differ produces a complaint, so the list cannot rot silently.

### Red-check, both modes, repeatable

`python tools/comment_verifier.py --self-test` — 7 cases, 0 failures:

```
ok   gate: comments-only edit                      expected IDENTICAL       got IDENTICAL
ok   gate: one changed token (double->float)       expected DIFFERENT       got DIFFERENT
ok   gate: one changed literal (0.25->0.26)        expected DIFFERENT       got DIFFERENT
ok   gate: // inside a string literal is code      expected DIFFERENT       got DIFFERENT
ok   provenance: package/import differ only        expected IDENTICAL       got IDENTICAL
ok   provenance: zero_engine. qualifier rule       expected QUALIFIER_ONLY  got QUALIFIER_ONLY
ok   provenance: one changed token                 expected DIFFERENT       got DIFFERENT
```

Also checked by hand against real files: `Class.J_EAProfile.java` vs its lux2 twin passes provenance; the same twin with one `double` changed to `float` fails both modes (`token 99` / `token 13`); the same twin with two comments added and one removed passes gate.

---

## Unit 4 — anchor CI job (plan 0.3b)

`.github/workflows/ci.yml` splits into two jobs that run in parallel on every PR and on pushes to `main`:

| job | name shown on the PR | what it runs |
|---|---|---|
| `build` | compile + fast tests | `:merged:compileJava :merged:compileTestJava` + the dataset-free tests (`energy.lux.spike.*`, `energy.lux.catalog.*`) — 7 tests, feedback in about a minute |
| `anchors` | anchors (BUSINESSPARK + WOONWIJK, bit-exact + balance) | the **whole** `:merged:test` suite |

The anchors job deliberately runs the full suite rather than a filtered subset: two complementary filters would leave a gap a newly added test class could fall through. It first echoes what the anchors are pinned to and the fixture's sha256, so the log says what it is measuring against before it measures, and it uploads the HTML/XML test report as an artifact when it goes red.

No goldens are needed — the harness self-diffs, and the fixture (`spike/fixtures/`, committed in unit 1) plus the two demo databases are all in the repo, so a fresh clone is enough.

**Anchors already reproduced on `ubuntu-latest` / JDK 25 in unit 1's own CI run** — bit-identical to the Windows numbers, which is a stronger result than the plan asked for:

```
=== ANCHORS BUSINESSPARK (Huidige situatie) — 19.5 s ===
gridConnections = 225   energyAssets = 1491
consumed_MWh    = 47786.55129723124
produced_MWh    = 37983.879497671085
balance closure = -7.2760e-11 MWh (tol 1e-09)
=== ANCHORS WOONWIJK (Huidige situatie) — 83.3 s ===
gridConnections = 719   energyAssets = 4429
consumed_MWh    = 16923.768896245
produced_MWh    = 4797.0246915259695
balance closure = 1.4552e-11 MWh (tol 1e-09)
```

CI wall clock for the old single job: 3 m 41 s – 3 m 52 s across three runs (PRs 15, 16, 18).

### CI red-proof (plan 0.3b done-when), observed and closed unmerged

Throwaway PR **[#21](https://github.com/Zenmo/lux2/pull/21)** (branch `redproof/anchor-ci-1ulp-do-not-merge`, based on the unit-4 branch so it exercised the new two-job workflow) carried one change: `Math.nextUp` on `v_totalEnergyConsumed_MWh`. Result on GitHub Actions:

| job | verdict | wall clock |
|---|---|---|
| `compile + fast tests` | **pass** | 1 m 34 s |
| `anchors (BUSINESSPARK + WOONWIJK, bit-exact + balance)` | **fail** | 3 m 38 s |

```
RunTest > businessparkLoadsRunsAndHitsItsAnchors() FAILED
    AssertionFailedError: BUSINESSPARK consumed anchor (bit-exact)
        ==> expected: <47786.55129723124> but was: <47786.55129723125>
BusinessparkAnchorTest > anchorsAreBitIdenticalAndBalanceCloses() FAILED
    AssertionFailedError: BUSINESSPARK consumed anchor (bit-exact)
        ==> expected: <47786.55129723124> but was: <47786.55129723125>
WoonwijkAnchorTest > anchorsAreBitIdenticalAndBalanceCloses() FAILED
    AssertionFailedError: WOONWIJK consumed anchor (bit-exact)
        ==> expected: <16923.768896245> but was: <16923.768896245005>
11 tests completed, 3 failed — BUILD FAILED in 3m 21s
```

Note the asymmetry: the fast job passed on code carrying a physics regression. That is precisely what the anchors job is for, and why the fast job must never be mistaken for the gate.

PR #21 closed unmerged, branch deleted locally and on origin.

The green side of the same workflow, on PR [#20](https://github.com/Zenmo/lux2/pull/20): `compile + fast tests` 1 m 45 s, `anchors` 4 m 37 s, both green.
