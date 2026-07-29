# Evaluation - how much of Erik's API design is built

*Erik's API design document — [issue #2, comment of 26 July 2026](https://github.com/Zenmo/lux2/issues/2#issuecomment-5083099392) — describes the connection between the simulation engine and the web screens: what it should carry, how it should be built, and which jobs it has to be able to do. This note says, point by point, how much of that the code already does, and what it would take to close each gap.*

**Measured on `de2633f`** (branch `ui-remake-part2`), 28 July 2026. Every file path and line number in this note was read from the working tree at that commit. A few numbers — the byte sizes of real responses — were read off the server actually running on `localhost:8080` on that date and are marked as such where they appear. Nothing in this note has been built, changed or started; it is a reading of the code.

## What was read, and how

The design document has fourteen distinct asks once its sections are separated (some sections are one ask, some bundle three). Each was given to its own reader with instructions to read code rather than notes, and to back every claim with a file and a line. Each reading was then handed to a second reader whose only job was to disprove it — in particular to find implementations the first reader had declared absent. Where the second reader disproved something, the second reader wins in the text below. Twenty-eight readings in total, plus three that merged them; **1,338 file reads and searches**, none of them under `.claude\worktrees\` (which holds stale copies of the whole repository and would have doubled every count).

Three of the load-bearing findings were re-checked by hand afterwards and all three held exactly: the engine's single-step method has one occurrence in the repository and it is its own definition; the serialisation library the document asks for really is called from Java today, in `backend/merged/src/main/java/energy/lux/loader/SurveyProvider.java`; and the branch measurement in the work sequence below (533 commits, 436 files, 88,522 changed lines) is reproducible with one `git diff --shortstat`.

**Related notes.** [[Which side decides what the screen looks like]] takes ask 1 below apart from the bottom up: one fixed name per piece of software, where the border between the Java side and the browser side runs, which six kinds of decision cross it, and which side should be making each. [[Contract inventory — the 9 API endpoints]] is the key-by-key description of what those nine calls send today — this note judges that contract against the design document rather than re-describing it. [[What the API inventory revealed]] holds the earlier findings from that inventory. [[Engine requests — what the screens still need from the API]] lists what the screens are still missing. [[Kotlin middleware — Track K research]] is the open research question about a Kotlin layer between engine and screens, which several improvements below depend on.

## Where it stands, in one table

Of the fourteen asks, **none is fully met**: eight are half-built, four are missing entirely, and two do the opposite of what the document asks.

| # | What the document asks for | State | In one line |
|---|---|---|---|
| 1 | The interface must not decide what the screen looks like | **contradicts** | Server sends tabs, Dutch labels, widget names and even a pop-up's column layout. |
| 2 | Layers, each in its own package, only calling downwards | **half-built** | Packages are separate and documented, but the middle layer the document asks for has no class. |
| 3 | Typed objects both ways; no loose text as identifiers | **half-built** | Nothing crosses the wire as a typed object; the browser matches names it typed by hand. |
| 4 | Use kotlinx-serialization (works on server and in browser) | **missing** | Every API byte goes through Jackson; the required library sits on the classpath, unused. |
| 5 | Other projects can add fields and endpoints | **missing** | A second project cannot add a field or an endpoint without editing the shared server. |
| 6 | Live simulation: pause, resume, stream the running model | **missing** | Nothing streams and nothing pauses; the play button moves the sun, not the model. |
| 7 | Rapid run: small trigger, separate results, earlier runs kept | **half-built** | Every settings change hands back the whole 1.0 MB result set; finished runs are not kept. |
| 8 | Settings must not start a recalculation by themselves | **contradicts** | Moving a main-screen slider still starts a full-year recalculation by itself; two screens already wait. |
| 9 | Scenarios: ready-made list, own list, load, save | **half-built** | Ready-made scenarios load and rebuild the model; saved scenarios never leave the browser. |
| 10 | Create an energy hub; add an asset from a template | **half-built** | The hub is deleted the moment the answer is sent; no new park or turbine can be placed. |
| 11 | Export to Excel; static map and network data | **half-built** | No Excel export exists at all; 4.6 MB of map files bypass the interface entirely. |
| 12 | Access levels, real dates, no versioning, proxy authentication | **half-built** | Versioning passes because the server does nothing; access levels absent, time is bare hour numbers. |
| 13 | Automated tests of the middle layer; keep the domain's names | **half-built** | 34 tests, most on the middle layer; the example named in the document is covered only indirectly. |
| 14 | Several engines, compact format, event feed, small pull requests | **half-built** | Two fixed areas shared by every browser; no compact format, no event feed; change sets far too big. |

## The verdict in words

Fourteen points were checked: zero conform, eight are half-built, four are missing entirely, two do the opposite.

The four missing ones are all the document's own technology choices. No typed object crosses the connection in either direction; not one byte of interface traffic uses the serialisation library the document names; every class a second project would need to extend is closed and all nine web addresses are written out as literals inside one method; and the live simulation does not exist — the one engine method that steps time forward is fully written and has exactly zero callers.

The two opposites are the sharpest findings. The server currently decides the screen: which tabs exist, what each control is called in Dutch, which widget draws it, even which column of a pop-up it sits in. And on the main screen, moving a slider still starts a full-year recalculation 220 milliseconds later, with nobody deciding.

The eight half-builts are real working code, not stubs: nine documented packages with written boundaries, 34 backend tests of which 27 drive the middle layer, real map geometry served by the engine, scenario loading that genuinely rebuilds the model, and two screens that already queue changes and wait for a button.

What is missing is almost always the same one thing — a named middle layer handing out typed objects. **That job is smaller than the list suggests**: roughly 7,500 lines already sit exactly where that layer belongs, spread over three packages that already have written boundaries, and only about 268 lines of subject-matter work sit inside the web-server class itself. This is mostly naming and consolidating, not building from scratch. Two of the document's technical prerequisites are also already resolved on the build path: both the serialisation library and the streaming library ship inside a jar the backend already loads, and one Java file already calls the first.

*Opinion, marked as opinion:* the honest summary is that the physics port is faithful and pinned by exact-number tests, and essentially every ask in this document lands on the boundary between that engine and the browser — the part that has not been designed yet. That is a reasonable place for a proof-of-concept to be, and it is exactly what the design document exists to fix.

## Nine things a reader of the document would not expect

1. **Two screens already obey the rule the document is most emphatic about.** Changing a setting must not start a recalculation — the energy-hub pop-up has queued changes behind a confirm button since 25 July, the single-company screen since 27 July. Only the main screen still runs by itself.
2. **78 % of the setup call is help text.** The call for one demo area is 24,650 bytes, of which 19,134 is Dutch help text sent identically to both areas whether the screen uses it or not — and a further 1,067-byte block telling the browser which charts and map buttons to show is read by no file in the browser at all.
3. **The serialisation library the document names as required is already on the backend's classpath**, inside a jar the build already loads, and one Java file already uses it to read a local file. The streaming library the live-simulation section implies is in the same jar. That prerequisite is done; only the compiler setting is missing.
4. **The engine's live-simulation step is fully ported, complete, and has exactly zero callers.** The rolling buffers that would hold live data exist on three entity types and are never filled.
5. **The play button is not connected to a model.** It shows a clock, a date and a simulation step number, and moves the sunlight across the map — over a year that was already finished computing. The source file says so in its own header.
6. **The cable network is loaded and then thrown away.** It is read out of the project database with its geometry (125 and 177 rows) and never used by anything. The grid lines drawn on the map come from a hand-committed file rebuilt in a different repository, so the drawn grid and the simulated grid can disagree with nothing to catch it.
7. **Commits are the right size; pull requests are not.** Individual commits sit comfortably inside the document's 1,000-line guideline, but twelve merged pull requests break it, the largest at roughly 85,000 lines — and the current branch is on track to produce another one of that size.
8. **The browser already does what the document asks, in four other places** — map overlays, connection filters, results charts, hub controls — each keyed off a control name and looking text up in a 1,096-row two-language table. The slider screen is the lone holdout that still prints the server's Dutch, so the shipped language switch does not translate a single slider name.
9. **Nothing anywhere decides who may see what.** The company endpoint hands any caller a connection's street address and owner name, including in the residential demo, and the three access levels the original app had were not ported at all.

---

# The fourteen asks, one by one


## 1. API must not prescribe the UI

**Status: contradicts the design document — the server decides which tab a control sits on, what it is called in Dutch, and which column of a pop-up it goes in, and this is the one dimension where a shipped defect (the language switch does not translate slider names) is already visible to users, so it needs a decision on sequencing rather than more investigation.**

### What the code does today

`GET /catalog` does not return a list of settings; it returns a rendered screen tree. `SliderCatalog.toMap` emits `tabs -> groups -> sliders`, and tab membership, tab order, group order and both Dutch display labels come from a hardcoded nine-row table (`backend/merged/src/main/java/energy/lux/catalog/SliderCatalog.java:72-101`, root assembly at `:610`). Per control, `SliderDef.toMap` (`backend/merged/src/main/java/energy/lux/catalog/SliderDef.java:112-131`) puts 10 keys on the wire unconditionally (`id`, `label`, `group`, `min`, `max`, `step`, `unit`, `kind`, `value`, `presets`) plus up to four conditional ones (`options`, `boundGcId`, `disabled`, `disabledReason`); `SliderCatalog.toMap` adds `infoKey`. Measured against the running server on 2026-07-28, real per-slider key counts are 10, 11 or 12 including `infoKey`. Of those keys, `label`, `group`, `unit`, `kind`, `options` and `disabledReason` are presentation; `id`, `value`, `min`, `max` and `presets` are domain data (`presets` is a scenario-name to value map built at `SliderCatalog.java:151`).

| Measured on 2026-07-28, localhost:8080 | businesspark | woonwijk |
| --- | --- | --- |
| `GET /catalog` total | 24,650 bytes | 30,483 bytes |
| sliders served | 16 | 37 |
| `infoTexts` block (identical on both) | 19,134 bytes (78%) | 19,134 bytes (63%) |
| info paragraphs actually referenced | 8 of 60 | 26 of 60 |
| `settings` block (chart and overlay visibility) | 1,067 bytes | 1,083 bytes |

Thirty-eight slider rows are constructed in code (34 literal `defs.add` sites plus a four-iteration loop at `SliderCatalog.java:389-402`); 37 distinct ids ever reach the wire, one being gated out of both demo datasets.

The `settings` block names `resultsUISelectedChartTypes_Energy/_Economic/_Sustainability` and `activeMapOverlayTypes` (`backend/merged/src/main/java/energy/lux/catalog/ProjectSettings.java:87-90`) — literally "which charts and which map buttons are visible" — and no file under `frontend/src` reads it. The frontend already owns those decisions in `frontend/src/lib/results.ts` (`CHART_SELECTION`) and `frontend/src/lib/overlays.ts`, and `frontend/src/App.svelte:235` calls `loadedOverlays(...)` without the served list.

`/capacity-sharing` tags each of its 8 controls with `column: week|weekend|none` (`backend/merged/src/main/java/energy/lux/catalog/CapacitySharingCatalog.java:59`), which `frontend/src/lib/components/CapacitySharingModal.svelte:38-39` reads verbatim to build its two columns. Seven of those controls also carry a Dutch `sourceLabel`; the eighth, the radio `rb_capacitySharingDeliveryOrFeedin`, carries Dutch `options` instead.

`/company` emits 43 controls in 8 named groups whose `kind` values are raw widget names (16 `slider`, 10 `button`, 10 `checkbox`, 3 `composite`, 2 `radio`, 1 `combo`, 1 `editbox`). Of 9,525 control bytes, 5,619 are the presentation fields `label`, `kind`, `served`, `reason`, `source`. The 8 server group ids and their 8 Dutch labels are consumed by nothing: `frontend/src/lib/components/CompanyPanel.svelte:145-160` defines its own `STACKS` registry keyed by control id with translation keys, renders headings via `t(st.labelKey)` at `:687`, and orders rows by id at `:167`, because one rail stack mixes two server groups. So on `/company` the layout prescription is dead weight; the live prescription is on `/catalog` (`frontend/src/lib/components/ControlPanel.svelte:65, 73, 141, 289`) and on `/capacity-sharing`.

Tab names are already frontend-owned: `ControlPanel.svelte:79-80` maps the three served tab ids to translation keys and falls back to the server's `tabLabel` only in a case that never fires; the English column is filled at `frontend/src/lib/i18n/labels.ts:1289-1291`. Slider labels, group labels and scenario names are not: `frontend/src/lib/components/Slider.svelte:24` prints `def.label` raw, `ControlPanel.svelte:372` prints `page.label` raw, and `:279` maps `catalog.scenarios` to its own label. Scenario names are dataset-dependent — 4 for residential, 5 for non-residential, 7 distinct Dutch names across the two demos (`SliderCatalog.java:558-560`).

Two further endpoints carry Dutch display text: `/datasets` emits `Bedrijventerrein` and `Woonwijk` (`backend/merged/src/main/java/energy/lux/server/CatalogServer.java:826`), and `/results` composes sentences such as "Hoogste invoeding op: " plus a timestamp (`backend/merged/src/main/java/energy/lux/results/RapidRunSerializer.java:715-719`).

The frontend is demonstrably able to own all of this: four id-keyed registries already do it for map overlays, grid-connection filters, results charts and the e-hub controls (`overlays.ts` 329 lines, `filters.ts` 500, `results.ts` 247, `ehub.svelte.ts` 254), all keying into a bilingual string table of 1,096 rows.

### Gaps

- The catalog document is shaped as tabs to groups to sliders rather than a flat set of settings, so the server decides which screen a control appears on and in what order.
- Display text crosses the boundary in Dutch only for 37 slider labels, 9 group labels, 7 scenario names, 43 company control labels, 60 info paragraphs, 2 dataset labels and 4 composed result sentences, none of it passing through the frontend's string table.
- The `kind` field names a widget to draw (`slider`, `checkbox`, `radio`, `button`, `editbox`, `composite`, `combo`) instead of describing what kind of value the setting holds.
- `ProjectSettings` sends an explicit visibility list for charts and map buttons — the exact thing the document rules out — and nothing consumes it, so it is roughly 1,067 bytes of dead prescription per request.
- `/capacity-sharing` sends a layout coordinate (`column`) that the modal reads directly, making the API responsible for a pop-up's column split.
- Rendering hints (`disabled` with `disabledReason`, `served` with `reason`, `boundGcId`, `source`) sit in the same objects as live values, so a client cannot separate the settings model from the presentation hints.
- The `/company` grouping is prescribed and then ignored, so the payload carries layout that no client uses.

### Improvements

1. **Take display text off the wire and into the string table.** Drop `label` from `SliderDef.toMap`, drop `infoKey` and `infoTexts` from the catalog root, delete `InfoTexts.java` (172 lines), and add roughly 37 label rows and 60 info rows to `frontend/src/lib/i18n/labels.ts` with an id-to-key lookup, with `Slider`, `Checkbox` and `Dropdown` calling the translation function; do the same for the 7 `sourceLabel` fields and the radio's Dutch `options` on `/capacity-sharing`, where the modal already prefers its own key. This answers the document's core rule and fixes a live defect — the language switch currently leaves every slider and group name in Dutch — and it takes businesspark's `/catalog` from 24,650 bytes to roughly 5,000. Size: medium.
2. **Flatten `/catalog` from a screen tree to a settings list.** Replace the nesting in `SliderCatalog.toMap` (`:568-612`) with a flat `settings` array of value-bearing objects, and move the nine-row group table into a frontend layout registry next to `filters.ts` and `overlays.ts`; `ControlPanel.svelte:161` already builds a flat map and already owns the paging, so it gains a grouping step rather than losing one. The document puts the API server below the client, and a server that names tabs and orders pages is reaching two layers up. Size: medium.
3. **Replace widget names with a typed value model.** Retire `SliderKind` and the seven literal widget names in the company row builders in favour of a declared value type (fraction, capacity in kW, area in ha, energy in MWh, enumeration with a typed option list, boolean), and switch the client on the value type instead of on `CHECKBOX` or `slider`. The document asks for typed data transfer objects and forbids untyped strings for compile-time-known things; this is also what makes adding a property in a downstream project safe, because a project can add a value type without inventing a widget name. Size: medium.
4. **Delete the chart and overlay visibility lists.** Remove the three `resultsUISelectedChartTypes_*` lists and `activeMapOverlayTypes` from `ProjectSettings.toMap`, keep the four time fields and rename the block to `time`, and drop the unused parameter of `loadedOverlays` (`overlays.ts:146-152`). This is the most literal instance of the API prescribing visible elements, it costs about 1,067 bytes per request, and no frontend file reads it — the smallest and safest change of the set. Size: small.
5. **Remove the modal layout field from `/capacity-sharing`.** Drop `column` and its three constants (`CapacitySharingCatalog.java:49-94`) and let the modal derive its two columns from the existing `EHUB_CONTROLS` registry, keeping the source's real bounds. A column index is layout, not data, and the id-keyed registry is already there. Size: small.

## 2. Layered architecture and packages

**Status: partial — the engine and the web server are separate, documented packages and the downward-only rule holds, but the named service layer does not exist as a class, so the work is to name and consolidate a middle tier that is already there rather than to build one from scratch; no decision is needed to start.**

### What the code does today

Nine packages live under `backend/merged/src/main/java/energy/lux` (app, catalog, loader, model, parity, results, scenario, server, util), 251 Java files in total, 210 of them the engine port in `energy.lux.model`. Six of the nine carry a `package-info.java` stating the package's job and boundaries. Two of the document's five layers have their own package: the engine (`energy.lux.model`) and the API server (`energy.lux.server`, one 890-line class).

There is no type named `Service` anywhere in `backend/merged`, `backend/shared/src` or `backend/anylogicstub`, `backend/merged` holds zero Kotlin files, and its build file applies only the `java` plugin (`backend/merged/build.gradle.kts:2`). What occupies the layer position instead is roughly 7,500 lines in three packages with written boundaries:

| Middle-tier package | Lines | Role stated in its own package documentation |
| --- | --- | --- |
| `energy.lux.catalog` (10 classes) | 4,123 | "The control layer between a generic web frontend and the AnyLogic-derived engine" |
| `energy.lux.scenario` (3 classes) | 1,923 | "The company screen's engine side" |
| `energy.lux.results` (1 class) | 1,467 | Turning a finished run into JSON |

Every mutating handler routes through that tier rather than around it (`CatalogServer.java:756`, `:311`, `:468`, `:368`). Every one of those classes is declared `public final` and none implements an interface.

What is genuinely stranded in the HTTP class is the session and dataset lifecycle (`ModelSession`, `CatalogServer.java:82-106`) plus four blocks of domain work: trip-config decoding (`:335-375`), the capacity-sharing wizard orchestration (`:447-486`), the GIS and region assembly including a project-database read and a point-in-polygon test (`:558-707`), and dataset resolution and loading (`:785-821`). That is 268 lines, about 3.5% of the middle-tier code.

The downward-only rule holds in the direction that matters: nothing in model, catalog, loader, scenario or results imports `energy.lux.server` or `com.sun.net.httpserver`, the only importer of the server package is `energy.lux.app.RunCatalogServer:3`, and no JSON is built in the engine (zero `ObjectMapper` or `writeValueAsString` in the model package). The server does skip the absent middle layer in places: it imports seven engine types directly (`CatalogServer.java:14, 15, 17-21`; line 16 is a loader import; two of the seven are enums, not agents), reads engine fields inside handlers (`:564-569`, `:579`), and opens the project database itself (`:622`). Its own package documentation claims "the only engine method the package calls directly is `f_runRapidSimulation()`" (`backend/merged/src/main/java/energy/lux/server/package-info.java:10`), which the geo and company handlers already break, and nothing in the build noticed.

In the other direction the engine carries a serialization framework: 77 of 210 model files reference Jackson, mostly annotations (44 `@JsonAutoDetect`, 32 `@JsonIdentityInfo`, 21 `@JsonTypeInfo`, 8 `@JsonIgnoreType`), and two model classes hold Jackson types as fields (`ConnectionOwner.java:31`, `EnergyCoop.java:107`). The results package also mutates the model: the coop serializer adds an agent and removes it in a `finally` block (`RapidRunSerializer.java:258`, `:315-322`).

The client layer exists as `frontend/src/lib/api.js`, 135 lines imported by `App.svelte` and three components (`CompanyPanel.svelte:53`, `ResultsPanel.svelte:41`, `ScopePanel.svelte:14`). It is plain JavaScript with JSDoc parameter types on one function and no declared return type anywhere, so no typed boundary reaches the components. The Kotlin Multiplatform module that would host shared types declares a browser target only (`backend/shared/build.gradle.kts:7`), is not on the merged module's classpath, and contains only scaffolding.

There is also a tenth top-level package in the module: `backend/merged/src/main/java/zeroPackage` (6 files of engine physics, no package documentation, imported by 3 model classes, with 8 compiled class files tracked in git alongside the sources).

Three JUnit classes already drive middle-layer actions with no HTTP object involved: `CapacitySharingCatalogTest` (201 lines), `CompanyCatalogTest` (274 lines) and `VehicleSlidersAndTripConfigTest` (223 lines). No test references `SliderCatalog` or `SliderEffects`.

### Gaps

- No class of the document's shape exists: nothing owns an `EnergyModel` and exposes one method per use case, so there is no method a project can override.
- The session and dataset lifecycle lives in the HTTP class, which is why it cannot be driven from a test without starting a server.
- 268 lines of domain work — the capacity-sharing orchestration, trip-config decoding, GIS and region geometry, dataset resolution — are methods of `CatalogServer`.
- The results package mutates the model, so the document's "coop creation" use case lives in the package whose stated job is formatting.
- The innermost layer depends on a serialization library, which the document places at the server and client edge.
- The shared Kotlin module cannot be consumed from the Java backend (no JVM target) and is not imported by the frontend either, despite a workspace entry pointing at its build output.
- Six engine physics files sit outside the `energy.lux` namespace with no documented boundary.
- The layer invariant is stated in documentation and already breached, and nothing in the build enforces it.

### Improvements

1. **Create `energy.lux.service` and move the session out of the HTTP class.** Add an `EnergyModelService` that owns what `ModelSession` owns today plus dataset resolution and loading, with one method per use case — apply values, select scenario, apply company values, apply trip config, create and clear capacity-sharing contracts — each doing exactly what the matching handler body does now, leaving handlers to parse, call and serialize. The document names this as a layer of its own, and it is the only way to test the session lifecycle and the slider path (which has no test at all today, while three other middle-layer actions already do). No engine call changes, so the parity anchors stay the referee. Size: medium.
2. **Move coop creation and the GIS assembly out of the server and the serializer.** Move the model-mutating half of `coopDetailMap` into the new service as a create-aggregate call, leaving the serializer a pure formatter, and move `geoPayload`, `regionObjects` and `buildingPolygons` (about 110 lines, including the database read and the point-in-polygon test) into the service. The document lists coop creation as a use case that creates an agent — that is service work, not formatting — and the API server should not be opening the project database. Size: medium.
3. **Give `backend/shared` a JVM target and put the first data transfer objects in it.** Add a JVM target and a serialization dependency, and declare two or three serializable data classes for the smallest endpoints, starting with `/datasets` and the capacity-sharing contract, returned by the new service and serialized by the server. The module already exists but cannot be seen from the JVM, so this unblocks every later typed-endpoint change while touching almost nothing. Size: small.
4. **Split `energy.lux.catalog` into a domain half and a presentation half.** Keep the verbatim engine mutations where they are and move the group table, info texts, Dutch label constants, `disabled`/`disabledReason` and all the `toMap` methods into their own package. This makes the removable presentation part reviewable in one diff instead of entangled with physics that must stay bug-for-bug faithful. Size: medium.
5. **Enforce the layer boundary with a test instead of a comment.** Add a small architecture test asserting that the server does not import the model, that no middle or engine package imports the server or the HTTP library, and that the results package calls no engine mutator. The server's own documentation claims an invariant the code already breaks; a rule that goes red is what keeps a new service layer from being bypassed the week after it lands. Size: small.

## 3. Strongly typed DTOs, and untyped string identifiers

**Status: partial — nothing crosses the wire as a typed object and the client transport is untyped, but the frontend already has real checked types downstream, so this is unblocked work with no decision pending.**

### What the code does today

There is no request or response data transfer object in the backend. Every endpoint builds its answer as a string-keyed map and hands it to Jackson; across the server, catalog and results packages there are 436 literal put-with-a-string-key calls, 151 of them in `RapidRunSerializer` alone over 87 distinct keys.

| File | put-with-string-key calls |
| --- | --- |
| `RapidRunSerializer.java` | 151 |
| `InfoTexts.java` | 88 |
| `CatalogServer.java` | 62 |
| `CompanyCatalog.java` | 52 |
| `CapacitySharingCatalog.java` | 32 |
| `ProjectSettings.java` | 19 |
| `SliderCatalog.java` | 18 |
| `SliderDef.java` | 14 |

Thirteen responses in `CatalogServer` are not built by Jackson at all but concatenated as JSON strings by hand (lines 179, 192, 228, 236, 274, 281, 322, 443, 464, 490, 492, 714, 879), and one of them splices the caller's own `action` value into a JSON string literal unescaped (`:443`).

On the client, the transport is untyped: `frontend/src/lib/api.js` exports 11 functions, nine of which return a parsed body with no declared type, and `frontend/tsconfig.json:9` sets `checkJs` to false, so `api.js`, `App.svelte` (1697 lines, plain script) and `ControlPanel.svelte` are unchecked. Twenty-two of the 36 Svelte files do use TypeScript, which makes the hole sharper: the two largest payload holders are the unchecked ones.

Downstream the picture is better than the wire suggests. `charts.ts`, `company.ts`, `ehub.svelte.ts` and `filters.ts` declare 42 interfaces and 9 type aliases, roughly 30 of them payload mirrors, and `ResultsPanel.svelte` adds three more. They are hand-maintained copies applied after the value has passed through untyped JavaScript, and they use escape hatches exactly where it matters (`kpis` is a record keyed by string, the grid row carries an index signature, `carrier` and `asset` are bare strings). Several identifier families are genuinely compile-time checked on the client: `export type LabelKey = keyof typeof LABELS` (`frontend/src/lib/i18n/labels.ts:1383`), `FilterId` (`frontend/src/lib/filters.ts:51`), plus `UiMode`, `MapOverlay`, `NetLoadMode`, `BatteryMode`, `TotalsCarrier`, `EHubTab`, `CompanyControlKind` and `ProjectType`.

Compile-time-known identifiers that travel as bare strings include 6 energy carriers, 15 asset types, 22 asset-flow categories, 37 slider ids, 43 company control ids, 8 capacity-sharing control ids, 5 slider kinds, 9 grid-connection class names and 15 chart ids. There are in fact two differently-spelled chart vocabularies: the frontend's 15 registry entries (`frontend/src/lib/results.ts:67-122`) and nine server-side literals in a different spelling (`ProjectSettings.java:55-63`, emitted at `:90`). That file states the choice as policy: emitting literal names "keeps the contract diffable against the source without inventing an enum lux2 would then have to keep in sync."

The drift this predicts has already happened and is measurable: the engine declares 22 asset-flow categories, `charts.ts:991-1016` labels 19, and the three unlabelled ones fall back to the raw enum name on screen.

The grid-connection discriminator on the wire is the Java class simple name (`RapidRunSerializer.java:384`), so a class rename silently changes the API contract. Unknown slider ids fail silently: the catalog's own documentation says "Unknown ids are ignored" (`SliderCatalog.java:614`) and the server then echoes the request body back as `appliedValues` (`CatalogServer.java:757`), so a typo reads as applied. Client-side lookups do the same, substituting a hardcoded default on a miss (`CapacitySharingModal.svelte:46, 51`; `ehub.svelte.ts:180`). Two other string parses do fail loudly: an unknown scope type throws and becomes a 404 (`CatalogServer.java:176, 187`) and an unknown capacity-sharing action returns 400 (`:428, :443`) — those are typing gaps, not silent ones.

The chart body is chosen by a 13-branch chain over 14 chart ids with no fallback branch (`frontend/src/lib/components/ResultsPanel.svelte:690-1301`), so an id matching nothing renders an empty panel. The company rail hardcodes 20 control ids in its script block and skips any the server did not send (`CompanyPanel.svelte:145-171`), so a rename removes a control from the screen with no warning.

### Gaps

- No data transfer object exists for any request or response; every server-side payload is a string-keyed map.
- Serialization is Jackson reflection over maps plus 13 hand-concatenated JSON strings, one of which splices unescaped caller input.
- No type is shared between Java and TypeScript; the roughly 30 payload mirrors on the client are hand copies that nothing checks against the server.
- Energy carriers, asset types, asset-flow categories and slider kinds are enums in the engine, flattened to strings on the wire and re-declared in separate frontend tables — with three categories already unlabelled.
- Chart types exist in two spellings, one per side of the wire, hand-mapped.
- Slider, company and capacity-sharing control ids are compile-time known but travel and are matched as bare strings, with no generated constant on either side.
- The grid-connection discriminator is a Java class name, so a refactor is a contract change.
- The API client and the largest consumer are plain JavaScript with checking disabled, so the hand-written interfaces do not constrain the boundary.
- Unrecognised slider ids are ignored and then echoed back as applied; client lookups substitute a hardcoded default on a miss.

### Improvements

1. **Put the wire enums in the shared module and generate the TypeScript.** Declare the five enums the API actually carries — energy carrier (6), asset type (15), asset-flow category (22), slider kind (5), grid-connection type (9) — in `backend/shared` with a JVM target and serialization, keep the frozen engine enums untouched behind one mapping function each, and let the frontend import the generated declarations and delete the duplicated tables. This answers the rule about untyped identifiers for compile-time-known things directly, removes roughly 90 duplicated literals, and turns the three already-unlabelled categories into a build error instead of a raw name on screen. Size: medium.
2. **Type the client transport.** Rename `api.js` to TypeScript, give each of the 11 functions a declared return type, move the payload interfaces that already exist into one shared types file, then turn checking on and add the TypeScript flag to the largest component. The document says only the API server and client deal with the raw representation; today the client itself is the untyped part, which is why the downstream interfaces buy so little. Shippable with no server change. Size: medium.
3. **Replace the results payload map with serializable data classes.** Declare data classes for the results document and have the serializer build those instead of maps, shipping one payload block per change so each stays small. This is the document's central ask and it replaces 87 hand-written key strings in one file with named fields; it is also what makes the extensibility point possible at all. Size: large.
4. **One error type, and delete the hand-concatenated JSON.** Route all 13 hand-built error strings through a small error object with a typed kind, which also fixes the unescaped splice at `CatalogServer.java:443`. Self-contained, roughly 150 lines, and it closes a real malformed-response defect. Size: small.
5. **Make unrecognised identifiers loud.** Have `SliderCatalog.applyValues` return the ids it actually applied — as `CompanyCatalog.applyValues` already does — and have the handler echo applied and ignored ids from that return instead of echoing the request body. Until the typed objects land, this is the cheapest way to stop a typo from disappearing. Size: small.

## 4. Serialization: kotlinx-serialization vs what is used

**Status: absent for the API — not one byte of request or response traffic is encoded or decoded by the library the document names, though that library is already on the backend classpath and already works there, so nobody has to be asked anything; the wiring is the whole job.**

### What the code does today

The declared serialization dependency of the engine module is `jackson-databind` 2.17.1 (`backend/merged/build.gradle.kts:17`), and it is the only declared JSON library. Two mapper instances do all HTTP work (`RapidRunSerializer.java:31`, `CatalogServer.java:70`; a third exists in the parity harness, off the HTTP path). Neither serializes a typed object: the engine's own result classes are deliberately marked ignore-for-serialization, so every response is a hand-filled map. The untyped surface is 28 declarations of the `LinkedHashMap<String, Object>` form across six files plus 65 of the `Map<String, Object> x = new LinkedHashMap` form; `RapidRunSerializer` is 1,467 lines containing 153 put calls and 38 map constructions. Requests are parsed just as loosely, into a bare map (`CatalogServer.java:842`), so no request type exists either. Every error envelope is hand-concatenated in Java string literals, with the mapper used only to escape the message value (`CatalogServer.java:879`, and the same pattern at 192, 236, 281, 322, 465, 490, 492).

kotlinx-serialization is reachable on the JVM classpath, but only as a shaded transitive inside the Vallum client fat jar (`backend/merged/build.gradle.kts:14`; 378 `kotlinx/serialization` entries, plus 839 `kotlinx/coroutines` entries). Its single use in the repo is decoding a local survey fixture from Java (`backend/merged/src/main/java/energy/lux/loader/SurveyProvider.java:7-9, 49-52`) — zero API bytes, but a working Java-interop precedent in exactly the module that would host the types. It is declared in no build file and pinned in no version catalogue, and the serialization compiler plugin appears nowhere (`backend/gradle/libs.versions.toml:13` lists only the multiplatform plugin), so no serializable class can be authored in this repo today.

The Kotlin Multiplatform module compiles and emits TypeScript definitions (`backend/shared/build.gradle.kts:11`), and the root `package.json` builds it before the frontend build — real, working infrastructure. It carries nothing: a browser target only (`:7`), an empty common dependency block (`:20`), and five scaffolding files whose only test asserts that 3 equals 1 plus 2. It is not on the merged module's classpath, and `frontend/src` contains zero references to it.

The consequence is visible at the boundary: `CapacitySharingCatalog.java:105-120` builds 13 keys into a map and `frontend/src/lib/ehub.svelte.ts:83-107` re-declares the same 13 field names as a hand-written interface. The client is plain JavaScript with checking disabled (`frontend/tsconfig.json:9`), so every response arrives untyped. Across `frontend/src` there are 86 exported interfaces and type aliases, 118 counting non-exported ones.

### Gaps

- kotlinx-serialization serializes and deserializes no API request or response; a Java-only library does all of it, and that library cannot run in a browser.
- No serializable class can currently be written in this repository: the compiler plugin is absent and the library is only an unpinned shaded transitive.
- The shared module has no JVM target and is on neither the backend classpath nor the frontend's import graph, so there is nowhere for a shared type to live.
- Request bodies are parsed into bare maps, so no request type exists either.
- Every error envelope is built character by character in Java string literals.

### Improvements

1. **Make the shared module able to hold a type, and put one endpoint through it.** Add the serialization plugin and library to the version catalogue, apply it to the shared module, add a JVM target next to the browser one, and put the shared module on the merged module's classpath; then convert `GET /datasets` (two fields) to a serializable data class encoded with the new library. Pin the version against the copy already shaded into the Vallum jar, or exclude it there, so the two do not collide. This changes no existing behaviour — Jackson keeps serving the other eight contexts — but turns the design from unbuildable into a one-class-per-type exercise. Size: small.
2. **Move the capacity-sharing payload to shared types and delete the TypeScript mirror.** Define the control, capacity picture and contract as serializable data classes matching the field names emitted today, have the catalog return those, and delete the three hand-written interfaces on the client in favour of the generated declarations. This is the smallest payload that proves the round trip on a real endpoint, and it removes a class of silent drift rather than adding a layer. Size: medium.
3. **Type the client against the generated declarations.** Add the shared module as a frontend dependency (the workspace entry already resolves it), rename the client to TypeScript, and give each of the 11 exported functions a return type, using the existing hand-written interfaces as a stopgap where no shared type exists yet. A renamed server field currently surfaces as an undefined value at runtime instead of a build failure. Size: small.
4. **Give requests typed parameter objects.** Replace the bare-map parse with per-endpoint request classes decoded with unknown keys ignored, and let handlers work from the typed object instead of pulling keys out of a map and casting. Independently shippable per endpoint. Size: medium.
5. **Port the rapid-run result payload block by block.** Replace the map-building serializer with a serializable result hierarchy — an open base type with a default implementation, so a downstream project can add a field by subclassing — splitting the work by payload block, one change each, keeping the Jackson path alive behind a flag until the last block lands. This is the payload the document's own example is written about, and a map cannot express the extension point it asks for. Size: large.

## 5. Extensibility: add properties, add endpoints

**Status: absent — a second project cannot add a field or an endpoint without editing shared code, because every relevant class is closed and the routes are literals inside one method; nothing here needs a decision, but the first improvement is the keystone the other three hang off.**

### What the code does today

The whole HTTP surface is one class declared `public final` (`CatalogServer.java:67`, 890 lines), so it cannot be subclassed. Its nine routes are hardwired inside `start()` (`:115-123`) — a repository-wide search finds no other route registration — and every handler method is private. There is no route table and no registration seam.

Responses are string-keyed maps built by another `public final` class (`RapidRunSerializer.java:29`) carrying 153 put calls and a further 131 numeric-put call sites; the headline metrics block is 14 hardcoded put calls inside a private method (`:1376-1407`). Nothing in the repository declares a result type, a service type, or a serializable class: a search for `*Service` across `backend/merged`, `backend/shared/src` and `backend/anylogicstub` returns nothing, `backend/merged` holds zero Kotlin files, there is no service-loader or plugin mechanism, and no second HTTP server implementation.

A middle tier does exist — 14 types across `energy.lux.catalog`, `energy.lux.scenario` and `energy.lux.results` — but a search for a non-final public class across those packages and the server returns zero hits, so none of it is overridable and none implements an interface. `SliderCatalog` has a private constructor and a static factory, so a project cannot append its own sliders, and its serialization walks a private static group table and silently drops any slider whose group id is not listed (`:592-594`).

Project differences are handled by branching rather than by composition: 18 branch points across 8 files — 14 conditionals on a boolean residential flag (`CatalogServer.java:726`; `SliderCatalog.java:558, 652`; `ProjectSettings.java:71`; `InfoTexts.java:168`; `ProjectConfig.java:51`; `HeadlessLoader.java:95, 96, 112, 120, 2682`; `ZeroDatabase.java:86, 194, 340`) and 4 string switches (`CatalogServer.java:789`; `SliderCatalog.java:654`; `BusinessparkScenario.java:44, 104`). The dataset switch resolves two hardcoded dataset ids to database paths; the paths themselves are repository-relative via a helper that reads a system property, an environment variable, or walks up from the code location, with only a last-resort fallback constant being absolute (`backend/merged/src/main/java/energy/lux/util/RepoRoot.java:29-45`). Adding a third project still means editing that private static method.

Two real seams exist — `SliderDef` is a public record with reader and effect function interfaces, and `ProjectConfig` is a record parameterising the loader — but neither reaches the response shape or the routing.

The client is 11 exported functions with hardcoded endpoint paths and no class or generic parameter (the base URL itself is configurable from an environment variable), so there is nothing to extend there either.

Two pieces of process-global mutable state exist. One is a charger-divergence flag shared by every dataset, reset only by a batch runner and never by the server (`SliderEffects.java:861`, sole reset caller `RunWoonwijkScenarios.java:57`). The other is a single static random stream in the AnyLogic compatibility layer (`backend/anylogicstub/src/main/java/com/anylogic/engine/Agent.java:19`). The sequential load-order effect that stream once caused is documented with numbers in the build file and is no longer load-bearing: the stream is reset at every model load and a dedicated test builds three models in one process and hits all three anchors. The residual concurrency exposure is described in the code itself and marked as read from the code, never measured.

### Gaps

- The HTTP class is final and its nine routes are literals inside one method, so an endpoint can only be added by editing the shared file.
- Every class in the middle tier and the results package is final and implements no interface, so no method can be overridden to produce a different object.
- Responses are string-keyed maps, so there is no type to subclass and no field a project can add.
- Project identity is a two-case switch in a private static method of the shared server, and the dataset list is two literals in a handler.
- The slider catalogue has a private constructor and drops any slider under an unlisted group, so a project cannot append controls even indirectly.
- No service-loader, plugin or registration mechanism exists anywhere in the backend.
- Two pieces of process-global mutable state are shared across datasets, which is a problem for the multiple-engines idea.

### Improvements

1. **Extract an `EnergyModelService` with overridable methods.** Add a non-final class holding the model, catalog, dataset id and session state that `ModelSession` holds today, with public non-final methods matching the existing handlers, moving handler bodies into them and leaving the server to parse, lock, call and serialize; keep the payloads as maps for now. The document says a project adds properties by overriding the service method that produces the object, and today no such method exists anywhere. Size: large.
2. **Open the routing for registration.** Drop the `final`, replace the nine literal route registrations with a protected method returning the default set, iterate it in `start()`, add a public registration call usable before start, and make the handler methods protected. Small, self-contained, no behaviour change for the existing nine routes. Size: small.
3. **Replace the dataset switch with a registry the caller populates.** Make the dataset descriptor a public record carrying label and residential flag, replace the static switch and the hand-written list with a map supplied to the constructor or filled by a registration call, and make the default dataset a constructor argument. This lets a second project stand up the same server with its own datasets without editing it, and is the groundwork for the multiple-engines idea. Size: small.
4. **Give the rapid-run result an open, typed shape in the shared module.** Add serialization to the shared module and declare an open result type plus a default implementation carrying the fields the metrics block emits today, returned by the service method from improvement 1, leaving the remaining map-shaped blocks for follow-ups. Size: large.
5. **Remove the two pieces of process-global mutable state.** Thread a per-model random stream through the existing loader interface instead of the static one, and make the charger-divergence flag an instance field. This is about running two models at once rather than about extensibility as such: the sequential effect is fixed and regression-tested, and the concurrent exposure is stated in the code as unmeasured — so the honest framing is removing a known hazard before the multiple-engines work relies on it. Size: medium.

## 6. Live sim: pause/resume, streaming, SSE, no callbacks

**Status: absent — nothing streams and nothing can be paused; the play button in the app moves the sun over an already-computed year, and the one thing that would need a decision is whether a live simulation is in scope at all.**

### What the code does today

The API is nine request-and-response endpoints on the JDK's built-in HTTP server, and every one exits through a single helper that writes a fixed-length JSON body (`CatalogServer.java:884-885`). A search of the source trees for event-stream, `EventSource`, WebSocket, chunked transfer or a stream emitter returns nothing, and `CatalogServer` is the only HTTP server in the repository. The executor is a four-thread pool (`:124`), which any streaming work must change first, since one long-lived stream holds its handler thread for the connection's life.

A simulation is driven by a single synchronous loop over 35,040 quarter-hour steps with no yield point, no cancellation check and no progress callback (`EnergyModel.java:892-937`), running on the handler thread inside a per-dataset lock, so a run is invisible until the whole payload comes back.

The word "pause" appears often but always means pausing a grid connection or asset. The one method named for pausing the simulation is an empty body documented as a no-op (`backend/anylogicstub/src/main/java/com/anylogic/engine/Agent.java:120`); it has four callers, all on error paths.

Real groundwork exists and is worth knowing about. `EnergyModel.f_runTimestep()` (`:1019-1049`) is a complete single-step advance — time variables, timeseries, grid-connection flows, node flows, actor flows, prices, then a live-data update — and the model, grid connections, coops and grid nodes all carry rolling 672-point live buffers. All of it is dead. A repository-wide search finds exactly one occurrence of `f_runTimestep`: its own definition. The live buffers do have fill paths, but every one sits in the else branch of a rapid-run guard whose flag is set true immediately before the loop and false after it, and those else branches are reachable only from the uncalled step method. Nothing in the results package reads them.

On the client, `api.js` is 11 one-shot fetch calls; there is no `EventSource`, no WebSocket, no readable stream, no async generator and no reactive-stream library. The app's `live` flag means only "the engine server answered" (`App.svelte:112`). The apparent liveness is client-side and candid about it: `frontend/src/lib/map/sunClock.svelte.js:4` states in its own header that no simulation runs behind it, and a 100 ms timer (`:108`) advances a cursor over an already-computed year. The value drives map lighting and also a visible on-screen clock showing a simulated time, date and the engine step index (`frontend/src/lib/map/SunClock.svelte:78-80`), so a user reasonably reads the play button as controlling a running model.

Wind speed does not exist in the codebase: the engine carries a wind production fraction (`EnergyModel.java:265`, fed from a profile at `LoaderData.java:111`) and there is no speed in metres per second anywhere, in either language. Ambient temperature exists (`EnergyModel.java:344`) and is read internally by two slider effects, but appears in no endpoint and no serializer.

The document's "avoid callbacks" rule is satisfied vacuously: there is no listener, observer, publish-subscribe or coroutine construct in the backend, because there is no live channel of any kind to be callback-based. Kotlin flows are unavailable for a different reason than one might assume: the coroutines and serialization libraries are already resolvable on the merged module's classpath via the Vallum fat jar (including the flow types), but no Kotlin compiler plugin is applied to that module and the shared module has no JVM target, so Kotlin source cannot be written in either place.

### Gaps

- There is no pause or resume: the only method so named is an empty stub, and no endpoint offers run control of any kind.
- There is no streaming transport at all — no server-sent events (a one-way stream over an ordinary HTTP connection), no websockets, no chunked or long-polling fallback — so the document's preference between them is not yet a choice the code has made.
- Live data is streamed for none of the four entity types; the buffers that would carry it exist but are never filled and never serialized.
- The steppable primitive is ported and has zero callers, so no clock drives the model and there is nothing to observe, pause or resume.
- Wind speed does not exist in the engine, only a production fraction, so "stream wind speed" cannot be satisfied from current data without a new profile.
- Ambient temperature exists but reaches no endpoint.
- The client has no streaming consumer; every call is a one-shot promise.
- The play control animates the sun over a finished year while showing a simulated clock and a step index, so the visible impression is not backed by model activity.
- A rapid run is uninterruptible and holds a handler thread inside a per-dataset lock, so even a future control endpoint could not pause or cancel a run in progress without changing the loop.

### Improvements

1. **Add a live-sim clock thread with real pause and resume endpoints.** One daemon thread per session calling the existing step method on a fixed cadence, holding the same lock the server already uses so a tick never races a run or a settings write, with play, pause, step, speed and seek plus a state record, exposed as a control endpoint and a state endpoint. The step method already exists and is complete, so this is wiring and lifecycle, not new physics, and the state endpoint makes it demonstrable by polling before any streaming exists. Size: medium.
2. **Serve live data as server-sent events for the four entity types.** A stream endpoint taking entity type and id, responding with the event-stream content type and writing one frame per tick from the newest row of the live buffers. The four-thread pool is a hard blocker that must land in the same change: four open streams would deadlock the whole API. Size: medium.
3. **Consume the stream on the client and make the play button drive the model.** A stream client next to `api.js` exposing an async generator with reconnect and abort, then repoint the sun clock so play and pause call the control endpoint and the hour follows the server, keeping the local timer as the documented offline fallback. This also closes the honesty gap on a control that currently shows a simulated clock over a finished year. Size: medium.
4. **Put temperature and a wind quantity on the stream, and decide what "wind speed" means here.** Ambient temperature needs only exposing. For wind, make the naming decision explicit: either add a wind-speed profile column alongside the existing production fraction, or ship the field under its true name so nobody mistakes a 0-to-1 fraction for metres per second. The document's own naming rule makes stating the gap the right move. Size: small.
5. **Introduce a Kotlin service layer that emits ticks as a flow.** Apply the Kotlin plugin to the merged module and add a JVM target to the shared module, then expose the tick sequence as a flow of serializable data classes that the streaming handler collects. Both libraries are already on the classpath and one already has a working Java call site, so this is a plugin line and a target rather than a dependency migration — smaller than it looks, and best done after a working stream exists so the flow replaces something rather than being designed against nothing. Size: medium.

## 7. Rapid run: trigger, results, previous runs, capacities

**Status: partial — a run really happens and its results are real, but starting one hands back about 1 MB instead of an acknowledgement, and no finished run is kept, so comparing two runs works only while the browser tab stays open and only for a handful of headline numbers; no decision is pending.**

### What the code does today

There is no separate run trigger. Three endpoints run the year and answer with the results: `POST /values` (`CatalogServer.java:762-763`), `POST /company` (`:314-319`, which also adds `company` and `appliedCompanyValues`, and `appliedTripConfig` when present) and `POST /capacity-sharing` (`:438` and `:485`, which nests the results under a `results` key alongside controls, contracts and flows). `GET /results` (`:158`) serves the same document without recomputing. A fifth run happens on first session load (`:816`).

| Measured on 2026-07-28, businesspark, localhost:8080 | Bytes |
| --- | --- |
| `GET /results` total | 1,030,981 |
| `yearBalance_kW` (35,040 samples) | 665,868 (64.6%) |
| `netLoad` block, 7 load-duration curves | 215,943 (20.9%) |
| 225 grid-connection rows | 84,696 |
| 38 grid-node rows | 9,028 |
| `GET /scope?type=gc&id=SF1` | 165,374 |
| `POST /coop` with two members | 163,520 |
| `GET /company?dataset=businesspark&id=SF1` | 9,867 |
| `GET /capacity-sharing` | 1,404 |

The whole document holds 23 numeric arrays and 49,204 samples.

Time series, totals and capacities are not separately addressable. Capacities ride inside the net-load block (`RapidRunSerializer.java:636-639`), inside the node summary (`:510`) and, when a battery exists, as envelope arrays inside the batteries block (`:739-740`) — on businesspark that block is 180 bytes and every field is null, because installed capacity is zero. Two cheaper capacity reads do exist but neither is the per-run resource the document asks for: `GET /company` puts contracted delivery and feed-in at the root of a 9,867-byte payload (`CompanyCatalog.java:116-117`), read from live connection metadata rather than the run snapshot and with no known-or-estimated flags; and `GET /capacity-sharing` emits a capacity picture per connection (`CapacitySharingCatalog.java:105-112`), but only for parties to a contract created in the current session.

Real per-component fetching does exist for detail: `GET /scope?type=gc|node` and `GET/POST /coop` deliberately keep per-scope series out of the bulk payload.

Of the four entity levels, the area has a full chronological year series; grid node and grid connection have totals plus sorted duration curves, with the node having no chronological series at all (`:538-553`) and the connection only two 672-sample typical weeks; and the coop exists only as a throwaway aggregate built from an id list and deleted again in the same request (`:242-322`).

Nothing carries a run id. The per-dataset session holds the model, catalog, scenario, applied values, company baselines and capacity-sharing contracts, and no run history (`CatalogServer.java:82-94`). The engine's own previous-run fields are gated on a public boolean declared at `EnergyModel.java:390` and never assigned anywhere in the port, so even the in-memory previous run is discarded on every run. A second never-wired mechanism exists alongside it: an aggregated baseline run for coops that fires only when every member connection already carries original-run data, a field declared at `GridConnection.java:54` and never assigned, so the corresponding flag in the payload is permanently false.

The only run comparison in the product is a browser-memory map of dataset to headline metrics, captured when a result arrives whose scenario is the baseline one (`frontend/src/App.svelte:810-812`), compared as scalars only and returning nothing when the baseline is missing (`ResultsPanel.svelte:73`). Each debounced slider flush replaces the whole client state with the response (`App.svelte:1032`), which is why the trigger has to carry everything. The client has no notion of run identity either.

### Gaps

- Triggering a run returns the entire roughly 1 MB payload rather than a small acknowledgement, so every slider move ships 49,204 numbers whatever screen is open.
- No run has an identity: no run id, no run list, no way to address or re-read an earlier run.
- No finished run is kept server-side, so comparison survives neither a reload nor a second viewer.
- Time series, totals and capacities are not three addressable resources; they are three parts of one bundle.
- The per-connection totals row for the map carries no contracted capacity, so colouring a map by headroom would need one detail call per connection.
- The grid node has no chronological series at all, only sorted duration curves.
- A coop has no identity and no stored results; its numbers exist only inside the request that names its members.
- Two previous-run mechanisms are ported and permanently dormant because their gating fields are never assigned.

### Improvements

1. **Split the trigger from the read, and give every run an id.** Add a run endpoint that applies nothing, runs once and answers with a run id, dataset, scenario, start time, duration and the energy-balance closure; move value application into a non-running setter; and let the read endpoints accept an optional run parameter defaulting to the newest. The document's first rule for this section is that a run should not return a lot of data and that each component fetches what it needs afterwards, and it reserves string identifiers for exactly this case. This turns 1,030,981 bytes into a few hundred. Size: medium.
2. **Keep the last few run payloads server-side.** Give the session a bounded, insertion-ordered store of finished runs — the already-serialized document, not a second engine structure — capped at about five, with a list endpoint exposing run id, scenario, start time and applied values. The document asks that results from previous runs be fetchable for comparison; today comparison is an in-browser scalar delta that a reload destroys. Size: small.
3. **Make time series, totals and capacities three addressable resources per entity type.** Three endpoints taking a scope and an id, reusing the existing builders: series returns the accumulators, totals the scalars, capacities the contracted delivery and feed-in with their flags for a connection or coop and the capacity for a node. The document lists exactly these three; today a chart needing one capacity number downloads 165,374 bytes. Size: medium.
4. **Put capacity and peak on the per-connection totals row, and serve that row on its own.** Add contracted delivery and feed-in with their flags to the per-connection row (the same source the net-load block already reads) and expose the array alone — about 84,696 bytes against 1,030,981 for the bundle. This unblocks a map coloured by headroom, which today would need 225 separate calls; the existing per-connection company read is a live-metadata shortcut, not a per-run answer, so it does not replace this. Size: small.
5. **Give a coop a real identity.** Keep the coop the serializer already builds under a server-minted id instead of removing it in a `finally` block, list them, and serve coop results through the same resources, keeping the throwaway path as an anonymous preview for a transient map selection. Size: medium.

## 8. Settings: 4 entity types, and the "no auto rapid run" rule

**Status: contradicts the design document on the main screen — moving any slider starts a full-year recalculation by itself — while two other screens already do exactly what the document asks, the open point is only whether the main screen is fixed in the app now or waits for the interface split - card **A-47** on [[Auke's board]] already asks exactly that.**

### What the code does today

Changing a setting on the area screen triggers a run with no user action. The chain is: the slider fires on every drag event (`frontend/src/lib/components/Slider.svelte:18`), the panel passes it through, the app puts the value in a pending map and arms a timer (`App.svelte:1024`), 220 ms after the slider stops the flush posts the values (`:1031`), and the handler applies them and then calls the run as its last statement (`CatalogServer.java:762`), reached whatever the body contained. An empty body is therefore a de-facto run trigger: both apply branches fail their type checks and control still reaches the run. Nobody decides; the timer does. The response is the whole results payload, which the document also rules out. The area sliders are disabled for the duration; the roughly 11-second run cost that appears in the code comment and in the user-facing string is a repeated claim, not a measurement made for this audit.

Two screens already implement the rule the document asks for, and both do it in the frontend only:

| Surface | Behaviour | Landed |
| --- | --- | --- |
| Energiehub / capacity-sharing modal | 8 controls write only to local state (`CapacitySharingModal.svelte:113, 125, 136`); one confirm button (`:153-154`) posts, reaching `App.svelte:692` | 25 Jul 2026 |
| Company (grid connection) screen | pending map (`CompanyPanel.svelte:258`), greyed outputs and a banner, one run button (`:597-598`) | 27 Jul 2026 |

A third user-decided recompute is the scenario picker (`App.svelte:1149-1153`), where choosing a scenario is a deliberate action.

None of that discipline is in the API. All three mutating endpoints end in an unconditional run — `/values` at `:762`, `/company` at `:314`, `/capacity-sharing` at `:481` (the latter two after their guard checks) — there is no way to apply a setting without running, and no endpoint named for running.

Of the four entity types, three have a settings catalogue and one has none:

| Entity | Settings surface |
| --- | --- |
| Entire area | `SliderCatalog`: 3 tabs, 9 declared groups of which 8 render (one is empty and is dropped) |
| Grid connection | `CompanyCatalog`, `TOTAL_CONTROLS = 43` (`:54`) |
| Coop / Energiehub | `CapacitySharingCatalog.controls()` (`:70-97`), 8 controls with the source's own bounds, served at `CatalogServer.java:501` — though the write it feeds is addressed to a pair of grid connections, not to a coop |
| Grid node | None: read-only detail scope (`CatalogServer.java:172`) |

The other half of the document's rule — that a setting change should influence the live simulation — has nothing to influence. The single-timestep method has zero callers repository-wide, the pause method is an empty body, and there is no scheduler, no timer and no streaming transport anywhere in the server.

### Gaps

- Moving an area-level slider, checkbox or dropdown starts a full-year run automatically 220 ms later, which is what the document says must not happen.
- The API has no way to apply a setting without recomputing: all three mutating endpoints end in an unconditional run.
- There is no named run endpoint, and every settings write returns the entire results payload instead of a small acknowledgement.
- The rule is enforced by two Svelte components, so the next screen can reintroduce the automatic run without anything noticing.
- The grid node has no settings at all.
- The coop's settings catalogue exists but its write is addressed to a connection pair, so the coop is not an addressable settings entity.
- There is no live simulation for a setting change to influence.
- The slider path has no test: no test file references the slider catalogue or its effects, while the company catalogue has ten.

### Improvements

1. **Separate applying a setting from running, in the API.** Have the values endpoint apply the batch and return applied ids plus a stale flag without running, add a run endpoint that returns a run id and a couple of headline totals, and do the same for the company and capacity-sharing writes; the read endpoints already serve the last run's accumulators without recomputing, so they need no change. This is the document's sentence verbatim, it also satisfies the rule about a run not returning a lot of data, and putting the rule in the API rather than in one component is what stops the next screen from regressing. Size: medium.
2. **Give the area screen the queue-and-run pattern the other two screens already have.** Lift the pending map, stale flag, dimmed outputs with a worded banner, run button and discard button into a small shared module and use it in place of the 220 ms timer, leaving the scenario picker as it is. It reuses code that is already shipping and reviewed, and it removes the case where three slider moves cost three full runs with two thrown away. Size: small.
3. **One entity-addressed settings contract for all four levels.** Replace today's two incompatible bodies (an untyped id-to-value map on the values endpoint, a differently shaped body on the company endpoint) with a single get-and-set shape keyed by entity type and id, defined as data classes in the shared module, with the existing catalogues serving through it and the grid node starting with an empty control list so the contract is complete before the physics is. The document says all four entities have settings with a lot of overlap; today one has none and the three that do use three shapes. Size: medium.
4. **Automated tests for the area settings path, starting with the heating sliders.** Drive the slider catalogue over the household heating rows and assert the resulting counts per heating type, plus one test asserting that applying settings does not change the accumulators until a run is requested. The document names this exact case, and the slider path is the untested half. Size: small.
5. **Decide the live simulation, or state its absence in the API.** Either drive the ported single-timestep method from a service-owned clock with pause and resume and stream per-entity data, or record in the API that no live simulation exists so the settings contract does not promise to influence one. Size: large.

## 9. Scenario: predefined list, user list, load, save

**Status: partial — picking a ready-made scenario works and really rebuilds or re-applies the model, but saving your own scenario writes only into your own browser, saves only the row of sliders, and the scenario name is lost on a page reload; the reload defect is a visible wrong answer and is worth fixing regardless of the rest.**

### What the code does today

The word carries two unrelated meanings. A predefined scenario is a named preset: two hardcoded lists chosen by a residential flag (`SliderCatalog.java:558-560`) — four entries for the residential demo and five for the business-park demo, each including a "Custom" sentinel, so three and four real presets. A company scenario is per-connection current-or-future data applied by `energy.lux.scenario` (3 classes); that is engine physics, never a user-facing saved thing, and its vehicle layer is live rather than stubbed (`CompanyScenario.java:369, :430`; `BusinessparkScenario.java:63, :179`).

Loading a predefined scenario works and differs by area. For the residential demo the presets are applied in place on the live model (`CatalogServer.java:726-728`) and the session's applied values, company baselines and contracts are left alone. For the business park the server does a fresh load of the dataset, applies the scenario to it, swaps the session's model and clears those three collections (`:733-742`). The roughly 7 to 16 second figure documented in the code is on the lazy first load of a dataset (`:810`), which also runs a simulation; the scenario path uses a fresh load without a run (`:805-808`) and the run is batched by the caller at `:762`, so the total work is comparable but no measured number for the scenario select itself exists.

There is no scenario endpoint. The predefined list rides as one array inside the full catalogue document (`SliderCatalog.java:571`), next to the settings block and the info texts. The current selection does travel more cheaply — it is in every results and values response (`CatalogServer.java:775`) — but the list itself is only obtainable by fetching the whole catalogue. `GET /datasets` is unrelated: two hardcoded area rows, called by the client only as a liveness probe.

There is no user-scenario persistence in the backend. The only save is a browser local-storage key (`frontend/src/lib/scenarioSlots.svelte.ts:61, :113`), capped at 24 slots, holding `{name, savedAt, scenario, values}` (`:32-41`) — slider ids and numbers, with the scenario name recorded as provenance and never replayed, no dataset field, no company edits and no contracts. There is no notion of a user anywhere in the server: sessions are keyed by dataset only (`CatalogServer.java:781, :85`), so there are at most two sessions for the whole process and every connected browser shares them; a restart erases every selection.

The scenario name does not survive a reload or a shared link. In live mode the initialiser fills every slider value, so the URL hash effect always writes the value set (`App.svelte:825, :830`); on load both keys are replayed in one request (`:921-925`); the handler applies the scenario and then, because the value map is non-empty, overwrites the name with "Custom" (`CatalogServer.java:758`), which the follow-up catalogue read shows on screen.

Coverage: the only scenario the parity anchors exercise is the baseline one (`AnchorCheck.java:30`), and no test touches the server. Two exercisers do exist without assertions — a batch runner that fresh-loads the residential demo once per preset and applies all three (`RunWoonwijkScenarios.java:42, :64`), and a parity harness mapping all seven scenario names — and neither runs in the continuous-integration job, which runs the backend test task only.

### Gaps

- No endpoint returns the predefined scenario list on its own; it is one array inside the full catalogue document.
- Saving a user scenario exists only in the browser, so nothing follows a user between machines, survives a restart, or can be shown to a colleague.
- A saved slot holds slider ids and numbers only — no dataset, no company edits, no contracts, no trip configuration — so a load restores a fraction of the work, and a residential slot can be applied to the business park and simply reports its ids as missing.
- Scenario selection and value application share one endpoint, and any non-empty value map forces the name to "Custom", so a reload or a shared link loses the scenario identity even when nothing was changed.
- The scenario identifier is a translated Dutch display string that also doubles as the dirty marker.
- Selecting a business-park scenario silently discards the session's contracts and company edits.
- Server state is process memory keyed by dataset, with no user identity anywhere, so "get user scenario list" is absent in concept and not only in storage.
- No test drives a scenario select through the server, and the non-baseline presets are exercised only by an unasserted batch runner outside the build.

### Improvements

1. **Server-side user scenarios: a store plus save, list and load endpoints.** A store persisting one document per saved scenario (user key, dataset, base scenario, slider values, per-company edits, contracts) to a configurable directory, with three endpoints that snapshot and restore the session, reusing the four pieces the session already holds. The document lists getting the user scenario list and saving a user scenario as first-class use cases; note that this introduces the first notion of a user into this codebase. Size: medium.
2. **A typed scenario resource and a service that owns the apply.** Move the two hardcoded lists and the residential-versus-business-park branch into a scenario service, introduce a stable scenario identifier carried in a summary object with id, label and description, add a list endpoint, and accept the id rather than the Dutch label on the select path. The document asks for the predefined list as its own use case and forbids untyped strings as identifiers for compile-time-known things. Size: medium.
3. **Split scenario selection from value application so the choice survives a reload.** Two endpoints instead of one, and on the client write only sliders that differ from the catalogue's own value into the URL hash and replay scenario and values as two calls. Today reloading the page loses the scenario name even though nothing was changed — a visible wrong answer on screen. Size: small.
4. **Make a saved scenario cover the whole session.** Extend the snapshot to carry the dataset, the per-connection company edits, the contracts and the trip-configuration grids that currently live in a weak map keyed by the model, with a restore-ordering test: fresh load, base scenario, then replay. Size: medium.
5. **Automated tests for the scenario apply path.** Cover each of the three residential and four business-park presets against a loaded model, asserting resulting slider values and the battery activation matrix, plus a select-then-edit case asserting the model matches and the scenario is marked custom. The unasserted batch runner already loads and applies all three residential presets, so this is adding assertions and a build hook to an existing exerciser rather than writing one. Size: small.

## 10. Coop creation, and add-asset-from-template

**Status: partial — you can ask the model what a group of buildings looks like as one hub, but the hub is deleted the instant the answer is sent, and no stand-alone solar park, wind farm or grid battery can be placed while the model runs; no decision is pending.**

### What the code does today

Coops. The server has a coop endpoint (`CatalogServer.java:119`) taking a comma-separated id list or a posted array and answering with a serialized aggregate (`:233`). That serializer instantiates a real agent — the model's add-coop method registers it on the population and on every member's parent-coop list (`EnergyModel.java:1465-1481`) — and the same request destroys it in a `finally` block (`RapidRunSerializer.java:315-322`). After the response the model holds zero coop agents, and nothing else in the repository calls the add method. Grouping is a flat list of at least two distinct known connection ids (`:249-255`); the coop type's richer structure (members versus customers, nested coops, aggregator management) is never populated. The frontend keeps membership in browser state and re-posts the id list on every read (`App.svelte:642`). The rapid-run reset loop already builds fresh result data for every coop in the population (`EnergyModel.java:852-869`), so a persisted coop would be recomputed with no engine change, and the add-member and remove-member methods are already ported (`EnergyCoop.java:346, :353`).

One read-only call can mutate the model: the removal path deactivates a member grid battery whose peak-shaving target is the coop (`EnergyModel.java:1507-1515`). Neither demo contains such a battery — measured, businesspark has one battery row and woonwijk three, all of them self-consumption at the parent node — so this is latent, not live.

Assets. There is no add-asset endpoint and no template catalogue; a search for "template" in the catalogue and server packages returns nothing. The runtime grid-connection creator has no implementation anywhere; the name appears only in a comment stating why placing custom solar, wind and battery connections on the map is not ported (`SliderCatalog.java:141`).

What does exist:

| Mechanism | What it does | Where |
| --- | --- | --- |
| Three collective sliders | Resize the existing wind, photovoltaic or storage asset of a slider connection the loader planted; deactivate it at zero | `SliderEffects.java:76`, `HeadlessLoader.java:982-989` |
| Rooftop photovoltaic control | Creates a production asset at runtime on an existing connection when it has none | `CompanyEffects.java:154-163`, dispatched at `CompanyCatalog.java:532-533` |
| Connection battery control | Creates a storage asset plus a self-consumption manager at runtime when the connection has none | `CompanyEffects.java:110-112` |
| Load-time template shape | Prepends a zero-capacity data record so the normal creator materialises a connection — the same creators that build parks and chargers from database rows | `HeadlessLoader.java:993-1012`, `:385`, `:1017-1092` |

The two company controls are not anonymous: each carries a label, a unit, engine-derived bounds and the name of the source function it stands for (`CompanyCatalog.java:246-256`). The photovoltaic creation branch is tested end to end — the subject connection starts at 0.0 kWp, the applied value is 500 kWp, and a run moves that connection's production from 0.0000 to 534.6202 MWh (`CompanyCatalogTest.java:213-232`). The battery creation branch has no test.

The six synthetic slider connections, including the three the loader plants for the hub dashboard, are ordinary members of the connection collection: they appear in the bulk results with an explicit slider flag (`RapidRunSerializer.java:127-136`), are readable per id through the scope endpoint (`:173-180`), and are writable through the company endpoint, which resolves any id with no class filter (`CatalogServer.java:379-382`). What they lack is a control: the slider catalogue binds only the three main ids (`SliderCatalog.java:51-53, 124-126`), so the hub trio's capacity cannot be driven from the catalogue.

### Gaps

- The coop the endpoint creates does not survive the request, so there is no coop agent in the model as the document asks — only a temporary aggregation.
- There is no coop identity: no create, list or delete resource and no server-side membership, so the client resends the full id list on every call and two clients cannot share a hub.
- A coop is absent from every run, so the four-entity symmetry breaks at the coop for results and settings.
- Coop grouping supports only a flat list of member connections — no customer connections, no nested coops, no coop-level settings.
- There is no add-asset endpoint and no template catalogue; nothing tells a client which templated assets a model offers.
- No new grid connection can be created at runtime, so the grid battery, wind mill and solar park the document names cannot be added at all.
- The three hub slider connections have no control, so their capacity is not drivable even though they are readable and writable by id.
- The two runtime asset creations that exist are per-connection company sliders rather than model-level templates.
- The battery creation branch has no test, and no test references the coop aggregation or the add-coop method.
- A read-only coop call can deactivate a member grid battery whose peak-shaving target is the coop — latent today because neither demo has such a battery.

### Improvements

1. **Turn the throwaway coop into a real coop resource.** A coop service plus endpoints: create keeps the agent the serializer already builds and stores it on the session under a server-minted id, list and read serve the existing payload by id instead of by resent id list, patch uses the already-ported add-member and remove-member methods, delete keeps the current teardown; clear the map on the business-park scenario reload next to the existing contract clear, and re-initialise after each run so aggregates refresh. Keep the ad-hoc endpoint for building totals and transient map selections. Roughly 250 to 400 lines. Size: medium.
2. **Ship an asset-template catalogue over the two creations that already work.** A template catalogue plus a list endpoint (id, display name, asset type, unit, bounds, which entity it attaches to) and an attach endpoint on a connection, first exposing exactly the two templates whose creation code exists and reusing the bounds the company catalogue already computes. This makes them addressable as named templates instead of per-connection slider ids and defines the shape the park and battery templates slot into later. Under about 300 lines, no engine change. Size: small.
3. **Port runtime grid-connection creation so parks and grid batteries become real templates.** Add the creation primitive to the engine (create the connection, wire it to a chosen grid node, create the owner) and three loader-shaped builders reusing the record shape of the load-time template helpers with a caller-supplied capacity, then extend the template endpoint with solar park, wind farm and grid battery taking a target node id rather than a polygon. Split into two or three changes: primitive plus test, builders, endpoint wiring. This is the half of the feature with no code today, and it unblocks the custom-connection terms currently hardcoded to zero. Size: large.
4. **Cover the coop path with tests and stop a read from mutating the model.** Assert that a two-member coop's peak is the collective peak rather than the sum of individual peaks, that the population is empty again after the call, and that a repeat is idempotent; in the same change, guard the teardown so a member grid battery targeting the coop is not deactivated by a read. Also add the missing battery-creation test alongside the existing photovoltaic one. Under about 200 lines. Size: small.

## 11. Excel export, and static GIS/topology data

**Status: partial — there is no Excel export anywhere in the code, only three browser-built CSV downloads, and the map's geographic data is split between the engine and about 4.6 MB of hand-committed files whose generators mostly live elsewhere; the workflow question about where those files should come from is the one thing that needs an owner.**

### What the code does today

Export, server side: nothing. The nine registered contexts contain no export route, the single response helper always writes the JSON content type with no attachment header (`CatalogServer.java:884`), and there is no Content-Disposition anywhere in the repository. The build declares four dependencies and no workbook writer; a search for spreadsheet libraries across the Java sources returns nothing, and the only occurrences of the word Excel are an unrelated survey-type enum and loader comments. The document calls generating the workbook existing functionality, but that generator is on the AnyLogic side and was not ported; each demo project ships an 8,034-byte workbook template that no code reads.

What exists is client-side: three downloads built in the browser (`ResultsPanel.svelte:368, :414, :428` — the connection table, the 35,040-step electricity balance, the twelve-month balance) plus a chart image dump (`ChartPanel.svelte:59`).

Two full-year series reach the client: the raw electricity balance (`RapidRunSerializer.java:103`) and, when installed battery capacity is above zero, a daily battery state-of-charge series (`:678`). Per-device asset flows arrive as year integrals only (`:846-858`), so the per-device profile breakdown the original app exported cannot be exported at all today. A per-scope full-year series producer does exist and runs — the scope document emits a raw balance series when asked (`:1448`), exercised by the two offline snapshot applications — but it is routed to no HTTP context.

Static data. The geo endpoint serves real engine geometry: grid nodes with their parent, active connections with coordinates and region, building polygons parsed with the loader's own geometry parser together with their connection ids, and neighbourhood polygons (`CatalogServer.java:558-592`; connections and nodes at exactly zero coordinates are skipped as missing, not filtered by access). Everything else on the map is not:

| Committed under `frontend/public/data` | Bytes |
| --- | --- |
| Six map layers per dataset, both datasets (buildings, net, chargers, congestion, outages, feeders) | 1,710,969 |
| Two 3D roof meshes | 2,928,704 |
| Two roof metadata files | 42,765 |
| Subtotal fetched outside the API | 4,682,438 |
| Two geo snapshots (offline copies of the geo endpoint) | 112,374 |
| Two results snapshots (offline copies of the results endpoint) | 2,034,965 |
| Whole folder | 6,829,777 |

The mesh loader fetches both the mesh and its metadata and aborts without an anchor (`frontend/src/lib/map/roofs.js:174-176`), and its header names a Python generator that is not in this repository. There is no build step here for the six layers, the meshes or the geo snapshot. The results snapshots do have a generator — two applications write the results document, wired as Gradle tasks (`backend/merged/build.gradle.kts:55-65`) — but it targets a different folder, so the frontend copies are hand-carried.

Net topology is the weakest point. The loader reads the cable table (125 rows businesspark, 177 woonwijk) with type, nominal voltage and the line geometry, passes zero for the coordinates (`ZeroDatabase.java:359-368`), and no other file in the backend ever reads the resulting list. The 646 and 249 line segments the map draws come from an externally reconstructed layer, not from the simulated network.

The building-to-connection coupling is recorded in the app as a Dutch note dated 25 July claiming 219 connection ids of which 208 resolve, against 225 in the model (`App.svelte:240-244`). Measured against the committed data today, all 219 ids resolve and the results snapshot lists 223 connections. The live engine may differ; that note is a claim, not a current measurement.

### Gaps

- No export endpoint of any kind exists, and the only responder emits JSON with no attachment header.
- The Excel generator the document calls existing functionality is not in the ported tree, and no workbook-writing code or dependency exists.
- There is nothing to replace a pre-signed download URL with, because no file is generated; the demo projects' workbook templates sit on disk unread.
- The three existing exports are browser-side downloads over data already in the page, so they cannot reach anything the API does not already serve.
- Per-device asset flows arrive as year integrals, so the per-device profile breakdown cannot be exported.
- About 4.68 MB of map data per the two datasets is fetched from the frontend's own folder and never passes through the API.
- No build step here produces the six map layers, the roof meshes or the geo snapshot, and the results-snapshot generator writes to a different folder than the one the frontend reads.
- Net topology is not exposed: the cable rows are loaded with their geometry and never read, and the API has no cables, edges or capacity-per-edge concept.
- The grid lines drawn on the map come from an external reconstruction rather than the engine, so the drawn and simulated networks can disagree with nothing catching it.

### Improvements

1. **Add a server-side export endpoint that streams the result series as a file.** A tenth context taking dataset, scope, id and format, writing a time column plus one column per series with an attachment header, shipping comma-separated values first (no new dependency, reusing the existing accumulator reads) and adding a workbook format behind the same route later; give it a streaming response, because a 35,040-row workbook is large. The document asks for exactly this and says the pre-signed-URL detour can now be dropped. The per-scope series producer this needs already exists in the repository and only lacks a route, so this is smaller than it looks. Size: medium.
2. **Serve the per-device profile series, not just their year totals.** Let each active asset-flow category carry its full series behind an explicit query flag so the default payload does not grow, and do the same for the non-electricity carriers that are computed and dropped. Today an otherwise perfect export endpoint would have almost nothing to export. Size: small.
3. **Expose the cable network so the map draws the simulated grid.** Keep the coordinates and parse the line geometry of each cable row, reuse the same token helper the building polygons already use, and append a cables array to the geo payload with id, type, nominal voltage and the polyline, then point the map's net source at the endpoint. The rows already exist and are read into a list nothing consumes, while the map draws 895 segments from an external reconstruction; this closes both and deletes committed geometry. Size: medium.
4. **Put the remaining static layers behind the API with a manifest and provenance.** A manifest endpoint listing the available layers with feature count, source, licence and generation time, serving the files from a server-side data directory, replacing the hard-coded fetches on the client. This makes the 4.68 MB auditable and swappable per project instead of baked into one frontend build, and gives the roof meshes' licence a place to live in the response. Size: medium.
5. **Generate the offline snapshot files instead of hand-committing them.** Re-point the two existing snapshot applications at the folder the frontend actually reads, add a geo snapshot alongside them, and run them in the build so a drifted snapshot fails, together with a check that every connection id in the buildings layer resolves against the engine. The generator exists and is mis-targeted rather than absent, which is why the committed copies drift and why the drift note in the app cannot be reproduced. Size: small.

## 12. Access modes, time representation, versioning, auth

**Status: partial — of four smaller asks, versioning conforms by the server doing nothing about versions, the three-level access system does not exist anywhere in the code, the engine's hour-number clock is the API's only notion of time, and authentication is correctly outside the API but cannot currently be put in front of it; the access gap involves address-level personal data and is worth an explicit decision.**

### What the code does today

Limited access is absent. The per-connection access enum with its three modes exists nowhere in Java, Kotlin or TypeScript; the engine port has 41 such enum files and none is it. The neighbouring neighbourhood-level enum is ported, with two readers (`J_RemainingTotalsManager.java:85`, `HeadlessLoader.java:1596`), and both demos hardcode the permissive value, so its one branch is dormant. The original per-connection gate survives as a stub: the access decision is reduced to returning whether data sharing was agreed, with its documentation stating that the public-model, access-type and accessible-company branch is not modelled (`HeadlessLoader.java:1910-1911`); the field it writes (`ConnectionOwner.b_dataIsAccessible`, written at `HeadlessLoader.java:1488`) is read by nothing; and the catalogue serves the public-model flag as the constant false (`ProjectSettings.java:86`). No endpoint distinguishes what a caller may see: the company endpoint returns the street address and owner name of any connection to any caller (`CompanyCatalog.java:111, :114`) and the geo endpoint returns every connection that has coordinates.

Dates and durations do the opposite of what the document asks. The entire time contract crossing the boundary is four numbers — quarter-hour step, start hour 0, end hour 8760, 35,040 steps (`RapidRunSerializer.java:1365-1368`) — and every series is a bare array whose meaning is its index times the step. There is no instant, no duration, no standard timestamp string and not even the start year, although the engine holds both the start year (2025) and the weekday of 1 January and emits neither (`J_TimeParameters.java:85, :93`). The one date that crosses is a pre-formatted Dutch label assembled from a helper whose minute field is always zero (`RapidRunSerializer.java:1233-1238`, assembled at `:712-717`).

The frontend therefore rebuilds the calendar: `frontend/src/lib/map/solar.js:40-43` declares the simulation year, hours in the year and the hour step as constants and applies the European daylight-saving rule by hand, with its own comment stating that the engine returns no timestamps; `frontend/src/lib/charts.ts:1399` hardcodes the weekday of 1 January to split weekday from weekend; `frontend/src/lib/netloadHeatmap.ts:93` hardcodes a days-per-month array. The client's own contract type for time is three numbers (`ResultsPanel.svelte:45`).

Versioning conforms by absence: no path prefix, no header negotiation, no version parameter. The engine version in the payload is a build stamp, not a contract version.

Authentication is absent, which matches the document's position that the reverse proxy handles it — but nothing in the repository supplies or can host that proxy. The server never reads a request header at all, binds the wildcard address rather than loopback (`CatalogServer.java:114`), and answers every request with a wide-open cross-origin header (`:871`), which its own package documentation states plainly along with the warning that exposing it on a routable address would expose the model, not merely the API. The client defaults its base address to an absolute localhost URL (`frontend/src/lib/api.js:6`), so there is no same-origin path a proxy could serve, and the repository has no container, compose, nginx or Caddy configuration; the deployment story exists only as vault prose.

There is nowhere for the document's proposed shared time types to live: the shared module has a browser target only and no serialization plugin (`backend/shared/build.gradle.kts:7`).

### Gaps

- The per-connection access enum and its three modes are not ported, so the API has no representation of a caller's access level.
- No endpoint filters identity-bearing fields: street address and owner name are returned for any connection to any caller, and the residential demo carries address-level personal data.
- The field the original used as the per-connection predicate is written by the loader and read by nothing.
- The whole time contract is an hour offset plus a step size; there is no instant, no duration and no start year on the wire.
- The one date that crosses is a rendered Dutch sentence with a language baked in, not a machine-readable timestamp.
- Three client files independently reconstruct the calendar, including a hardcoded weekday of 1 January that the backend already computes and withholds.
- The client base address is an absolute localhost URL and the server binds every interface with wide-open cross-origin headers, so the document's stated authentication model cannot be deployed without a code change.
- There is no module in which shared time types could be declared.

### Improvements

1. **Put a real calendar in the payload and delete the frontend's invented one.** Emit, alongside the existing hour fields, a start instant built from the engine's own start year in the Amsterdam zone, the step as a standard duration, and the zone id; then delete the simulation-year, hours-in-year and hour-step constants, the hardcoded weekday, and the days-per-month assumption, deriving all of them from the served values. This serves the document's instruction to use instant and duration types and to stop leaking the hour offset, and it removes the case where a changed start year or a leap year silently mislabels every chart. Additive, shippable alone, and the prerequisite for every other time change. Size: small.
2. **Return the peak moment as an instant instead of a Dutch sentence.** Replace the assembled label with structured fields — a standard instant, a typed peak kind, and the value in kW — and move the Dutch wording into the client's existing string table, keeping the old key for one release. This is the only place a date crosses today, it crosses pre-rendered, and it bakes a language the API cannot know into the payload. Size: small.
3. **Port the per-connection access enum and apply it at one chokepoint.** Add the three modes plus an access descriptor held on the session, and put exactly one filter in front of the identity-bearing fields — the address and owner in the company catalogue, the per-connection entries in the geo payload, and the per-connection scope reads — wiring the existing but unread accessibility field as the predicate and restoring the real three-way branch using the original project description as the specification. Default the mode to permissive so both demos behave exactly as today, which means it can ship before any proxy exists. This is the section's explicit ask and it closes a concrete exposure. Size: medium.
4. **Make the API deployable behind a reverse proxy.** Default the client's base address to a relative path with a matching development proxy, keep the environment override, replace the wildcard cross-origin header with a configurable origin defaulting to none, bind loopback by default with an explicit flag to open the wildcard address, and add the one proxy configuration file that serves the built frontend and forwards the API. The document says authentication is the proxy's job; this is the smallest change that makes that physically possible, and it removes the exposure the server's own documentation warns about. Size: small.
5. **Give the shared module a JVM target and serialization, then move the time types into it.** Declare the first two shared serializable classes there — a time axis (start instant, step duration, step count, zone) and a peak moment — replacing the hand-built maps, and leave the rest of the payload on the current serializer for now. Proving the round trip on a two-class surface gives the later work a landing place. Size: medium.

## 13. Automated Service-layer tests, and domain naming

**Status: partial — there is a real suite of 34 tests and about four-fifths of it exercises the middle layer, but nothing tests the server over HTTP, nothing tests the slider catalogue, and one family of slider names was renamed away from the names the original app uses; the rename is the piece worth an explicit decision, because undoing it changes the wire format.**

### What the code does today

The backend has 11 JUnit test classes with 34 test methods, all Java; the shared module's only test asserts that 3 equals 1 plus 2. There are no parameterised, repeated, nested or disabled tests, so the count is the count.

| Layer | Classes / tests | What they pin |
| --- | --- | --- |
| Engine and loader | 4 / 4 | Smoke, micro-model, ingest, run |
| Parity anchors | 3 / 3 | Bit-exact totals, including businesspark consumed 47786.55129723124 and produced 37983.879497671085 MWh |
| Middle layer | 4 / 27 | Capacity-sharing contracts move real kW on both connections; a photovoltaic change moves produced MWh; a refused batch changes nothing |

The document's own worked example — the sliders that set the heating system for a portion of houses — is covered indirectly, not directly. The residential anchor test builds the model through the parity harness on the baseline scenario, and that path applies three collection-wide effects over every house (rooftop photovoltaic 20 percent, electric cooking 30 percent, electric heat pump 20 percent, at `ParityHarness.java:367, :371, :383`), then asserts consumed 16923.768896245 and produced 4797.0246915259695 MWh bit-exactly plus a balance closure; a second test builds the same model again inside a three-model sequence. So if that effect stopped converting houses the build would go red. What is missing is a test that can say what broke: nothing asserts the resulting count per heating type, nothing exercises the gas-burner, hybrid or district-heat types, and nothing drives the slider through the catalogue. The catalogue itself is untested outright — no test references it, so its apply, scenario-apply and serialization methods, and the two endpoints the main screen actually uses, are unguarded.

There are zero tests at HTTP level: no test names the server class, starts it, or issues a request, so the nine contexts are never exercised end to end and the error shape the client depends on is unchecked. The frontend has no test runner and no test files; its only check is type-checking.

On naming the port is mostly faithful. The engine keeps its type names and prefixes verbatim; the company and capacity-sharing catalogues keep AnyLogic control ids exactly, and the company catalogue even emits a field naming the source function each row stands for, asserted non-null by its test. The area-level slider catalogue is the exception: all 38 ids it defines (35 add sites, one inside a four-row loop) were renamed into new snake-case names and their labels rewritten, and the record has no field for the original id. A partial mapping does exist in code — 28 entries mapping each new slider id to the AnyLogic help-text key it came from (`InfoTexts.java:121-152`), plus four rows carrying the original control id in a comment (`SliderCatalog.java:169-170, :376, :426-428, :465`) — and every other row's comment names the source function with a file and line, so the rows are auditable against the original even where the control id is absent.

Two further naming deviations: two household district-heating controls are checkboxes in the source and are served as 0-to-100-percent sliders (`SliderCatalog.java:268-289`), a change of control type recorded nowhere; and the engine's own result-scope enum (four values matching exactly the four entity types the document is organised around) is used inside the engine but nowhere in the API, where the scope endpoint invents the strings "gc" and "node" and offers no route for the other two. One object literal in the app carries three names for one concept (`App.svelte:642`).

### Gaps

- No direct test of the heating-mix sliders: the residential anchor would notice a break but could not say which of the four types or which preset caused it, and three of the four types are never exercised.
- The area slider catalogue has no test at all, leaving the catalogue and values endpoints — the two the main screen uses — unguarded.
- There is no HTTP-level test: nothing checks that the server starts, what status codes it returns, the cross-origin preflight, or the error shape the client decodes.
- No test pins the results payload, so a renamed or dropped key in the largest response would be caught only by someone noticing a blank chart.
- Contract coverage is partial and indirect: two endpoints have their key names asserted through their catalogues, the other seven have nothing.
- The frontend has no tests and no runner, so nothing on the client side of the contract is checked beyond type-checking.
- All 38 area-level slider ids were renamed and the record has no field for the original id, so the mapping is partial (28 help-text keys plus four comments) and not machine-readable as a control-id map.
- Slider labels were rewritten as well, and inconsistently between rows.
- Two controls changed type from checkbox to percentage slider, recorded nowhere.
- The engine's result-scope enum is unused in the API, which invents untyped scope strings and reaches only two of the four entity types.

### Improvements

1. **Test the heating-mix sliders — the example the document names.** Load the residential dataset once, drive the catalogue's apply for each of the four household rows to a target percentage, and assert the resulting count per heating type against the rounded target, that the total number of heating systems is unchanged, that every converted connection received a heat asset, that the reader reports back what was set, and that zero, one hundred and back is stable; add one company-side case and one asserting that a blocked row is ignored. The bit-exact anchor already guards one of the three effects, so the value here is diagnosis and coverage of the other three types, on a 70-line verbatim port with two loops and rounding. Size: medium.
2. **An HTTP-level contract test that hits all nine endpoints.** Start the server on an ephemeral port against one dataset and assert, per endpoint, the status code, content type, cross-origin header, and the presence and type of the top-level keys the client reads, plus the negative cases the client relies on — unknown scope id gives 404, a one-id coop gives 400, a refused capacity-sharing write comes back as a structured refusal rather than a stack trace. Roughly 250 to 400 lines, no new dependencies. Size: medium.
3. **Give every area-level slider its original id back, as data.** Add a source-id component to the record defaulted to nothing so no call site breaks, fill it for all 38 rows from the original control ids, emit it alongside the id, and assert it is present and unique for every non-blocked row; optionally accept the source id as an alias so either name works on the wire. The document says not to introduce new terms for existing concepts and to keep the better name as a comment; the neighbouring catalogues kept the domain's names, and the existing help-text map plus four comments cover only part of the mapping. About 100 to 150 lines. Size: small.
4. **Type the scope parameter with the engine's own enum.** Parse the query parameter into the existing result-scope enum, accepting the legacy spellings for one release, switch on the enum, and extend it to cover the coop by delegating to the code the coop endpoint already uses; update the client and fold the three names in the scope literal down to one. Two lines of the document at once — use the domain's existing names, and do not use untyped strings for compile-time-known things — and the enum already carries exactly the four entity types. Size: small.
5. **Put a test runner in the frontend and pin the client contract.** Add a runner and a build step next to the type check, then test the client against a stubbed fetch: that each function builds the URL and method the server expects, that the capacity-sharing post turns a refusal into a structured result instead of throwing, and that the liveness probe returns false rather than propagating a network error; add a small file covering the hub state machine's transitions and its two-member minimum. The client is 135 lines every screen depends on, with no tests and no runner. Size: small.

## 14. Multiple engines, protobuf, event bus, PR-size discipline

**Status: partial — several engines really do live in one process, but keyed by two hardcoded areas that every browser shares; the compact binary format and the event bus are entirely absent; and the pull-request size guideline is not being met, which is the one item here that is a choice rather than a piece of work - card **A-49** on [[Auke's board]].**

### What the code does today

Multiple engines. The server holds several engines at once: a concurrent map keyed by dataset id (`CatalogServer.java:71`), filled lazily (`:781`) and never evicted, so both demo areas can be live models in one process. But the key is not a model id: it is a query parameter defaulting to "businesspark" (`:834`), resolved through a hardcoded two-case switch (`:787-799`) and advertised by a hand-written two-element list (`:136-137`). There is no create, destroy or list-instances call, and no model id anywhere in the backend or frontend. The state is process-global per dataset — scenario, applied values, company baselines and contracts (`:82-106`) are shared by every connected browser, guarded only by a lock on a four-thread pool (`:124`). Switching a business-park scenario discards and re-loads the whole model; a cold load is documented as roughly 7 to 16 seconds and recorded elsewhere at 13,314 ms and about 10.6 s. One process-wide static random stream in the compatibility layer (`Agent.java:19`) blocks true parallelism, and its own comment names the exposure. The frontend hardcodes the same two areas (`App.svelte:42-46`) even though the datasets endpoint exists and is used only as a liveness probe, so the problem is duplicated on both sides of the wire.

Compact binary format. Nothing binary exists and there is no content negotiation of any kind: the single response helper writes JSON with a fixed length, sets no encoding, and the server never reads a request header, so responses are not even compressed. The measured payload the idea targets is about 0.8 MB for the bulk results and about 0.25 MB per scope call (stated in `RapidRunSerializer.java:167-168`), with 1.1 MB in 257 ms for one dataset recorded separately. There are zero protocol-buffer classes on the backend classpath; kotlinx-serialization, by contrast, is already there via the Vallum fat jar (378 classes) and already used from Java in the loader. On the client, a protocol-buffer decoder is present transitively through the map library — irrelevant to this API, but the toolchain is not starting from zero.

Event bus. Absent. A search across all Java, JavaScript, TypeScript, Svelte and Kotlin sources finds no event-stream, no websocket, and no listener, observer, publish or subscribe construct in the server, results or app packages. The client does strict request-and-response and re-fetches only after the user acts, so a second viewer of the same shared model would never learn that anything changed. The one repeating timer in the frontend is the local sun animation, not polling.

Pull-request size. Commit granularity is fine: the twelve most recent commits touching non-vault files run 14, 295, 3400, 30, 7, 32, 33, 295, 161, 524, 2509 and 1232 changed lines, and the two large ones are dominated by generated artefacts (3,220 of 3,400 are two generated metadata files; 2,122 of 2,509 are a generated translation table), leaving hand-written source at 180 and 387 lines. Pull-request granularity — which is what the guideline actually constrains — is not:

| Merged pull request | Non-vault lines changed |
| --- | --- |
| #63 and #64 (same head) | 84,829 over 432 files |
| #41 | 28,291 |
| #48 | 12,587 |
| #34 | 6,448 |
| #55 | 1,805 |
| #40 | 1,749 |
| #38 | 1,558 |
| #25 | 1,410 |
| #50 | 1,343 |
| #37 | 1,105 |
| #15 | 1,041 |

Twelve pull-request numbers over the 1,000-line guideline, out of 47 merged. Two caveats belong with those figures: the largest was inflated because the default branch had been rewound, so the pull request carried its whole branch, and the current default branch does not contain that head, meaning the merge was subsequently unwound. Neither rescues the picture: the current working branch is 533 commits and 88,522 non-vault changed lines ahead of the default branch, so the next pull request off it is on track to be roughly 88 times the guideline. Opinion, marked as such: this is the item in this section most likely to cost a real teammate real time, because a reviewer cannot read a diff that GitHub refuses to render.

### Gaps

- No model id exists in any request: every endpoint takes a dataset string chosen from two compile-time cases, so the API cannot address a second instance of the same area, nor a model created at runtime.
- There is no create, list or destroy call for a model instance, and sessions are never evicted.
- Session state is shared by every connected browser, with no per-user identity anywhere.
- One process-wide random stream means two models cannot safely compute in parallel, and the per-dataset lock that hides this also prevents parallelism.
- No compact binary format exists, and neither does any content negotiation — responses are uncompressed and no request header is read.
- No event bus, no stream, no subscription endpoint, so a second viewer of a shared model is never told anything changed.
- Twelve merged pull requests exceed the 1,000-line guideline on non-vault code, the largest by roughly 85 times, and the outstanding branch is 88,522 non-vault lines ahead of the default branch.
- The dataset list is hardcoded on the client too, although an endpoint for it exists.

### Improvements

1. **Add a stream endpoint that publishes model events.** A per-session listener registry with a publish call and a tenth context streaming server-sent events, publishing from the five points that already exist (scenario loaded, settings changed, run started and finished, company and capacity-sharing writes), moving off the four-thread pool first because it cannot hold open subscriber threads, and adding a subscribe wrapper on the client so the app re-fetches when a run it did not cause finishes. The event bus has zero code today, this also satisfies the live-data section's stated preference for server-sent events, and the two-viewers case it enables is already half-true by accident because one mutable session is shared by all browsers. Size: small.
2. **Compress responses and measure the real bandwidth before deciding on a binary format.** Inspect the request's accepted encodings in the response helper and write through a compressing stream when gzip is offered, and add a test that serves the results for both datasets and records compressed and uncompressed byte counts so the number lives in the build rather than in a note. Compression on dense numeric JSON typically recovers most of what a binary format would, for roughly 30 lines instead of a schema toolchain, and it produces the baseline that makes the binary-format decision evidence-based. Size: small.
3. **Give models an explicit id and a registry.** A registry keyed by generated model id plus a declarative project table replacing the two-case switch and the hand-written list, with endpoints to list live instances, create and warm one, and destroy one, and a model parameter accepted on every endpoint with the dataset parameter kept as an alias so nothing breaks on the same commit; do the same on the client, which hardcodes the same two areas. The document says every request needs to specify a model id and that the service could hold multiple instances; today two users cannot get their own copy and two scenarios of one area cannot be compared side by side. Size: medium.
4. **Make the engine's random stream per-model.** Replace the static stream with one resolved from the owning model, seeded where the reset is called today, keeping the existing rollback switch and extending the order-independence test to build two models on two threads concurrently and assert both hit their anchors. The multiple-engines idea assumes models are independent; this static makes them not, and fixing it also removes the reason for the per-dataset lock. Size: medium.
5. **Split the outstanding branch into reviewable pull requests, and put a size check in the build.** Cut the 533-commit branch into changes a reviewer can actually read, and add a check that fails or warns when a pull request exceeds the guideline on non-vault, non-generated lines. The commit habit already matches the document; the pull-request habit does not, and one merged pull request touched 432 non-vault files at once. Size: small.

---

# A possible order of work

*This section is a **proposal**, not a plan and not a mandate. Nothing here has been started and no file was changed by this evaluation. The design document asks for focused pull requests of no more than about 1 000 lines each; these packages are grouped and ordered on that basis — dependencies first, value second.*

## The sequence at a glance

| # | Package | Size | Depends on |
|---|---|---|---|
| 1 | Get the working branch and main back into a reviewable relationship | too big as one change - must be split | nothing |
| 2 | Delete the parts of the API that nothing reads | small (under ~200 lines) | nothing |
| 3 | One error shape, and stop building JSON by hand | small (under ~200 lines) | nothing |
| 4 | Make a mistyped identifier fail loudly instead of silently | small (under ~200 lines) | nothing |
| 5 | Give the shared Kotlin module a server-side target and put the first data class in it | small (under ~200 lines) | nothing |
| 6 | Put a real calendar on the wire | small (under ~200 lines) | nothing (cleaner after "Give the shared Kotlin module a server-side target and put the first data class in it") |
| 7 | Type the client's transport layer | medium (~200-1000 lines) | One error shape, and stop building JSON by hand |
| 8 | Name the service layer and move the session out of the web server | too big as one change - must be split | Make a mistyped identifier fail loudly instead of silently |
| 9 | Separate changing a setting from running the year | medium (~200-1000 lines) | Name the service layer and move the session out of the web server |
| 10 | Give every run an identity, and keep the last few | small (under ~200 lines) | Separate changing a setting from running the year |
| 11 | Take the Dutch display text off the wire | medium (~200-1000 lines) | Delete the parts of the API that nothing reads; Type the client's transport layer |
| 12 | Flatten the catalogue from a screen layout into a list of settings | medium (~200-1000 lines) | Take the Dutch display text off the wire |
| 13 | Say what a value is, not which widget to draw — and give the domain its names back | medium (~200-1000 lines) | Give the shared Kotlin module a server-side target and put the first data class in it; Flatten the catalogue from a screen layout into a list of settings |
| 14 | Typed request bodies | medium (~200-1000 lines) | Give the shared Kotlin module a server-side target and put the first data class in it; Name the service layer and move the session out of the web server |
| 15 | The tests the design document asks for by name | medium (~200-1000 lines) | Name the service layer and move the session out of the web server |
| 16 | Port the results payload to data classes, one block at a time | too big as one change - must be split | Give the shared Kotlin module a server-side target and put the first data class in it; Name the service layer and move the session out of the web server; Give every run an identity, and keep the last few; The tests the design document asks for by name |
| 17 | Extension seams: unseal the server, register routes, register datasets | small (under ~200 lines) | Name the service layer and move the session out of the web server |
| 18 | Export: a file endpoint, and the series worth putting in it | too big as one change - must be split | Put a real calendar on the wire; Give every run an identity, and keep the last few |
| 19 | Live simulation: a clock first, then a stream | too big as one change - must be split | Name the service layer and move the session out of the web server; Extension seams: unseal the server, register routes, register datasets |
| 20 | Make two models genuinely independent | medium (~200-1000 lines) | nothing |
| 21 | Coops with an identity, then templated assets | too big as one change - must be split | Name the service layer and move the session out of the web server |
| 22 | Static and topology data through the API | too big as one change - must be split | nothing |
| 23 | Access levels, and being deployable behind a proxy | medium (~200-1000 lines) | nothing |

## The packages

### 1. Get the working branch and main back into a reviewable relationship

**Size: too big as one change - must be split. Depends on: nothing.**

Measured in the repository on 28 July 2026: the working branch is 533 commits ahead of the shared main branch and 0 behind, with 88,522 changed lines across 436 files outside the notes folder. Twelve already-merged pull requests are separately over the 1000-line guideline, the largest at 84,829 lines — and that one was later unwound, so main does not contain it. Pick one and do it: (a) a single reconciliation merge, explicitly labelled as not reviewable, after which the guideline applies to everything new; or (b) replay the branch onto main as themed slices. Either way, agree the rule out loud: the guideline is about pull requests, not commits. Commit sizes here are already fine (the last twelve run 14 to 3,400 lines, and the two large ones are mostly generated files).

**What it unblocks:** Every other package. A focused pull request of about 1000 lines cannot exist while the base it is measured against is 88,522 lines away.

### 2. Delete the parts of the API that nothing reads

**Size: small (under ~200 lines). Depends on: nothing.**

Remove the three chart-visibility lists and the map-button list from the project settings block (1,067 bytes on every catalogue request; a repo-wide search finds no frontend file that reads them — the chart set already lives in results.ts and the button set in overlays.ts), keeping only the four time fields and renaming the block to something honest. Drop the now-unused parameter from the overlay loader. Drop the layout coordinate (week / weekend / none column) from the capacity-sharing endpoint and let the pop-up derive its two columns from the frontend's own control table, which already carries a row per control id. Roughly 60 lines deleted, no behaviour change, provable by search.

**What it unblocks:** Nothing technically. It is the cheapest proof that the direction is real, and it shrinks what packages 11 and 12 have to move.

### 3. One error shape, and stop building JSON by hand

**Size: small (under ~200 lines). Depends on: nothing.**

Add one small error type (a closed set of kinds — guard, capacity, input, not-found, server — plus a message) and route all 13 hand-concatenated JSON strings in the web server through it. One of those pastes the caller's own action value into a JSON string literal without escaping, so a caller can currently make the server emit malformed JSON. About 150 lines; this is the only place in the codebase where JSON is assembled character by character.

**What it unblocks:** Package 7 — the typed client can then declare one error shape instead of guessing per endpoint. The frontend already depends on that shape existing.

### 4. Make a mistyped identifier fail loudly instead of silently

**Size: small (under ~200 lines). Depends on: nothing.**

Applying settings currently ignores any control id it does not recognise — its own documentation says so — and the server then echoes the whole request body back as "applied", so a misspelling reports success and changes nothing. Have the apply step return the ids it actually applied (the company screen's equivalent already does) and answer with applied and ignored lists. Same for the two request parameters that quietly default rather than reject. On the client, remove the hardcoded fallbacks in the capacity-sharing pop-up and the hub contract builder, where a mistyped id currently produces a plausible wrong contract with no error at either end.

**What it unblocks:** Every later rename. Packages 11, 12 and 13 all change identifiers, and this is what makes a missed rename visible instead of a silently unchanged model.

### 5. Give the shared Kotlin module a server-side target and put the first data class in it

**Size: small (under ~200 lines). Depends on: nothing.**

The shared module is browser-only today, holds nothing but setup scaffolding, and the Java backend does not depend on it — so there is currently nowhere a shared data class could live. Add a server-side (JVM) target, add the serialization plugin to the version catalogue, add the JSON library, and make the backend depend on the module. Then convert the smallest endpoint (the two-field dataset list) to a shared data class. Watch the classpath while doing it: the vendored Vallum jar already carries 378 serialization classes and 839 coroutine classes, and the loader already decodes a fixture with them, so pin or exclude to avoid two copies. This is smaller than a source-level reading suggests — the libraries are already resolved and proven to work in this build; what is missing is the compiler plugin and the target.

**What it unblocks:** Packages 13, 14, 16 and the typed half of 19. None of them can start until a shared data class has somewhere to live.

### 6. Put a real calendar on the wire

**Size: small (under ~200 lines). Depends on: nothing (cleaner after "Give the shared Kotlin module a server-side target and put the first data class in it").**

The only time information the API sends is a step size, a start and end hour and a step count; every series is a bare array whose meaning is its position times the step. Three frontend files independently reinvent the calendar from that — one hardcodes the simulation year, the hours in a year, the step and the European daylight-saving rule; one hardcodes which weekday 1 January falls on; one hardcodes the days per month. The engine already computes both missing values and simply never sends them. Send a start instant, a step duration and a time zone, then delete the three client-side guesses. In the same package, replace the one date that does cross — a pre-rendered Dutch sentence — with a machine-readable instant, a peak kind and a value, moving the wording into the frontend's bilingual table.

**What it unblocks:** Package 18 (an export needs real timestamps). It also removes a class of silent wrongness: a changed start year or a leap year currently mislabels every chart with nothing to catch it.

### 7. Type the client's transport layer

**Size: medium (~200-1000 lines). Depends on: One error shape, and stop building JSON by hand.**

The API client is 135 lines of plain JavaScript with 11 exported functions, none with a declared return type, and JavaScript type-checking is switched off — so every response reaches the app untyped. The largest consumer (1,697 lines) is also plain JavaScript. Rename the client to TypeScript, declare a return type per function, gather the roughly 45 payload shapes that already exist by hand into one types file, turn checking on, and convert the main component. Expect fallout concentrated in the two unchecked files; 22 of the 36 components are already typed, and the label-key and filter-id families already show the pattern working.

**What it unblocks:** Packages 11 through 16. After this a renamed server field is a build failure instead of a blank chart — which is what makes every later payload change safe to review.

### 8. Name the service layer and move the session out of the web server

**Size: too big as one change - must be split. Depends on: Make a mistyped identifier fail loudly instead of silently.**

Nothing sits between the web server and the engine as a named, overridable object, so the HTTP class holds the session (model, catalogue, selected scenario, applied values, company baselines, contracts, the per-dataset lock) plus about 268 lines of domain work: dataset resolution and loading, the capacity-sharing sequence, trip-config decoding, and map geometry including a database read and a point-in-polygon test. Create the service package with one method per use case and leave handlers doing parse, call, serialize. Two related moves belong here: the results formatter currently creates and deletes an energy-coop agent mid-serialization, which is domain work in a formatting class; and the fourteen classes that already occupy the middle position (about 7,500 lines across three packages) are every one of them final and implement no interface, so nothing can be overridden. Unseal them, and add a boundary test that goes red when a layer is skipped — the web server's own documentation already claims an invariant that the code breaks, and nothing noticed.

**What it unblocks:** Packages 9, 14, 15, 16, 17, 19, 21 — and it is the keystone for extensibility, because the design document's mechanism is "override the service method" and there is no service method. Smaller than it sounds: the logic exists and is already grouped by concern; this is a move-and-unseal, not a rewrite.

### 9. Separate changing a setting from running the year

**Size: medium (~200-1000 lines). Depends on: Name the service layer and move the session out of the web server.**

The one behaviour that flatly contradicts the design document. Moving any slider on the main screen schedules a full-year recalculation 220 ms later — nobody decides, the timer does — and all three writing endpoints end in a run whatever the request contained. Split them: writing endpoints apply and return a short acknowledgement with a "results are stale" flag; a new run endpoint runs and returns a run id plus a few headline totals. On the client, lift the queue-then-press-run pattern that already ships twice (the single-company screen, and the energy-hub pop-up which has had it since 25 July) into a shared module and use it on the main screen, deleting the timer. The scenario picker stays as it is, because choosing a scenario is a deliberate act.

**What it unblocks:** Package 10. It also removes the case where three slider moves cost three full-year runs and two are thrown away, and it moves the rule from one component's discipline into the API, where the next screen cannot reintroduce it.

### 10. Give every run an identity, and keep the last few

**Size: small (under ~200 lines). Depends on: Separate changing a setting from running the year.**

Nothing carries a run id, the server keeps no finished run, and comparison exists only as a browser-memory map of headline numbers against the baseline scenario — lost on reload, and never covering a series or a per-connection value. Mint a run id per run, let the reading endpoints take an optional run parameter defaulting to the newest, add a list endpoint, and keep about five already-serialized payloads per session with the oldest evicted. Store the serialized text, not a second copy of the engine's result object. Note the engine has its own previous-run field, but the flag that fills it is declared and never assigned anywhere, so it is dead code, not a starting point.

**What it unblocks:** Package 18 (an export has to know which run it is exporting) and any comparison beyond headline scalars.

### 11. Take the Dutch display text off the wire

**Size: medium (~200-1000 lines). Depends on: Delete the parts of the API that nothing reads; Type the client's transport layer.**

78% of the catalogue payload is help text. Measured: the business-park catalogue is 24,650 bytes, of which 19,134 is a block of 60 Dutch help paragraphs sent identically to both areas — of which that area's sliders reference 8 and the residential area's 26. Drop the label from each control, drop the help block, delete the 172-line Java file holding it, and add roughly 37 label rows and 60 help rows to the frontend's bilingual table (already 1,096 rows with compile-checked keys), with the three control components calling the translation function instead of printing the server's Dutch. Same for the seven source labels on the capacity-sharing endpoint, where the pop-up already prefers its own key. Payload drops to roughly 5,000 bytes.

**What it unblocks:** Package 12. It also fixes a shipped defect on its own: the Dutch/English switch currently translates no slider name, no group name and no scenario name (tab names are already handled by a frontend registry, so those three are done).

### 12. Flatten the catalogue from a screen layout into a list of settings

**Size: medium (~200-1000 lines). Depends on: Take the Dutch display text off the wire.**

The catalogue is served as tabs containing groups containing sliders, so the server decides which screen a control sits on and in what order, out of a hardcoded 9-row table in Java that also carries both sets of Dutch display names. Replace it with a flat list of settings and move the layout table into a frontend registry beside the four that already exist (map overlays 329 lines, connection filters 500, results charts 247, hub controls 254). The company screen is the proof this is the right shape: it already ignores all 8 server groups in favour of its own registry, and its code comment explains why. The control panel already builds a flat map internally, so it gains a grouping step rather than losing one.

**What it unblocks:** Package 13.

### 13. Say what a value is, not which widget to draw — and give the domain its names back

**Size: medium (~200-1000 lines). Depends on: Give the shared Kotlin module a server-side target and put the first data class in it; Flatten the catalogue from a screen layout into a list of settings.**

Controls carry a field that names a widget (slider, checkbox, radio, combo, button, editbox, composite): both an untyped string and an instruction to the screen. Replace it with a declared value type — a fraction or percentage, a capacity in kW, an area, an energy amount, a listed choice with typed options, a yes/no — as a sealed class in the shared module, and let the client pick the control. Fold two naming fixes in: record each area-level slider's original AnyLogic control id as data (all 38 were renamed to new snake_case names and the record has no field for the old one; a partial mapping survives only inside the help-text table and four comments), and take the scope parameter from the engine's own four-value scope enum instead of the invented strings "gc" and "node" — which would also give the two scopes that endpoint cannot currently reach a route.

**What it unblocks:** Safe extension: a downstream project can then add a value type without inventing a widget name.

### 14. Typed request bodies

**Size: medium (~200-1000 lines). Depends on: Give the shared Kotlin module a server-side target and put the first data class in it; Name the service layer and move the session out of the web server.**

Every request body is parsed into an untyped map and handlers pull keys out and cast, so a mistyped field is a runtime cast error rather than a build error. Replace that with one shared request class per endpoint, decoded leniently so unknown keys do not break older clients. Shippable one endpoint at a time; each endpoint is well under the guideline.

**What it unblocks:** Package 15's contract test can then assert against declared shapes rather than string keys.

### 15. The tests the design document asks for by name

**Size: medium (~200-1000 lines). Depends on: Name the service layer and move the session out of the web server.**

Three additions. (a) The heating-mix sliders, the document's own worked example — and be honest about the starting point: it is not untested, the residential parity anchor drives one of the four household percentages across every house and pins the result to the last decimal. What is missing is anything that asserts the resulting count per heating type, anything exercising the other three types, and any test at all referencing the area-level catalogue. So: direct count assertions, stability across 0 then 100 then 0, and the blocked row being ignored. The value is diagnosis — today the anchor would go red but could not say which of three presets broke. (b) An HTTP-level contract test: start the server on a free port and assert status, content type and top-level keys for every endpoint, plus the refusal cases the client depends on. There is no HTTP test of any kind. (c) A test runner in the frontend, which has none, with first tests over the API client and the hub state machine.

**What it unblocks:** Package 16, which is a large mechanical rewrite of a 1,467-line file with 87 distinct hand-written key names and nothing currently pinning its output.

### 16. Port the results payload to data classes, one block at a time

**Size: too big as one change - must be split. Depends on: Give the shared Kotlin module a server-side target and put the first data class in it; Name the service layer and move the session out of the web server; Give every run an identity, and keep the last few; The tests the design document asks for by name.**

The results document is 1,030,981 bytes built as a hand-filled map — 151 put-with-a-string-key calls, 87 distinct keys in one file — with nothing on either side checking that the names still match the roughly 45 hand-written TypeScript mirrors. Declare it as shared data classes with an open base class, so a downstream project can add a field by subclassing. One block per pull request: headline numbers and time parameters, then load curves, batteries, CO2, costs, asset flows, the two concentration measures, and finally the per-connection and per-node summaries. Keep the old path alive behind a flag until the last block lands so the client never sees a half-migrated payload. Two known drifts to fix on the way: the asset-flow category list has 22 members and the frontend labels 19, so three silently fall back to raw internal names; and the connection type on the wire is a Java class name, so a class rename changes the contract without anyone editing the API.

**What it unblocks:** The document's extensibility ask, which a hand-filled map cannot express at all.

### 17. Extension seams: unseal the server, register routes, register datasets

**Size: small (under ~200 lines). Depends on: Name the service layer and move the session out of the web server.**

The web server class is final, all nine routes are literals inside its start method, every handler is private, and the two runnable areas are a two-case switch plus a hand-written two-element list — duplicated on the frontend, which hardcodes the same two areas even though the endpoint exists. Drop the final, turn routes into a table a caller can add to before starting, make handlers overridable, and replace the switch with a dataset registry the caller fills, with the default area a constructor argument. One thing worth stating so it is not used as an argument: the database paths here are repository-relative, not machine-specific, so that is not the argument for this change — the argument is that project identity is hardcoded in a private method of shared code.

**What it unblocks:** A second project standing up this server with its own areas without editing shared code; also the live-simulation routes in package 19.

### 18. Export: a file endpoint, and the series worth putting in it

**Size: too big as one change - must be split. Depends on: Put a real calendar on the wire; Give every run an identity, and keep the last few.**

There is no export on the server at all: nine endpoints, one response helper that always writes JSON with no attachment header, and no spreadsheet library anywhere. What the product has is three browser-built CSV downloads and a chart image. Four slices: (a) compress responses and record the before/after byte counts in a test — the payload goes over the wire uncompressed today and the server inspects no request headers at all, and this is what turns the "do we need a binary format" question into an evidence-based one; (b) a streaming CSV export endpoint; (c) serve the per-device series behind an explicit flag, because today they cross only as year totals and an export would otherwise have almost nothing to write; (d) the spreadsheet format behind the same route. Smaller than it looks: a full-year per-scope series producer already exists and is simply not routed to HTTP.

**What it unblocks:** The document's export use case, which currently has zero server-side code.

### 19. Live simulation: a clock first, then a stream

**Size: too big as one change - must be split. Depends on: Name the service layer and move the session out of the web server; Extension seams: unseal the server, register routes, register datasets.**

Nothing streams and nothing can be paused. The single-step engine method is fully ported, complete, and has zero callers; the live data buffers exist on the model, connections, nodes and coops and are never filled; the only method named pause is an empty stub; and the play button moves the sun over an already-computed year, driving the map lighting and an on-screen clock that shows a simulated time and a step number — which is why users read it as a running model. Four slices: (a) a clock thread per session calling the existing single-step method, with play, pause, step and speed plus a pollable state endpoint — demonstrable on its own before any streaming exists; (b) replace the fixed four-thread pool first, because four open streams would deadlock the whole API, then add the event-stream endpoint per entity type; (c) the browser side, with the play button driving the model instead of a local timer; (d) weather — ambient temperature exists in the engine and reaches no endpoint, while wind speed does not exist at all, only a production fraction, so state that gap rather than dress a 0-to-1 fraction up as metres per second.

**What it unblocks:** The settings rule's other half — "changing a setting should influence the live simulation" currently has nothing to influence.

### 20. Make two models genuinely independent

**Size: medium (~200-1000 lines). Depends on: nothing.**

The AnyLogic compatibility layer holds one process-wide random number stream that every model draws from. Be careful with the justification: the 0.35% spread recorded in the build file is the sequential load-order effect, which is already fixed by resetting the stream per load and is regression-tested; the remaining exposure is concurrent draws, and the code's own comment marks it read-from-the-code, never measured. Make the stream per-model, resolved from the owner chain, keep the existing reset switch as a rollback, and extend the order-independence test to build two models on two threads and assert both still hit their anchors.

**What it unblocks:** Two loaded models computing at the same time, and it removes the reason the server serializes all work per area behind one lock. Independent of everything else — schedule it whenever there is capacity.

### 21. Coops with an identity, then templated assets

**Size: too big as one change - must be split. Depends on: Name the service layer and move the session out of the web server.**

The coop endpoint really does create an energy-coop agent — and deletes it in a finally block in the same request, so it has no id, no list, no settings, and is absent from the next run; the client resends the whole member list on every read. Three slices: (a) a coops resource with create, list, read, change-members and delete, stored on the session and cleared where contracts are already cleared, plus a guard on one silent write — the read-only coop call deactivates a member battery whose peak-shaving target is the coop, latent today because neither demo has such a battery; (b) an asset-template catalogue over the two creators that already work at runtime (rooftop solar, and a connection battery that really is created when the connection has none), which today are reachable only as anonymous per-connection sliders; (c) the piece with no code at all — creating a grid connection at runtime, which is what a stand-alone solar park, wind farm or grid battery needs, and which the catalogue already names as the reason those terms are hardcoded to zero. Slice (c) is itself two or three pull requests: the engine primitive with a test, the three builders, the endpoint wiring.

**What it unblocks:** The four-entity symmetry the document is organised around — the coop is the entity that currently cannot hold results, settings or an identity.

### 22. Static and topology data through the API

**Size: too big as one change - must be split. Depends on: nothing.**

The map's geometry is split in two. The engine serves nodes, connections, building outlines and neighbourhood areas. Everything else — 4.64 MB of building footprints, grid lines, supply areas, chargers, congestion, outages and 3D roof meshes — is hand-committed files the frontend fetches from its own folder, with no generator in this repository for most of them. The sharpest case: the cable network is read from the project database (125 and 177 rows with type, voltage and geometry), stored in memory, and read by nothing, while the map draws 646 and 249 line segments from an externally reconstructed file — so the drawn grid and the simulated grid can disagree and nothing would catch it. Three slices: serve cables from the engine and point the map at them; a manifest endpoint for the remaining layers carrying feature counts, source and licence; re-point the two snapshot generators that already exist (they write to a different folder than the one the frontend reads, which is why the offline copies drift) and fail the build when a snapshot has drifted.

**What it unblocks:** A second project supplying its own map layers without forking the frontend build.

### 23. Access levels, and being deployable behind a proxy

**Size: medium (~200-1000 lines). Depends on: nothing.**

Two halves, one pull request each. First: the three-level per-connection access system (full, specified, public-only) exists only in the original AnyLogic project and in notes — the enum is not ported, the field that would carry it is written and read by nothing, and the flag the API serves for it is the literal false. The consequence today is concrete: the company endpoint hands any caller any connection's street address and owner name, and the residential dataset is address-level personal data. Port the enum, hold an access descriptor on the session, and filter at exactly three places (address and owner, the per-connection geometry list, the per-connection detail read), defaulting to full access so both demos behave exactly as now. Second: the design document says authentication is the reverse proxy's job, but nothing here can sit behind one — the client hardcodes an absolute localhost address, the server binds every network interface and answers every request with a wildcard cross-origin header (its own documentation warns about this), and the repository has no proxy config, no container file and no same-origin path. Make the client base relative with a development proxy, bind loopback by default, make the cross-origin header configurable, and add one proxy config file.

**What it unblocks:** Any deployment that is not a laptop. Independent of everything else; the privacy half is worth pulling earlier than its position suggests.

## Caveats on the sequence

**Sequencing risk that dominates all others.** Package 1 is not housekeeping. Measured in the repository on 28 July 2026: the working branch is 533 commits ahead of the shared main branch and 0 behind, 88,522 changed lines across 436 files outside the notes folder. Until that is resolved, "a focused pull request of about 1000 lines" is not a shape that can exist here — every pull request off this branch inherits the backlog as its base. Twelve already-merged pull requests also broke the guideline, the largest at 84,829 lines, so this is a pattern rather than one accident. Commit granularity, by contrast, is already good; the guideline is about pull requests and should be stated that way.

**Which packages are honestly too big.** Six are marked as too big to ship whole. Package 8 (service layer) is two: the service class plus session and dataset lifecycle and the read handlers, then the writing handlers plus the boundary test. Package 16 (results data classes) is eight, one payload block each, with the old path alive behind a flag until the last lands — this is the single largest mechanical change in the plan, touching a 1,467-line file with 87 hand-written key names, which is exactly why package 15 (tests) sits in front of it. Package 18 is four, package 19 is four, package 21 is three plus a sub-split, package 22 is three. Package 1 is a decision, not a split — it may not be retroactively splittable at all, and pretending otherwise would waste days.

**Two packages are smaller than they first look.** Package 5: the serialization and coroutine libraries are already on the backend's classpath via a vendored jar (378 and 839 classes), and the loader already decodes a fixture with them — what is missing is a compiler plugin and a target, not a dependency migration. Package 8: fourteen classes totalling about 7,500 lines already occupy the middle position with written boundaries; the work is naming, unsealing and moving about 268 lines out of the HTTP class, not writing a layer from scratch.

**Where the user-visible defects are.** Two of the fourteen asks came back as flat contradictions, and both are addressed early relative to their dependencies: the automatic recalculation on every slider move (package 9) and the server deciding what the screen looks like (packages 2, 11, 12). Package 11 fixes a defect that is shipped right now — the Dutch/English switch translates no slider, group or scenario name. Package 23's first half is a live privacy exposure, not a design nicety; its dependency-free position means it can be pulled forward on judgement.

**Numbers that are not measurements.** The widely quoted "a full run takes 11.2 seconds" is a source-code comment and a user-facing string, not something measured with a commit named. The concurrency hazard behind package 20 is likewise marked in the code itself as read from the code, never measured; the 0.35% figure that gets attached to it is the sequential load-order effect, which was already fixed and is regression-tested. Do not let either number carry weight in a review it cannot support.

**The cheap referee.** Everything except packages 20 and 21c should leave engine behaviour untouched, which means the existing parity anchors (bit-exact consumed and produced totals for both demo areas) are a free pass/fail on almost every package here. Any package that moves an anchor and was not supposed to has a bug, and that is worth stating in each pull request body.

**Standing caveat.** This is a proposal and a sequence, not a mandate to start. Nothing above has been executed and no file has been changed by this analysis; the branch measurement was read-only.



---

## What this evaluation did not check

Stated so nobody reads more into it than is there.

- **No server was started for most of the reading.** The byte sizes marked as read off the running server were taken on 28 July 2026 at `localhost:8080`; everything else comes from the committed source, so a number that depends on runtime behaviour is only as good as the code path it was read from.
- **The engine physics was not judged.** The design document is about the connection between engine and screens; whether the simulation itself is right is the parity work, which was signed off on 25 July 2026 and is not reopened here.
- **Nothing was measured for speed.** The eleven-second full-year run that appears in several places is a figure written in a source comment and in a sentence shown to users, not a measurement made for this note. It is repeated here as a claim, not as evidence.
- **The original AnyLogic project was not opened.** Where this note says something was not ported, that means it is not in this repository — the specification of what it should do still has to come from the original, and for the three access levels it explicitly does.
- **The frontend was not exercised in a browser.** Findings about the screens are read from source, not clicked.
