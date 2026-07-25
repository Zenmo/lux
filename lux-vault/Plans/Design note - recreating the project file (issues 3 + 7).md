# Design note — recreating the project file (issues #3 + #7)

*A Monday conversation piece for Erik and Ate — not an implementation, and nothing here is decided. Issues: [#3](https://github.com/Zenmo/lux2/issues/3) Excel import · [#7](https://github.com/Zenmo/lux2/issues/7) project template (depends on [#1](https://github.com/Zenmo/lux2/issues/1), Erik's design). Index: [[Plans]].*

*Written 25 July 2026 by reading the code, both demo datasets, and the Zenmo GitHub org. Every count in this note was measured on this machine or read from the GitHub API; the few things that are inference are marked **unverified**. No code was written or changed for it.*

## The question in one paragraph

LUX v2 can **load** a project, but it cannot **create** one. Every model run in this repo starts from a `db.script` — an HSQLDB dump that AnyLogic produced by importing a stack of Excel workbooks. Nobody on the team can make a new one without AnyLogic, which is the exact dependency v2 exists to shed. Issue #3 is one half of the answer: read the Excel workbooks directly and skip the database. Issue #7 is the other half: define what a *new* project consists of, so that "start a model of a new area" is a repo you clone rather than a `.alp` you copy. The two are separable — #3 can land on its own and immediately unblocks editing an existing project's inputs — but only together do they add up to "recreating the project file".

## How a project is created today (measured)

**It isn't.** A project is *loaded*, and the loadable artifact can only be produced by AnyLogic.

The chain, from HTTP request to running model:

```
GET /catalog?dataset=businesspark
  → CatalogServer.resolve("businesspark")            hardcoded switch, 2 cases
      → DatasetSpec( <repo>/backend/merged/data/Demo_Bedrijventerrein-main/
                     Demo_Bedrijventerrein-main/database/db ,
                     ProjectConfig.businesspark(), "Bedrijventerrein" )
  → new HeadlessLoader(dbPath, config).loadAndBuild()
      → new ZeroDatabase(dbPath, project)            JDBC: jdbc:hsqldb:file:…;readonly=true
      → db.readDatabase()                            14 SELECTs → 14 c_*_data lists
      → setEngineProfiles() / createGridNodes() / createSolarParks() / …
      → energyModel.f_initializeEngine()
  → em.f_runRapidSimulation()
```

Measured facts about that path:

| | |
|---|---|
| Datasets reachable | **2**, hardcoded in `CatalogServer.resolve` (`businesspark`, `woonwijk`); `GET /datasets` returns the same two, also hardcoded |
| Loader entry | `energy.lux.loader.HeadlessLoader`, constructor takes a **db base path string** and a `ProjectConfig` |
| The only reader | `energy.lux.loader.ZeroDatabase` (389 lines) — the single class that touches the data source |
| Source format | HSQLDB 2.7.1 `db.script`, opened read-only over JDBC (issue #3 calls it "H2"; the file says HSQL — same idea, different engine) |
| BP `db.script` | 5 337 298 bytes · 18 tables (7 of them AnyLogic's own `AL_*` metadata) |
| WW `db.script` | 34 013 331 bytes · 19 tables |
| Rows read, BP | PROFILES 8 760 · BUILDINGS 771 · CABLES 125 · GRIDNODES 38 · CHARGERPROFILES 1 297 · WINDFARMS 4 · SOLARFARMS 2 · NEIGHBOURHOODS 2 · BATTERIES 1 · ELECTROLYSERS 1 · CHARGINGSTATIONS 1 |
| Rows read, WW | PROFILES 8 760 · CUSTOM_PROFILES 35 040 · BUILDINGS 711 · CABLES 177 · CHARGINGSTATIONS 20 · GRIDNODES 7 · BATTERIES 3 · NEIGHBOURHOODS 2 · WINDFARMS 1 (DHW_PROFILES 35 040 and the two PBL tables exist but are **deliberately not read** — their loaders are excluded/commented out in the `.alp`) |

Three inputs come from outside `db.script`:

1. **`data_Generic\*.csv`** — three CSVs resolved *relative to the db path* (`HeadlessLoader.java:198`: `Path.of(dbBasePath).getParent().getParent().resolve("data_Generic")`). Present locally: `AlbatrossProcessedVehicleTrips.csv`, `inputTruckTripPatterns.csv`, `inputECookerPatterns.csv`. If absent, the loader degrades gracefully rather than failing.
2. **The survey fixture** — `C:\dev\lux2\spike\fixtures\survey_fixture_businesspark.json` (3 318 939 bytes), read by `SurveyProvider`. Absent → 0 surveys → the ZORM branch no-ops silently.
3. **Hardcoded project constants** — `ProjectConfig.businesspark()` / `.woonwijk()` and `Project_data` / `User` defaults, transcribed by hand from the two `.alp` files (grid operator, start year, timestep, run window, summer/winter week, the residential flag, and the company-electricity pool).

**The load-bearing detail for both issues:** the Excel workbooks that produced these databases are *already in this repo*. `C:\dev\lux2\backend\merged\data\Demo_Bedrijventerrein-main\Demo_Bedrijventerrein-main\data_Demo_Bedrijventerrein\` holds 9 workbooks (`Buildings_…xlsx` 117 973 bytes, `Cables_`, `GridNodes_`, `Neighbourhoods_`, `Solarfarms_`, `Windfarms_`, `Batteries_`, `Chargingstations_`, `Electrolysers_`), plus an `OUD\` (old) copy and an `extra data\demo_lussen.xlsx`. Woonwijk has 8, including `CustomProfiles_Demo_Woonwijk.xlsx` (441 793 bytes). They are dead weight right now — nothing in the Java reads them. AnyLogic imported them into `db.script` once, in July 2026, and the dump has been the source of truth since.

Two sentences, for anyone who wants only that: **a LUX v2 project is not created — it is loaded from an HSQLDB `db.script` that only AnyLogic can produce, addressed by a hardcoded dataset id and paired with project constants transcribed by hand from the `.alp`. The Excel workbooks that AnyLogic imported to make that dump are committed alongside it and are currently read by nothing.**

## What #3 asks for — the Excel path

> "A big part of the source data is now read from a H2 SQL script. We do not have a way to create such a script without AnyLogic. It makes sense to read this directly from the Excel files. […] This will be slower than it is now. A future task is to implement a similar but more generic cache."

Erik's example is `ExcelProfileReader.java` in `Zenmo/lux-esdl` (`core/src/main/java/energy/lux/esdl/core/`, 147 lines). It is reachable and readable — I read it via the GitHub API; a working copy sits at `C:\Users\auke\AppData\Local\Temp\claude\C--dev-lux2\17542817-e1f4-48a7-82fe-af5e8f02c778\scratchpad\ExcelProfileReader.java`. It is deliberately small: Apache POI `XSSFWorkbook`, one sheet, header row 0, find a column by its header string, read it down to the first blank cell, throw if a cell is non-numeric, and two length assertions (`readHourlyYearColumn` → 8 760, `readQuarterHourlyYearColumn` → 35 040). Its one factory, `loadDefaultProfiles2025()`, builds a `DefaultProfiles_data` out of `data_Generic/db_profiles.xlsx`, sheet `profiles_2025`, twelve named columns.

**There is no Excel dependency in this repo today.** Grep over every `*.gradle.kts` / `*.gradle` / `*.toml` / `*.properties` under `C:\dev\lux2\backend\`: 0 hits for `poi`, `excel`, `xlsx`. `backend\merged\build.gradle.kts` declares four dependencies (`:anylogicstub`, the vallum jar, commons-lang3, jackson-databind) plus JUnit. Adding POI is a new third-party dependency on the engine module — worth naming out loud, not because it is heavy but because #1 is about *shrinking* what `merged` contains, not adding to it.

### Shape of the input

The mapping is close to trivial, which is the good news. Measured by unzipping the workbooks and reading `xl/workbook.xml` + `xl/sharedStrings.xml`:

- **one workbook per table, one sheet per workbook**;
- **sheet name = table name, lowercased** (`GridNodes_Demo_Bedrijventerrein.xlsx` → sheet `gridnodes` → table `GRIDNODES`);
- **row 0 = header, header text = column name, lowercased** (`gridnode_id`, `fid`, `status`, `type`, `description`, `parent_node_id`, `is_capacity_available`, `capacity_kw`, `latitude`, `longitude`, `subscope`, `service_area_polygon` — exactly the `GRIDNODES` columns `ZeroDatabase.setGridNode_data` selects);
- headers are **not in a fixed order** and workbooks carry **extra columns the loader ignores** (`Neighbourhoods` has `REGION`, `ANTI_LAYER`, `Anti_laag`, energy totals; `Buildings` has 36 headers where BUSINESSPARK reads ~20).

So a faithful reader needs header-name lookup (which `ExcelProfileReader.findColumnIndex` already does), tolerance for unknown columns, and nullable typing — the current `ZeroDatabase` distinguishes `Double`/`double` and `Integer`/`int` carefully because AnyLogic's DTOs did, and a blank Excel cell must land as `null`, not `0.0`.

Two things do **not** map cleanly, and they are the interesting part of the conversation:

1. **Row order is physics.** `ZeroDatabase` reads every table with no `ORDER BY` and relies on HSQLDB returning PK = insertion = file order, because creation order *is* execution order (`c_gridConnections` order drives the balance loop; the strategy note records a measured case where reordering 8 chargers moved production 4 835 → 3 539 MWh). Excel row order is the natural substitute, and it is *probably* the same order AnyLogic inserted in — but that is **unverified** and is exactly the kind of thing to check by measurement, not by argument.
2. **Profile resolution differs.** `PROFILES` in `db.script` is **8 760 rows (hourly)**, and `ProfileUpsampler` upsamples it to the 0.25 h grid with a bit-exact reimplementation of AnyLogic's `TableFunction(INTERPOLATION_LINEAR, OUTOFRANGE_REPEAT)` — including a year-boundary wrap for the final three samples that a naïve clamp would get wrong. Erik's `loadDefaultProfiles2025()` reads **quarter-hourly, 35 040 rows**. Both cannot be the same numbers. Reading the generic profiles natively at 35 040 would bypass the upsampler entirely and *change the model output*. That is a legitimate improvement, but it is a behaviour change, and iron rule 1 in [[Strategy - LUX v2]] says behaviour changes are Erik's and Ate's to decide, never a side effect of a refactor.

Also worth knowing: the local `data_Generic` checkout has **only the 3 CSVs**. Upstream `Zenmo/data_Generic` has considerably more — `db_profiles.xlsx` (30 276 514 bytes), `ChargerProfile_data.xlsx`, `DHWProfiles_data.xlsx`, `Laadprofielen_standaard.xlsx`, `data_households_PBL_2023.xlsx`, `WeatherAndEPEX-data\`, `Sources\`, and `data_ProjectTemplate\`. So the generic-profile Excel source exists; it just was never fetched here.

### Where it plugs in

**`ZeroDatabase` is the whole seam.** It is the only class that touches a data source, it exposes nothing but the 14 `c_*_data` lists plus `defaultProfiles_data`, and — this matters for Monday — **[PR #39](https://github.com/Zenmo/lux2/pull/39) does not touch it.** #39 splits `HeadlessLoader` 3 721 → 876 lines across 7 new classes (`SetAVGCData`, `CreateChargingStations`, `CreateCompanies`, `CreateSurveyCompanies`, `HeatingSurveyCompany`, `CreateHouses`, `AddHeatAssets`); all 8 files it changes are on the *build* side. The *read* side stays exactly where it was. **#39 is Ate's to review, rename and merge, and is unmerged as this is written** — but whichever way he takes it, the Excel work lands beside it, not on top of it, so the two do not collide.

The smallest shape that respects that:

```java
// energy.lux.loader — sketch only, nothing like this exists
interface DatasetSource extends AutoCloseable {
    void readDatabase();
    DefaultProfiles_data defaultProfiles();
    List<GridNode_data> gridNodes();
    List<Building_data> companyBuildings();
    // … the 14 collections ZeroDatabase already exposes as fields
}

final class ZeroDatabase  implements DatasetSource { /* today's JDBC reader, unchanged */ }
final class ExcelDataset   implements DatasetSource { /* new: POI over data_<Project>\*.xlsx */ }
```

`HeadlessLoader` would take a `DatasetSource` instead of a `String dbBasePath`; `CatalogServer.resolve` decides which one a dataset id gets. Today's constructors can stay as thin wrappers so nothing else in the repo moves.

The property that makes this safe to attempt: **the two readers can be run against the same dataset and compared.** Businesspark has both a `db.script` and its source workbooks committed. A test that builds `c_*_data` from each and asserts list-for-list, field-for-field equality is a *stronger* gate than the four bit-exact anchors, because it isolates the read from everything downstream. If that test is green, the Excel path is provably a drop-in; if it is red, it tells you exactly which column or which row order disagrees. **Unverified** that it would come out green — that is the experiment, not a prediction.

Where a cache would go, if wanted: `ExcelDataset` writes the parsed collections to a binary/JSON blob keyed on the workbook mtimes+sizes, and reads it back when nothing changed. Deliberately *behind* the interface, so it can be added later and never affects the loader. Erik's "future task" framing suggests he already sees it this way.

An honest counterweight: **this is not free speed.** POI parsing 771 building rows is fine, but `comp_elec_profielen_database.xlsx` is 42 096 872 bytes and `db_profiles.xlsx` is 30 276 514 — `XSSFWorkbook` loads a whole workbook into memory, and the test JVM already runs at a measured 6 GB floor. Streaming (`SXSSF`/`XSSFReader`) or reading profiles from something other than Excel may turn out to be necessary. Also unverified.

### Open questions for Erik (#3)

1. **Do the generic profiles come from Excel too, or only the project tables?** Splitting them is the low-risk cut: project tables (buildings, gridnodes, cables, assets) are what a *new* project needs; the generic profiles are shared across all projects and could keep coming from a database, a CSV, or a checked-in binary. Doing only the project tables avoids the 8 760-vs-35 040 behaviour change entirely.
2. **Hourly or quarter-hourly reference profiles?** If Excel becomes the profile source at 35 040, `ProfileUpsampler` stops being used for them and the numbers move. Is that an improvement you want, or a change to avoid?
3. **New dependency in `merged`, or a new module?** #1 wants `merged` split. Should POI arrive in today's `merged`, or wait for the loader to be its own Gradle module so the engine never sees Apache POI on its classpath?
4. **Is Excel the destination, or a stepping stone?** `OL_SurveyType` already has an `EXCEL` member (unused by both demos), and the `.alp` had a `reloadDatabase` switch that re-imported Excel into the DB. If the long-term answer is Postgres, GeoPackage or ESDL, #3 is a bridge and should be built as cheaply as the interface above allows.

## What #7 asks for — the project template

> "Create a separate repo which uses the lux v2 frontend and backend as libraries and enables customization of (initially) the loader and the frontend. This template is the starting point when you want to create a simulation model of a new area."

### What "blank project" would mean

There is already an answer to this question — for AnyLogic. `Zenmo/LUX_ProjectTemplate` is a GitHub **template repository**: you press "use this template", then run `Run-Rename.bat` → `Rename-ProjectTemplate.ps1 -ProjectName "MyProject"`, which case-sensitively replaces `ProjectTemplate`/`projecttemplate` in every filename and file except `data_Generic`. Its contents: `LUX_ProjectTemplate.alpx`, `_alp\` (Agents, Classes, Experiments.xml, ModelResources.xml), `data_ProjectTemplate\`, `data_Generic` (submodule), `database\` (a pre-seeded `db.script`, 2 993 317 bytes), `cache\`, `Export_ModelData.xlsx`, a logo, and a log4j jar.

And the shape it produces is uniform across the org. `Zenmo/Demo_Bedrijventerrein`, `Zenmo/Bijsterhuizen`, `Zenmo/Demo_Woonwijk` — and, by their names, ~20 more area repos (Hengstdal, Kronenberg, Borchwerf, Zandweerd, Hessenpoort, Selwerd, Nispen, Flevowijk, …) — all have the same six things at the root: `.gitmodules` → `data_Generic`, one `LUX_<Name>.alp`, one `data_<Name>\`, `database\`, `cache\`, and `Export_ModelData.xlsx`. That is not a proposal; that is the team's existing convention, and it is worth taking seriously as the thing #7 should reproduce rather than replace.

The blank input workbooks already exist too: `Zenmo/data_Generic/data_ProjectTemplate\` holds **11 empty-but-headered workbooks** — `Buildings_`, `GridNodes_`, `Cables_`, `Neighbourhoods_`, `Solarfarms_`, `Windfarms_`, `Batteries_`, `Chargingstations_`, `Electrolysers_`, plus **`Parcels_` and `ParkingSpaces_`** (two tables the v2 loader does not read at all today). `Buildings_ProjectTemplate.xlsx` carries 36 headers, `GridNodes_` carries 12, `Neighbourhoods_` 20. **That is very close to a ready-made specification of "what a blank LUX project contains" — and it is Excel, which is why #3 and #7 are the same conversation.**

So the v2 translation, sketched:

```
MyNewArea\                       (GitHub template repo, "use this template")
├── project.toml / .json         ← what ProjectConfig.businesspark() hardcodes today:
│                                  name, grid operator, start year, timestep,
│                                  run window, summer/winter week, residential flag,
│                                  the company totals now in Project_data
├── data_MyNewArea\              ← the 11 template workbooks, renamed, filled in
├── data_Generic                 ← submodule, or a versioned dependency
├── src\                         ← optional per-project Java/Kotlin: the loader hooks
│                                  that are today `if (project.residential())` branches
└── build.gradle.kts             ← depends on published lux2 artifacts
```

Two properties of that sketch are worth arguing about on Monday rather than assuming:

- **`project.toml` is the real content of "the project file".** The building-split rule alone (`purpose != woonfunctie && area > 150` for BP; a three-way split with no area threshold for WW) lives in Java today as a `residential()` switch, and there are roughly 8 such switches plus ~50 scenario literals across 17 files (count from [[Strategy - LUX v2]], not re-measured here). Some of those become config; some stay code. Which is which *is* the design.
- **"as libraries" implies published artifacts.** `backend\settings.gradle.kts` publishes nothing today — `:merged`, `:shared` and `:anylogicstub` have no `maven-publish`, no group coordinates worth depending on (`version = "unspecified"`), and `:merged` still bundles a local jar (`libs/vallum-main-863-c779e37-all.jar`) and the demo data. A template repo cannot depend on any of that until it is packaged.

### Its dependency on #1

**#7 cannot be designed ahead of #1, and this note does not try.** Erik's #1 says `merged` currently holds six different things — engine, loader, webserver, project bootstrap, project data, generic data — that the first three "should probably be separate Gradle modules but at least separate Java packages", that Neighborhood Demo and Business Park Demo "should each have their own Gradle module with their own data and code", and it ends on an open question he asked himself: *do we want to package the Generic data with the Loader?*

Every one of those is a precondition for #7:

| #1 decision | What #7 inherits from it |
|---|---|
| Which modules exist | What the template's `build.gradle.kts` can depend on |
| Whether demos become their own modules | Whether a project is a *module in this repo* or a *separate repo* — #7 says separate repo, #1 sketches modules; these are not obviously the same answer |
| Generic data packaged with the loader, or not | Whether a new project needs the `data_Generic` submodule at all |
| Java package boundaries | Which loader hooks a project is allowed to override |

**These are Erik's calls.** What is ours to propose is narrower and, unless the team says otherwise, should stay narrow: the mechanical parts that hold under any of his answers — the `DatasetSource` seam, the config-file inventory (a straight extraction of what `ProjectConfig` and `Project_data` hardcode), a `residential()`-switch census so the config-vs-code line can be drawn on evidence, and the round-trip test between the two readers.

### Open questions for Erik (#7)

1. **Separate repo or Gradle module?** #7 says "a separate repo"; #1 says the demos "should each have their own Gradle module". Both can be true (module here, template there) but they are different starting points and pick different first steps.
2. **What does a project customise — config, or code?** If the answer is "config only", the building-split rules and the ~8 `residential()` switches must become data, which is real engine work. If "code too", the template needs published artifacts and stable extension points, which is real packaging work. Probably some of each, and the line is the design.
3. **Does the AnyLogic template's shape carry over as-is?** `LUX_ProjectTemplate` + `data_ProjectTemplate\` + the rename script already encode a team convention across ~25 area repos, including the two tables (`Parcels`, `ParkingSpaces`) that v2 does not read. Reuse the convention, or take the break as the moment to change it?
4. **`data_Generic`: submodule, or a versioned artifact?** #1 asks this and notes the AnyLogic-era reason for the current answer no longer applies. A published `data_Generic` version would make a project reproducible in a way a floating submodule pointer does not — at the cost of a release process for a 30 MB+ data set.

## One sketch, end to end

What "create a new project" would look like if both issues land, with the seams named. **Nothing in this walkthrough exists yet.**

1. **Clone the template.** GitHub → "use this template" on the v2 successor to `Zenmo/LUX_ProjectTemplate`; run the rename. You now have `MyArea\` with `data_MyArea\` holding the 11 headered-but-empty workbooks and a `project.toml` full of defaults. *Seam: the template repo — #7, blocked on #1.*
2. **Fill the workbooks.** A modeller puts grid nodes, cables, buildings, neighbourhoods and assets into Excel — the tool they already use, with the headers `data_ProjectTemplate\` already defines. *Seam: none. This is the step that works today and is the reason Excel is the right input format regardless of what the code does with it.*
3. **Set `project.toml`.** Name, grid operator, start year, `timeStep_h = 0.25`, run window `0…8760`, summer/winter week, the residential flag, the company totals. *Seam: whatever replaces `ProjectConfig` and `Project_data` — a config format nobody has designed, and the piece most entangled with Erik's #1 call on config-vs-code.*
4. **Load.** `ExcelDataset` walks `data_MyArea\*.xlsx`, matching sheet name → table, header name → field, row order → creation order, and fills the same 14 `c_*_data` collections `ZeroDatabase` fills today. *Seam: `DatasetSource` — **the whole of #3**, and the one piece that can be built and proven on its own, this week, against the businesspark workbooks that are already committed.*
5. **Build.** `HeadlessLoader.loadAndBuild()` runs unchanged — `setEngineProfiles`, `createGridNodes`, then the seven creator classes in the order [PR #39](https://github.com/Zenmo/lux2/pull/39) gives them, then `f_initializeEngine()`. *Seam: none needed. This is the point of routing the change through `DatasetSource`: the build side, which is the parity-critical side, does not learn that Excel exists.*
6. **Run and serve.** `f_runRapidSimulation()`, then `/catalog` · `/values` · `/results` · `/geo` for the frontend. *Seam: `CatalogServer.resolve` — today a hardcoded two-case switch, which has to become "find the project I was pointed at". Small, but nobody has done it.*

The shape of the risk, stated plainly: **steps 4 and 6 are mechanical and testable; step 3 is a design nobody has started; steps 1 and 2 are mostly convention and already half-exist.** The eye-catching part (Excel) is the tractable part. The hard part is deciding what a project *is*.

## What we would need to decide first

Numbered, each with who owns it. None of these is decided.

1. **Whether Excel replaces `db.script` or joins it.** Both readers behind one interface, `db.script` staying default until the round-trip test is green, is the low-risk route — but it means two readers to maintain. — **Erik** (architecture owner), with Ate on the parity implications.
2. **Whether the generic profiles move to Excel, and at what resolution.** 8 760 upsampled vs 35 040 native is a behaviour change; iron rule 1 makes it a human call. — **Erik and Ate together**, per case.
3. **Whether Excel row order is authoritative for creation order.** Needs measuring against `db.script`, not deciding. Cheap to check. — **ours to measure**, theirs to accept.
4. **Where Apache POI lives.** In `merged` now, or only after #1 gives the loader its own module. — **Erik**.
5. **Project = repo or module.** #7 and #1 point different ways. — **Erik**.
6. **The config-vs-code line.** Which of the ~8 `residential()` switches and ~50 scenario literals become `project.toml` and which stay Java. Needs a census first. — **census ours, line theirs (Ate as code owner, Erik as architecture owner)**.
7. **`data_Generic`: submodule or published artifact.** Erik asked this himself in #1. — **Erik**.
8. **Whether `Parcels` and `ParkingSpaces` become real.** The template already has workbooks for them; the v2 loader reads neither. Either the template drops them, or the loader grows two tables. — **Ate** (model knowledge), Erik (scope).
9. **Sequencing.** #3 is buildable now and unblocks editing today's projects. #7 is blocked on #1. Whether to start #3 immediately or wait for #1 so it lands in the right module. — **Erik**.

## Cost, honestly

**All figures below are AT (AI build time) estimates, not measurements.** They assume the working rhythm of 24–25 July (gate = `backend\gradlew.bat :merged:test`, 12 tests, ~95 s, four bit-exact anchors) and no engine behaviour change. HT (review, decisions, sign-off) is not included and is the real constraint on #7. Ranges are wide because the unknowns below are genuine.

| Piece | AT estimate | Confidence |
|---|---|---|
| `DatasetSource` interface + `ZeroDatabase` behind it, no behaviour change | **2–4 h** | Reasonable — mechanical, 14 collections, one call site, existing gate proves it |
| Round-trip test: Excel-vs-`db.script` equality on businesspark, read side only | **3–6 h** | Reasonable — but see unknown (a); if row order or typing disagrees this is where it shows up, and diagnosis is open-ended |
| `ExcelDataset` for the 9–11 project tables (no profiles), businesspark + woonwijk green on anchors | **6–12 h** | Moderate — depends entirely on the round-trip result |
| Generic profiles from Excel (`db_profiles.xlsx`), plus resolution decision | **4–10 h** | Low — behaviour change, needs decisions 2 and the 42 MB/30 MB memory question |
| Charger/custom/DHW/PBL profile tables from Excel | **4–8 h** | Low — some have no committed Excel source in this repo; sources unlocated |
| Caching layer behind the interface | **3–6 h** | Moderate — genuinely optional and deferrable, as Erik says |
| **#3, minimal useful cut** (first three rows: project tables only, `db.script` still default, both readers proven equal) | **11–22 h AT** | |
| **#3, full** (everything above) | **22–46 h AT** | |
| Publishing `:merged`/`:shared` as consumable artifacts | **4–10 h** | Low — depends wholly on #1's module boundaries; the bundled vallum jar and in-module demo data both need resolving |
| `project.toml` format + `ProjectConfig`/`Project_data` read from it | **6–12 h** | Low — this is a design task with an implementation attached, not the reverse |
| Config-vs-code census (the ~8 switches, ~50 literals; a report, not a change) | **2–4 h** | Reasonable — read-only, and worth doing *before* Monday's decisions rather than after |
| Template repo + rename + a project that actually runs from it | **6–14 h** | Very low — the number is meaningless until decisions 5 and 6 are made |
| **#7, after #1 is settled** | **16–36 h AT** | |
| **#7, before #1 is settled** | not estimable | |

**What is unknown, stated as unknowns:**

- **(a)** Whether the committed workbooks still match their `db.script`. They were imported once (`db.properties` timestamp: 9 July 2026) and an `OUD\` folder of superseded copies sits next to them. If the Excel drifted from the dump, the round-trip test fails for a reason that has nothing to do with the reader, and the first job becomes archaeology. **This is the single biggest risk in #3 and it is cheap to settle — it is the first thing to measure.**
- **(b)** Whether Excel row order equals `db.script` insertion order for every table. Unverified. Physics depends on it.
- **(c)** Memory. `XSSFWorkbook` is not streaming; the profile workbooks are 42 MB and 30 MB; the test JVM's measured floor is already 6 GB. Streaming may be required, which changes the reader's shape.
- **(d)** Where `CHARGERPROFILES` (1 297 rows × 79 columns, read column-wise), `DHW_PROFILES` and the two `PBL_*` tables come from in Excel. `Zenmo/data_Generic` has `ChargerProfile_data.xlsx`, `DHWProfiles_data.xlsx` and `data_households_PBL_2023.xlsx`, which are plausibly them, but the column mapping is **unverified** and the local `data_Generic` checkout does not contain any of them.
- **(e)** Whether #39 merges as-is. It is Ate's call. If he reshapes the loader package, the `DatasetSource` sketch above is unaffected (it touches `ZeroDatabase`, which #39 does not), but any estimate that assumes the seven creator classes exist by name should be re-read after his merge.
- **(f)** The whole of #7's cost, until #1 is answered. Estimating it now would be a number pretending to be a plan.

---

*Nothing above is a recommendation to build. It is the state of the code, the state of the team's existing conventions, and the questions those two raise. The answers are Erik's and Ate's.*
