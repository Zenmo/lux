# Kotlin middleware — Track K research

*Status: **research complete, decision open.** Written 25 July 2026 (marathon day 1) by the Track K session, against working tree `8604ec7`. Question: Auke's Q0. Plan: [[Marathon 25-26 July and week plan]] §Track K. Strategy: [[Strategy - LUX v2]] §The architecture direction. Every number below is measured on this machine or read off the GitHub API — the measurement log is at the end and every step is reproducible.*

**The question (Auke, verbatim):** *"Erik's idea for the UI is to have a Kotlin interface that the Java coders can easily read and manipulate sitting in between the Java engine and the Svelte+typescript front end. What do you think of this design pattern? Research it deeply… so we can decide how to implement it this weekend or whether we implement it after the weekend."*

---

## Answer in one paragraph

The pattern is sound and it is **not new to Zenmo — it is already in production**, in `lux-data-portal`, where Kotlin Multiplatform modules (`zummon`, `joshi`) are consumed simultaneously as JVM jars by the Ktor server, by the ORM, and by the AnyLogic-side client, **and** as generated-`.d.ts` npm packages by a React/TypeScript frontend. Erik wrote 302 of that repo's 394 commits. One of those very jars — `vallum-main-863-c779e37-all.jar`, 28.5 MB — is **already on lux2's Java classpath today** and lux2's Java loader already calls Kotlin across 43 lines in 3 files. So Kotlin in lux2 is not a proposal; it is an existing fact whose surface someone proposes to enlarge. Against that, three measured cautions. **(1)** lux2's `:shared` module is **45 lines of Kotlin Multiplatform wizard template** — `Greeting.kt`, "Hello, Chrome!" — untouched since Erik's first commit, with **no `jvm()` target declared**, so as configured the Java engine *cannot even depend on it*. Nothing exists to build on; the cost is the cost of writing it. **(2)** The typed contract is real but **bounded**: I built the module and measured the generated TypeScript. `@JsExport` data classes come out as TS *classes*, and a plain `fetch().json()` result **does not type-check against them** (`error TS2739: missing copy, hashCode, equals` under tsc 5.9.3 strict) — Kotlin 2.4.0's new `@JsNoRuntime` fixes this, but only for *interfaces*, not data classes. Worse, non-exportable types **degrade silently to `any` behind a mere warning**, so a "typed contract" can quietly evaporate while both compilers stay green. You gain **name-level agreement enforced by the compiler** — rename a field in Kotlin and every TS use site goes red — which is worth a lot against lux2's **~193 hand-copied string literals** and **112 hand-written mirror fields**. You do **not** gain runtime validation. **(3)** Ate's diagram (#13) puts the state-holding service layer in the **Java** column and gives Kotlin exactly one box: the JSON translator — so the Erik/Ate gap is narrower than it looks, and it is about the *service* layer, not the contract. **The decisive number is this: lux2 has no DTO classes at all — `RapidRunSerializer` assembles 81 JSON keys by hand into `LinkedHashMap`s. Every route to a typed contract, Kotlin or not, must first write those types. Once that cost is being paid, KMP's marginal extra cost is small, and it is the only option where one declaration is the type on both sides instead of a generated copy that can drift. Recommendation: adopt the contract half (DTOs), defer the state half, and do neither this weekend.** Details in §8.

---

## 1. What is actually there today

### 1a. The `:shared` module — scaffolded, empty, and JS-only

| Fact | Measured value |
|---|---|
| Kotlin files | **5** |
| Kotlin lines, total | **45** (`Greeting.kt` 11, `GreetingUtil.kt` 3, `Platform.kt` 6, `SharedLogicCommonTest.kt` 11, `Platform.js.kt` 14) |
| `build.gradle.kts` | 33 lines |
| Domain types | **0** |
| Content | The Kotlin Multiplatform wizard template verbatim: `Greeting().greet()` returns `"Hello, Chrome!"` by sniffing the browser user-agent |
| Targets declared | **`js` only.** No `jvm()`, no `wasmJs` |
| Last modified | Commit `ed7021e`, Erik van Velzen, **23 July 09:36** — the repo's first commit. Never touched since |
| lux2 Kotlin, per GitHub's language stats | **987 bytes** |
| Frontend references to `sharedLogic` | **0** (also 0 for `energy.lux`, `Greeting`, `developmentLibrary`) |
| npm workspace #2 (`backend/shared/build/dist/js/developmentLibrary`) | **Did not exist on disk** before this research session built it; `node_modules` held one workspace link (`lux-frontend`) |

**This must never be described to anyone as "the skeleton already exists".** It is a `File > New > Kotlin Multiplatform` output with a package rename. Erik's README calls it *"Kotlin dataclasses to share between the Java backend and JavaScript frontend"* — that is a statement of **intent**, and the intent is the whole of what is there.

The `js`-only target is the sharpest single fact. A Gradle module that declares only `js` produces no JVM artifact. `:merged` (plain `id("java")`) **cannot depend on `:shared` as it stands**. Whatever the middle layer becomes, step one is adding `jvm()` — one line, but it proves the module was scaffolded as a *frontend* helper, not as a middle layer.

### 1b. The current Java interface layer — the thing that would be wrapped or rewritten

| File | Lines | Surface |
|---|---|---|
| `backend\merged\src\main\java\energy\lux\server\CatalogServer.java` | **444** | 1 public class, 1 private nested `ModelSession` (22 lines), **7 endpoints**, 8 method+path combinations |
| `backend\merged\src\main\java\energy\lux\catalog\SliderCatalog.java` | **1,024** | `forProject`, `toMap`, `applyValues`, `applyScenario`, `scenarios` + 40 private helpers; **29 `SliderDef` rows** |
| `backend\merged\src\main\java\energy\lux\catalog\SliderEffects.java` | **1,062** | ~20 static effect functions — **ported engine physics, bug-for-bug** |
| `backend\merged\src\main\java\energy\lux\catalog\SliderDef.java` | 73 | 1 record, 14 components, 2 functional interfaces (`Reader`, `Effect`) |
| `backend\merged\src\main\java\energy\lux\catalog\SliderKind.java` | 20 | 5 enum constants |
| `backend\merged\src\main\java\energy\lux\results\RapidRunSerializer.java` | **1,300** | 6 public methods, **81 distinct JSON keys** emitted |
| **Interface layer total** | **3,923** in 6 files | |

For scale: `:merged` is **243 Java files / 37,843 lines**, of which `model` is **210 files / 25,186 lines**. The interface layer is **10.4% of the backend's Java lines** — and `SliderEffects` (1,062 of those 3,923) is *engine physics that must not move at all*.

`CatalogServer.java` splits like this:

| Section | Lines | Would move to a middle layer? |
|---|---|---|
| Header + javadoc + imports (1–52) | 52 | rewritten |
| Class, fields, `ModelSession`, `start()` (53–109) | 57 | **yes — this is the state layer** |
| 7 handlers (110–322) | 213 | **yes** |
| Payload assembly + session loading (324–382) | 59 | **yes** |
| Hand-rolled HTTP plumbing: `queryParams`, `preflight`, `cors`, `sendError`, `sendJson`, `readJsonBody` (384–444) | 61 | **deleted** — Ktor/Javalin gives this for free |

Churn since the repo started: **2 commits** touch `catalog/` or `server/`. This code is not moving under anyone's feet.

**Endpoints (`CatalogServer.java:97–103`):** `/catalog` · `/values` · `/results` · `/scope` · `/coop` · `/geo` · `/datasets`.

### 1c. The frontend side of the contract — where the pain actually is

| Fact | Measured value |
|---|---|
| Frontend code | **27 files, 4,493 lines** (17 `.svelte` / 3,485 · 5 `.ts` / 791 · 5 `.js` / 217) |
| API client | **`frontend\src\lib\api.js` — 59 lines, plain JavaScript**, 1 `fetch()` site, 6 exported functions covering 6 of the 7 endpoints (`/coop` has 0 consumers) |
| Hand-written types mirroring Java shapes | **33 named types, ~170 lines, 112 field declarations** — in `charts.ts` (20), `ScopePanel.svelte` (6), `ResultsPanel.svelte` (3) |
| String literals duplicating Java names | **~193** — enum constant names (61), payload field names (40), the `'Totaal'` sentinel (39), scope discriminators (16), query params (8), endpoint paths (6), scenario labels (4)… |
| Of 99 JSON keys the backend emits, how many appear verbatim in frontend source | **84 (85%)** |
| `tsconfig.json` | `"strict": true` — **but `"allowJs": true, "checkJs": false`** |
| Effective type-checking at the HTTP boundary | **Zero.** `api.js` is unchecked JS; `json()` returns `r.json()`, so all 6 exports infer as `Promise<any>`. Every `(d: GcDetail) =>` at a call site is an unverified assertion |
| `svelte-check` in CI | **No.** `.github\workflows\ci.yml` runs `:merged:compileJava :merged:test` only |
| Frontend tests | **0** |

**Renaming a Java field today produces a silent `undefined` in the browser, not a build error.** That is the concrete problem a typed contract solves.

**One counter-example, and it matters:** all **29** slider ids (`household_heat_pump_pct`, `large_scale_wind_mw`, …) appear **0 times** in the frontend. `ControlPanel.svelte` renders tabs → groups → sliders entirely from `/catalog`. The slider subsystem is *already* a self-describing contract with zero coupling. That is the existing in-repo proof that data-driven beats typed-duplication — and it was achieved with **no Kotlin at all**, by making the payload describe itself.

### 1d. Kotlin is already in lux2's build — and already called from Java

`backend\merged\build.gradle.kts` contains:

```kotlin
implementation(files("libs/vallum-main-863-c779e37-all.jar"))
```

That jar is **28,555,363 bytes**, and it is Kotlin: it carries `META-INF/vallum.kotlin_module`, `META-INF/zummon.kotlin_module`, and `*$$serializer.class` classes from kotlinx.serialization. **43 lines across 3 Java files** reference `com.zenmo.*` (`HeadlessLoader.java` 37, `ZeroDatabase.java` 4, `SurveyProvider.java` 2).

`backend\merged\src\main\java\energy\lux\loader\SurveyProvider.java` is a working, in-repo demonstration of Java→Kotlin interop — and of its friction, in four lines:

```java
Json json = JsonDecodeSettingsKt.getJsonDecoder();          // top-level property -> "…Kt" class + getter
KSerializer<Survey> surveySer = Survey.Companion.serializer();   // companion object, explicit .Companion
KSerializer<List<Survey>> listSer = BuiltinSerializersKt.ListSerializer(surveySer);  // top-level function
List<Survey> surveys = json.decodeFromString(listSer, content);
```

and `HeadlessLoader.java:1596` has to write `com.zenmo.zummon.companysurvey.GridConnection vallumGC` fully qualified, because the Kotlin type name collides with `energy.lux.model.GridConnection`.

**Verdict on "can the Java coders read it":** yes — for *data classes accessed through getters* (`vallumGC.getPandIds()`, `pand.getBouwjaar()`), which is 39 of those 43 lines and is indistinguishable from calling a Java bean. The 4 awkward lines are all at the *serialization* seam (`FooKt.`, `.Companion.`), i.e. exactly where a middle layer would live. That is a fair preview: the DTOs will read fine from Java; the plumbing around them will read like the snippet above unless it is annotated (`@JvmStatic`, `@JvmOverloads`, `@JvmName`) — which is a Kotlin-author discipline, not a Java-reader problem.

### 1e. Prior art at Zenmo — the decisive evidence

| Fact | Measured value |
|---|---|
| Zenmo repos | **139**; 10 primarily Kotlin, 17 Java, 10 Python (81 have no detected language — AnyLogic `.alp`/data repos) |
| Bytes | Kotlin **1,530,814** · Java **18,255,212** · TypeScript **1,155,319** — but **~96% of the Java (17.5 MB) is AnyLogic-generated model export**. Excluding it, **Kotlin is the largest hand-written language in the organisation** |
| KMP (`kotlin("multiplatform")`) in use | **4 repos, 7 modules** — `lux-data-portal` (`zummon`, `joshi`), `lux-website` (`shared`, `site`), `protected-pages`, `Coco` |
| `generateTypeScriptDefinitions()` in use | **3 modules** + lux2's `shared` |
| `@JsExport` | **4 repos, 20+ files** |
| `vallum` and `zorm` | **Not repos** — Gradle modules inside the public `Zenmo/lux-data-portal`. `vallum` is a Ktor **client** (3 Kotlin files) with a `backward-compatibility-test.sh` pinning old jars against the current server. `zorm` is Kotlin + JetBrains Exposed, published so AnyLogic can call it |
| The Kotlin API server | **`ztor`**, also in `lux-data-portal`: Ktor 3.3.3 + Netty + Exposed + kotlinx-serialization + kotlinx-rpc, Kotlin 2.3.20 |
| How its frontend consumes the shared model | `frontend/package.json` declares `"zero-zummon": "file:../build/js/packages/lux-data-portal-zummon"` and `"joshi": "…"` — the Kotlin domain model as a generated npm package with `.d.ts`, imported by **19+ React/TypeScript files** |
| Erik's footprint | **302 of 394** commits in `lux-data-portal`; sole author of `timeseries`, `results-db`, `protected-pages`, `anylogic-compiler` (Kotlin, created 20 July), `lux-esdl`, `bag-client-java`; lead author of `Coco`; **#2 committer in the whole org (1,076)** |
| Everyone else's Kotlin | **Essentially none.** Ate (1,770 commits), Gillis, Luc, Naud, Bas work in AnyLogic-Java and Python. `zero_engine` is **100% Java, 0 bytes Kotlin** |

**"One Kotlin middle layer, three consumers" is not a proposal — it is the shape Erik already built and maintains, and lux2 is already a consumer of it.** The honest counterweight is in the last row: it is a **single-maintainer competency**. The question for the team is not "can we learn Kotlin" but "are we comfortable that the layer between the engine and the UI has one person who is fluent in it".

### 1f. Ate's diagram (#13), read literally

The image (Ate's comment on #13, "Nieuwe LUX setup") has three vertical language columns:

- **Java** — everything with state and logic: `Project specifieke Data Reader` → `Project specifieke Loader` → `Generieke Engine`, plus **both** service-layer boxes: `Project specifieke Interface logica (Service laag)` and `Generieke Interface logica (Service laag)`. `Vallum (API)` → `ZORM (Online DataBase)` feed the generic loader.
- **Kotlin** — **exactly one box**: *"**(Kotlin) API Server** — Vertaalt JSON inputs van website naar Java inputs voor model en Java model outputs naar JSON outputs."* The word Kotlin is in parentheses. A green "Data stroom (kotlin-java is compatibel)" arrow runs from the Java service layer into it.
- **JavaScript** — `Project specifieke Interface builder` → `Generieke interface builder` → `UI`, with a green JSON arrow to the Kotlin API server.

So the tension is **narrower than "Java vs Kotlin middle layer"**. Ate has already conceded the wire-facing box to Kotlin and annotated it "kotlin-java is compatibel". The disagreement is about **whether the state-holding service layer is Java or Kotlin** — i.e. exactly the split this note recommends making explicit in §8. That is theirs to settle; this note's job is to make it a decision by numbers.

---

## 2. What the pattern buys, concretely, for this codebase

### 2a. A typed contract catalog → frontend

**What it replaces:** ~193 string literals and 112 hand-written type fields, verified by nothing, in a frontend whose only API client is unchecked JavaScript returning `Promise<any>`.

**What it delivers, measured:** I built `:shared` and inspected the generated TypeScript. It is real. For a 5-DTO probe mirroring `SliderDef`/`SliderKind`/the `/catalog` tree, the compiler emitted a **5,698-byte `.d.mts`**, and the Gradle task `jsProductionLibraryValidateGeneratedByCompilerTypeScript` **runs `tsc` over it as part of the build** — an API that cannot be expressed in TypeScript fails the Kotlin build. That is a genuine gate, not a hope.

Enums come out well:

```ts
get name(): "SLIDER_GC_CAPACITY" | "ASSET_PERCENTAGE" | "PROFILE_SCALING" | "CHECKBOX" | "ENUM";
```

— a literal union, so `kind.name === 'CHECKBOX'` is checked and a typo is a compile error. That alone kills a whole class of the 61 enum-name literals in `charts.ts`.

**What it does not deliver — measured, and this is the load-bearing caveat.** `@JsExport` on a Kotlin `data class` produces a TypeScript **class**, not an interface:

```ts
export declare class SliderDto {
    constructor(id: string, label: string, …);
    get id(): string;  …
    copy(id?: string, …): SliderDto;
    toString(): string;  hashCode(): number;  equals(other: Nullable<any>): boolean;
}
```

Assigning the shape that `fetch().json()` actually returns fails, under tsc 5.9.3 with `strict: true`:

```
error TS2739: Type '{ id: string; label: string; … }' is missing the following
properties from type 'SliderDto': copy, hashCode, equals
```

So you cannot simply annotate `api.ts` with the generated types. Two ways out, both with costs:

1. **Decode in Kotlin/JS** with kotlinx.serialization (`catalogFromJson(text)`), which is what `lux-data-portal` provides (`surveyFromJson`, `usersFromJson`). Correct and validating — but the frontend then holds Kotlin objects with getters, and Svelte 5 runes, `{#each}` and ECharts option-building all have to go through them. `List`/`Map` are worse: they export as opaque `KtList<E>`/`KtMap<K,V>` carrying `__doNotUseOrImplementIt` brand symbols, and you must call `.asJsReadonlyArrayView()` to get a real array. **A DTO layer intended for a JS consumer must use `Array<T>`, never `List<T>`.**
2. **Cast at the boundary**, which is what Zenmo's own production frontend does — `services/ztor-fetch.ts`: `export async function ztorFetch<T>(…): Promise<T> { … return await response.json() }`. Unchecked. Identical in safety to lux2's `api.js` today; the gain is only that `T` now comes from a generated file that changes when the Kotlin changes.

3. **`@JsNoRuntime`, new in Kotlin 2.4.0 — the actual fix, and the repo is already on 2.4.10.** It drops the metadata and emits a genuinely clean TypeScript **interface** (`export interface DataProcessor { process(data: string): void }`), which a parsed-JSON object *does* satisfy structurally. The price: it applies to **interfaces, not data classes**, and forbids `is`/`as` checks, `::class` and reified type arguments on the annotated type. So the shared contract would be declared as `@JsNoRuntime` interfaces with the JVM side supplying implementations. **This is the shape a K-1 would have to use, and it did not exist a year ago.** (Source: kotlinlang.org "What's new in Kotlin 2.4.0". Not exercised in this session's probe — verify on the first PR.)

**Honest scoring of the buy:** the win is that **a rename in the Kotlin DTO turns every TypeScript use site red at build time**. That is a large, real win against 193 hand-copied literals. The win is *not* runtime validation, and it is *not* free ergonomics.

**Two more measured traps.**

- **`Long`**: in this session's probe it **failed the build outright** — `e: Long can't be exported without using of the bigint type. Add -Xes-long-as-bigint compiler argument`. That flag (Kotlin 2.3.0+, Experimental) makes it `bigint`; without it, ids/timestamps/counters must be `Int`, `Double` or `String`.
- **`NON_EXPORTABLE_TYPE` is a *warning*, not an error — and the type silently becomes `any`.** The Kotlin compiler's own golden test output shows the degraded form, with the real type kept only as a comment: `copy(throwable?: Nullable<any>/* Nullable<kotlin.reflect.KClass<Error>> */)`. A non-exported supertype is likewise commented out of the hierarchy: `class Test3 /* extends foo.NonExportedWithComponent1 */`. **This is the single most dangerous property of the whole approach: a "typed contract" can quietly turn into `any` while both compilers stay green.** If lux2 adopts this, `NON_EXPORTABLE_TYPE` must be promoted to an error in CI on day one.

### 2b. A modeler-readable state layer

The claim to test is "Java-fluent modelers can read and manipulate it". Evidence, both directions:

**For.** 39 of the 43 Java→Kotlin lines already in the repo are plain getter calls on Kotlin data classes and are indistinguishable from Java beans. Kotlin data classes are *more* readable than the equivalent Java for a modeler: `SliderDef` is a 14-component Java record with two functional interfaces and a hand-written `toMap()`; the Kotlin equivalent is a data class with `@Serializable` and no `toMap()` at all.

**Against.** The 4 remaining lines (`JsonDecodeSettingsKt.getJsonDecoder()`, `Survey.Companion.serializer()`) show what the *plumbing* looks like from Java. And a Kotlin **service** layer — as opposed to a Kotlin **data** layer — is where the genuinely opaque constructs live: extension functions with implicit receivers, `apply`/`let`/`also` blocks, `by` delegation, sealed hierarchies, DSL builders. Kotlin data classes are easy to read. Idiomatic Kotlin service code is not, for someone who has only ever written AnyLogic Java.

**Structural constraint that must be stated up front:** a Kotlin **Multiplatform** `commonMain` source set compiles for JS as well as JVM, so it **cannot reference `energy.lux.model.EnergyModel`** — or any Java type. A state layer that holds a live model reference **must live in `jvmMain`**, not `commonMain`. Therefore "the Kotlin middle layer" is really **two different things**:

| | Source set | Sees Java types? | Shipped to the browser? | Purpose |
|---|---|---|---|---|
| **Contract** | `commonMain` | No | **Yes** (as `.d.ts` + `.mjs`) | DTOs — the wire shapes |
| **Service** | `jvmMain` (or a plain Kotlin/JVM module) | Yes | No | sessions, handlers, orchestration |

Conflating them is the single largest design risk in this proposal. They have different costs, different risks, different owners, and only the first one needs Multiplatform at all.

**And there is a trap that makes the conflation easy to fall into.** Kotlin's own documentation: *"If your project only has a single target (for example, JVM), you can access target-specific symbols with appropriate visibility from common code. However, **as soon as you add a second target, target-specific symbols become unavailable in common code.**"* So a `:shared` with only `jvm()` will happily let `commonMain` import `energy.lux.model.EnergyModel` and compile green — and then **every one of those references breaks at once** the moment `js()` is added, which is the entire reason for using KMP. `expect`/`actual` does not rescue it: every declared target must supply an `actual`, so you would need a JavaScript implementation of `EnergyModel`. JetBrains' own recommended layout is explicit — `commonMain` holds *"data models and validation, business logic functions"*, i.e. **values, not live object graphs**; the server module is separate.

### 2c. Session objects

This is the weakest part of the Kotlin case, because **the problem is design, not language**. Today:

- `ModelSession` is a **22-line private static nested class inside `CatalogServer`**, keyed by *dataset*, not by user. Two browsers on the same dataset share one model and fight — already recorded as a known gap in [[Strategy - LUX v2]].
- Access is `synchronized (s)` on the session object; the server is a 4-thread `com.sun.net.httpserver` pool.
- There is no apply/run split (Ate's wish), no scenario save/load, no pause/resume, no previous-run storage — all of which are line items on Erik's #2 list.

Kotlin makes some of this pleasanter (coroutines and `Mutex` instead of `synchronized`; sealed result types; `data class` sessions). It does **not** decide session identity, lifetime, eviction, or memory budget — and memory is the binding constraint: a loaded model needs a **6 GB heap** (measured, marathon plan Phase 0). Per-user sessions is a *capacity* decision before it is a *code* decision.

**Do not sell session objects as a Kotlin benefit.** They are issue #2 work that has to happen in whatever language wins.

---

## 3. What it costs — measured first-hand on this machine

I built the module. All of this is reproducible (see §9).

| Measurement | Value |
|---|---|
| `./gradlew :shared:jsBrowserDevelopmentLibraryDistribution`, cold | **BUILD SUCCESSFUL in 1m 10s**, 17 tasks — including `kotlinNodeJsSetup`, `kotlinYarnSetup`, `kotlinNpmInstall` (it downloads Node **and** Yarn) |
| Same, warm / incremental | **~5 s** (11 of 17 tasks up-to-date) |
| `./gradlew :merged:compileJava`, warm — the current baseline loop | **4 s** |
| **Production** library distribution, total `.mjs` | **53,727 bytes** (51 KB of it the dead-code-eliminated Kotlin stdlib) |
| **Development** library distribution, total `.mjs` | **1,450,551 bytes** — stdlib 709 KB + `kotlinx-coroutines-core` 457 KB + `kotlin-browser` 190 KB |
| Which one the repo currently wires | **The development one.** Root `package.json`: `"build:shared": "… :shared:jsBrowserDevelopmentLibraryDistribution"`, and the workspace path ends in `/developmentLibrary`. **1.45 MB where 54 KB would do** — a one-word fix, but it is wrong today |
| Generated `sharedLogic.d.mts` for the template | 13 lines; `package.json` declares `"types": "sharedLogic.d.mts"` — npm-consumable as-is |
| Toolchain | Kotlin **2.4.10**, kotlin-wrappers **2026.7.2**, JDK toolchain **25**, Gradle **9.6.1**, `backend\kotlin-js-store\yarn.lock` **2,203 lines** committed |
| Gradle/KGP window | The published KGP 2.4.10 support window is quoted as Gradle 7.6.3–**9.5.0**; this repo runs **9.6.1** and the build was **green with no compatibility warning**. Works today, one minor above the documented ceiling — worth knowing before a CI image bumps |

**Build-complexity verdict:** the cold cost is real (70 s, a Node+Yarn download, a committed yarn.lock, a second package manager in a Gradle build) but it is **paid once per machine**, and the warm cost is ~5 s. It roughly doubles a warm backend loop and adds a hard dependency on Node to the *backend* build. On CI it is a fresh 70 s+ on every run unless the Gradle and Yarn caches are wired. That is the honest number; it is not a blocker, and `#6 easy way to run` should absorb it.

**Kotlin/JS export limits, measured:**

| Kotlin type | Result |
|---|---|
| `String`, `Double`, `Int`, `Boolean` | clean (`string`, `number`, `boolean`) |
| `T?` | `Nullable<T>` = `T \| null \| undefined` — clean |
| `Array<T>` | `Array<T>` — clean |
| `enum class` | abstract class + static getters; `name` typed as a **literal union** — good |
| `data class` | TS **class** with `copy`/`hashCode`/`equals` → **plain JSON is not assignable** (TS2739) |
| `List<T>` / `Map<K,V>` | `KtList<T>` / `KtMap<K,V>` — opaque, brand-marked (`__doNotUseOrImplementIt`), need `.asJsReadonlyArrayView()` / `KtList.fromJsArray()`. **Avoid in DTOs** |
| `Long` | **compile error** — build fails, unless `-Xes-long-as-bigint` (2.3.0+, Experimental) → `bigint` |
| `sealed class` | abstract class with nested subclasses — **not** a TS discriminated union, so tag-field narrowing does not work |
| Unsigned ints, `KClass`, and anything else non-exportable | **silently `any`**, with only a `NON_EXPORTABLE_TYPE` **warning** |
| `@JsNoRuntime` (new in 2.4.0) | clean TS **interface**, no metadata — the fix for the class-vs-interface problem. Interfaces only |
| `@JsPlainObject` (plugin `kotlin("plugin.js-plain-objects")`, annotation in `kotlinx.js`) | works only on `external interface`, and **does not emit a type for TS consumers** — it does not solve the class-vs-interface problem |
| `@JsExport` itself | still **`@ExperimentalJsExport`** (opt-in, warning level) after ~6 years. 2.4.0 is described as *"another step toward stabilization"*; roadmap item KT-80310 is Ongoing with no target version |
| wasmJs target | **not viable for a DTO contract.** On wasm-js `@JsExport` has `@Target(FUNCTION)` only — you cannot annotate a class — and d.ts generation there is explicitly *"Experimental. It may be dropped or changed at any time."* |

---

## 4. Wrap vs rewrite, against the real surface

Three options, costed against the 3,923 lines measured in §1b.

### Option A — Wrap: keep `CatalogServer`, add a Kotlin DTO contract

The Java handlers stay. `SliderCatalog.toMap()` and `RapidRunSerializer.toUiMap()` stop building `LinkedHashMap<String,Object>` by hand and build **Kotlin data classes** instead, which Jackson (or kotlinx.serialization) writes out. The same data classes compile to JS and give the frontend its `.d.ts`.

- **Touched:** `SliderCatalog.toMap` (33 lines), `SliderDef.toMap` (17 lines), `RapidRunSerializer`'s 6 public methods (~1,300 lines of key-by-key map building), `CatalogServer`'s payload assembly (~59 lines). Plus `:shared` gets `jvm()` and the DTOs.
- **Untouched:** all 213 handler lines, all 61 HTTP-plumbing lines, all 1,062 lines of `SliderEffects` physics, all 25,186 lines of `model`.
- **Rewrite ratio:** roughly **1,400 of 3,923 lines** (36%) of the interface layer; **0%** of the engine.
- **Risk to anchors:** none — no engine code moves. The `/results` KPI snapshot diff (already required for interface merges by the marathon plan) is the right gate.
- **This is the option worth taking.**

### Option B — Rewrite the server in Kotlin (Ktor)

`CatalogServer`'s 444 lines become a Ktor module. The 61 lines of hand-rolled CORS/query-parsing/JSON-sending are **deleted** (Ktor gives all of it). The 213 handler lines shrink substantially. `ModelSession` becomes a Kotlin class with a `Mutex`.

- **Rewrite:** ~390 of `CatalogServer`'s 444 lines, plus the DTO work from Option A.
- **Gain over A:** deletes 61 lines of plumbing, buys a real framework (auth, content negotiation, status pages — all on Erik's #2 list, all already used by `ztor`).
- **Cost:** `:merged` gains the Kotlin Gradle plugin and mixed Java/Kotlin compilation; the API's runtime behaviour changes wholesale in one step, and the frontend depends on that behaviour.
- **Verdict: right destination, wrong first step.** Do it after the DTOs, not with them.

### Option C — Move the state layer to Kotlin (the full "middle layer")

`ModelSession`, session identity/lifetime, apply/run split, scenario persistence, per-user isolation. This is **not a translation job**; it is issue #2's design, and it lands in `jvmMain`, not `commonMain` (§2b).

- **Cost: a week or more of design + build, not a weekend.** It is also precisely the ground Erik claimed: *"My task: describe what the implementation should look like and hand this to Auke."*

### Option D — no Kotlin at all: generate `.d.ts` from the Java classes

The strongest non-Kotlin competitor is **not** OpenAPI. It is a reflection-based JVM→TypeScript generator: **`vojtechhabarta/typescript-generator`** (1.2k stars, **v4.1.1 released 11 May 2026**, Java 17+/Jackson 3, sealed-class support added March 2026) has a framework-agnostic mode (`classes`/`classPatterns`) that needs no Spring and no JAX-RS — a direct fit for a hand-rolled `com.sun.net.httpserver`. It reads the real DTO classes by reflection and emits `.d.ts`, with a CI check that fails on a regeneration diff. Effort ≈ **6–10 h**, no new language, no Node in the Gradle build, no `@JsExport` discipline tax. (For kotlinx.serialization DTOs the equivalent is `adamko-dev/kotlinx-serialization-typescript-generator`.)

**But here is the observation that decides between C/D and A — and it is the strongest analytical point in this note.**

`RapidRunSerializer` does **not** have DTO classes. It builds `LinkedHashMap<String,Object>` **key by key, 81 keys deep**, by hand. `SliderCatalog.toMap()` and `SliderDef.toMap()` do the same. **There is nothing for a reflection-based generator to read.** Option D's 6–10 h is 6–10 h *on top of* first introducing DTO classes — which is exactly the work in K-1/K-2.

So the expensive part — **replacing 1,400 lines of hand-built maps with declared types** — is identical whether those types are written in Java, Kotlin/JVM, or Kotlin Multiplatform. Once you are paying that, the incremental cost of making them Kotlin data classes in a KMP module rather than Java records is small: `jvm()` + `js()` in one build file, the `Array`-not-`List` / no-`Long` / `NON_EXPORTABLE_TYPE`-as-error discipline, and ~5 s on the warm build. And KMP is the only one of the four where **one declaration is the type on both sides of the wire**, instead of a generated copy that can drift.

**That is the real case for Erik's design, and it is a good one.** It is not "Kotlin is nicer than Java"; it is "the DTOs have to be written anyway, and writing them in KMP costs almost nothing extra while removing the second copy entirely."

---

## 5. Migration path, in steps, with AT estimates

AT = wall-clock of AI build work. Every step is independently mergeable and leaves the repo green.

| Step | What | AT | Weekend-able? |
|---|---|---|---|
| **K-0** | **Do nothing new.** G3 stays thin/additive/swappable; every G3 addition annotated *"moves to the middle layer when the design lands"*. The JSON contract is the stable seam, so no weekend work is wasted under any outcome | **0 h** (already the standing constraint) | **Yes — in force now** |
| **K-1** | **Contract module, one payload.** Add `jvm()` **and keep `js()` from the first commit** (§7 trap); write `CatalogDto`/`TabDto`/`GroupDto`/`SliderDto`/`SliderKind` in `commonMain` — `@JsNoRuntime` interfaces, `Array` not `List`, no `Long`; promote `NON_EXPORTABLE_TYPE` to an error; have `SliderCatalog.toMap()` build them; switch the root npm script to the **production** distribution and add the workspace dep; convert `api.js` → `api.ts` and type `getCatalog`. **Gate: `/catalog` byte-identical before/after**, `npm run build` 0 errors | **2–4 h** | Technically yes — **but see §8** |
| **K-2** | **The rest of the wire types.** `/results` (81 keys), `/scope`, `/geo`, `/coop`, `/datasets`. This is where the 112 mirror fields and most of the 193 literals die. Gate: `/results` KPI snapshot diff per endpoint | **6–12 h** | No |
| **K-3** | **`svelte-check` in CI + `checkJs`.** Without this the typed contract is decoration — nothing enforces it on a merge. Should arguably run *before* K-1 | **1 h** | Yes, and cheap |
| **K-4** | **Ktor server.** Replace `com.sun.net.httpserver`; delete the 61 plumbing lines; keep every URL and payload identical. Gate: full endpoint-by-endpoint response diff | **8–16 h** | No |
| **K-5** | **State layer.** Per-user sessions, apply/run split, scenario save/load, pause/resume — Erik's #2 list, in `jvmMain`. Memory budget decided first (6 GB/model measured) | **1 week+** | No |

**What could genuinely be done on a Sunday: K-3 (1 h) and K-1 (2–4 h). Nothing beyond that.** And K-1's cost is understated by its own estimate — see §8.

---

## 6. What Erik would own vs what lands pre-built

| Erik's — do not pre-empt | Ours — can land pre-built |
|---|---|
| **The API shape** (#2). He wrote *"My task: describe what the implementation should look like and hand this to Auke."* Endpoint list, resource model, apply/run split, pause/resume, streaming | **The DTO mirror** of whatever shape exists at the time. Mechanical, reversible, gate-checkable |
| **Session semantics** (#2, #8): identity, lifetime, eviction, memory budget | **`svelte-check` in CI** (K-3) — pure hygiene, no design content |
| **Module split** (#1) — where `:shared`, `:server`, `:engine` boundaries fall | **Switching the npm workspace to the production distribution** — a measured 1.45 MB → 54 KB fix |
| **The skeleton** (#8, assigned to Auke but following #2's shape) | **Keeping the JSON seam stable** so any of the above lands without rework |
| **Whether the service layer is Kotlin or Java** — the live disagreement with Ate (#13) | **This note**, so his decision is made against measured numbers |

**The trust argument cuts one way.** `:shared` is Erik's own scaffold, in his own first commit, described in his own README. Filling it *for* him, over a weekend he is not present for, on the exact issue he explicitly reserved — is the same move that ruffled feathers the first time. The measured cost of waiting is low: the JSON contract is the seam, K-1 costs the same 2–4 h whenever it runs, and nothing built this weekend has to be redone.

---

## 7. Risks

| Risk | Evidence | Mitigation |
|---|---|---|
| **Ate's sketch says Java for the service layer** | #13's diagram: both `Interface logica (Service laag)` boxes sit in the **Java** column; Kotlin gets one box, the JSON translator, in parentheses | **Theirs to settle.** Note that the gap is narrower than it looks — Ate already assigned the wire box to Kotlin. Frame the decision as *contract in Kotlin (both agree) vs service layer in Kotlin (open)* |
| **"The skeleton already exists"** | 45 lines of wizard template, `js`-only, unchanged since commit 1, 0 domain types | Never say it. The framing for Erik is *"here is the measured cost of filling it"* |
| **Typed contract oversold** | Measured: plain JSON is not assignable to an exported data class (TS2739); Zenmo's own production frontend casts `response.json()` unchecked | State plainly: this buys **compile-time name agreement**, not runtime validation. If validation is wanted, that is a separate decision (zod/valibot, or Kotlin-side `fromJson`) |
| **KMP build complexity** | Cold build 70 s incl. Node+Yarn download; 2,203-line `yarn.lock`; second package manager inside Gradle | Warm cost ~5 s. Fold into `#6 easy way to run`. Cache Gradle + Yarn in CI before making it a CI gate |
| **Single-maintainer competency** | Erik authors essentially all Zenmo Kotlin; `zero_engine` is 100% Java; Ate/Gillis/Luc/Naud/Bas have no meaningful Kotlin commits | Keep the Kotlin surface **small and data-shaped**. DTOs read like Java beans from Java; idiomatic Kotlin *service* code does not |
| **`Long` breaks the build; `List`/`Map` export badly** | Measured (§3) | A written DTO rule: `Array` not `List`, `Int`/`Double`/`String` not `Long`. Cheap if stated up front, expensive if discovered late |
| **Weekend adoption collides with G3/G4** | K-1 touches `SliderCatalog.toMap`, `SliderDef.toMap` (G3-owned) **and** `api.js` (G4 screens ①–③ owned). The ownership map is **A-xor-C-xor-F-xor-G3 four-way exclusive** | This is the practical blocker for Sunday. See §8 |
| **A "strictly additive" Sunday variant looks safe but is worse** | Writing the DTOs in Kotlin *without* changing the Java producer creates a **second** hand-written mirror — Kotlin instead of TypeScript — with nothing checking it against the serializer | Do not do it. K-1 has value only if the Java side actually emits the DTO |
| **The contract silently becomes `any`** | `NON_EXPORTABLE_TYPE` is a **warning**; the compiler's own golden output shows `Nullable<any>/* Nullable<kotlin.reflect.KClass<Error>> */`. Both compilers stay green while the guarantee is gone | Promote `NON_EXPORTABLE_TYPE` to an error in CI **on day one**. Without this, a typed contract is worse than none — it produces false confidence |
| **The `commonMain` trap** | With only `jvm()`, `commonMain` *can* import `EnergyModel` and compile. Adding `js()` breaks every such reference at once | Declare `js()` from the first commit, so the constraint bites immediately instead of after the state layer is written |
| **Collision with Ate's Lombok plan (#4)** | Ate declared a Lombok data-records folder inside the loader. Kotlin's Lombok plugin is **one-directional** (*"Kotlin compiler ignores Lombok annotations if used directly in Kotlin code"*), `@Tolerate` is unsupported, its own docs say *"still under development"*, and javac-time annotation processing cannot see Kotlin-generated members because `compileKotlin` runs first | Keep Kotlin and Lombok in **different Gradle modules**. A Kotlin source set inside `:merged` alongside Ate's Lombok folder is the configuration most likely to produce a confusing build failure that lands on Ate's desk |
| **Mixed Java/Kotlin compilation is the slowest case** | Meta, Dec 2024, on 10M+ LOC: *"Compiling Kotlin is slower than compiling Java, but compiling both together is the slowest of all."* Independent reports of a 99%-Java codebase where `compileDebugKotlin` cost as much as compiling 700k lines of Java | Argues for `:shared` as a **separate module** (which it already is) rather than Kotlin files inside `:merged` |
| **Platform types leak Kotlin's null safety at the Java boundary** | Allegro rewrote a project **back to Java** (2018) largely over this — safe-*looking* Kotlin silently accepting nulls from Java. Contested by a same-week rebuttal, and both are 8 years old / pre-K2, but the mechanism is unchanged and documented | Relevant only if the layer calls *into* Java (i.e. the service half), not for pure DTOs. One more reason to take the contract half first |
| **Anchors are blind to serializer changes** | Already proven by the Zelfvoorziening bug | Any K-step merge diffs a `/results` KPI snapshot on top of the 61-s anchors — already the marathon's rule for interface-layer merges |

---

## 8. Recommendation

**On the pattern itself: yes, with one correction.** Split "the Kotlin middle layer" into two things that are being conflated:

1. **A Kotlin Multiplatform *contract* module** (`commonMain`, `jvm()` + `js()`) holding DTOs only. **Adopt this.** It is proven at Zenmo, Erik maintains the identical thing in `lux-data-portal`, it removes a measured ~193 string literals and 112 hand-written mirror fields, its production payload is 54 KB, and it cannot touch engine physics. Cost K-1 + K-2 ≈ **8–16 h AT**.
2. **A Kotlin *service* layer holding session state** (`jvmMain` — it cannot be `commonMain`, because it must see `EnergyModel`). **Do not decide this yet.** It is Ate's Java box in #13, it is Erik's #2 design, and the language is the least interesting question about it. Cost K-5 ≈ **a week+**, and it is design work before it is code.

**On timing: do not implement this weekend. Default holds — the note goes to Erik Monday.** The reasoning is measured, not cautious:

- **The cheapest useful step still collides.** K-1 touches `SliderCatalog`/`SliderDef` (G3's exclusive package) and `api.js` (G4 screens ①–③). Its 2–4 h AT would cost more than that in serialisation against the tracks that produce Monday's visible deliverable — screens. Ordering the weekend by what Monday needs to show, screens win.
- **Waiting is free.** The JSON contract is already the stable seam and G3's standing constraint keeps it that way. K-1 costs the same 2–4 h in week 2 as it does on Sunday. Nothing gets redone.
- **The ground is explicitly Erik's**, by his own comment on #2, and `:shared` is his own scaffold. The measured facts in this note let him decide in ten minutes; building it over the weekend he is away converts a decision into a fait accompli on the one issue he reserved.
- **The counter-argument, stated fairly:** filling his skeleton *is* a visible sign that his design was taken seriously, and Auke asked for the option of implementing this weekend. If Sunday picks adopt-now, **do K-3 + K-1 and nothing else** — `svelte-check` in CI first (1 h), then `/catalog` only, in one PR, with a byte-identical `/catalog` diff as the gate, explicitly labelled in the PR as *"first cut of Erik's `:shared` module, `/catalog` only, reversible, awaiting his API design"*. Do **not** extend to `/results` before Erik has spoken.

**Regardless of the decision — three things that should happen anyway, none of which prejudge it:**

1. **`svelte-check` in CI (K-3, 1 h).** Today `strict: true` is decoration: `api.js` is unchecked JS returning `Promise<any>`, and CI never builds the frontend at all. Without this, *any* typed contract — Kotlin, OpenAPI or hand-written — is unenforced.
2. **Switch the npm workspace to the production distribution.** Measured: 1,450,551 bytes wired where 53,727 would do.
3. **State in Monday's summary that `:shared` is a 45-line template**, so nobody on the team believes a middle layer already exists.

**Alternatives, scored honestly** (detail in §4 Option D). Ranked for *this* codebase:

| Option | Effort | Verdict |
|---|---|---|
| Hand-written TS interfaces + a golden-fixture contract test | 3–5 h | Cheapest thing that ships. CI-time enforcement, not editor-time. Fine as a stopgap |
| `typescript-generator` v4.1.1 (reflection over Java DTOs) or KxsTsGen (kotlinx) | 6–10 h **plus** writing the DTOs | Best effort-to-rigor ratio if the DTOs are Java. No new language, no Node in Gradle |
| **KMP `@JsExport` / `@JsNoRuntime`** | 8–16 h **including** writing the DTOs | **One declaration is the type on both sides** — the only option with no second copy. Proven at Zenmo, maintained by Erik |
| OpenAPI → `openapi-typescript` | 6–14 h | With no web framework there is nothing to scan; you hand-write the spec, so most of the saving evaporates |
| tRPC / ts-rest / Zod-first | n/a | **Not applicable** — they work by importing the server's TypeScript source. A JVM server cannot participate |

**The decisive point is that lux2 has no DTO classes at all** — 81 JSON keys are assembled by hand into `LinkedHashMap`s. Every option above except the first requires writing them. Once that cost is being paid, KMP's marginal extra cost is small and it is the only option that removes the second copy rather than generating it. **That is the real argument for Erik's design, and it is a good one.**

---

## 9. Measurement log — how to reproduce

All commands run 25 July 2026 on machine 1 (Windows 10, 31.7 GB RAM), working tree `8604ec7`. **No lux2 source file was changed by this research.** The Gradle builds write only to `build\` (gitignored); the DTO probe lives in the session scratchpad, outside the repo.

| Claim | Command |
|---|---|
| `:shared` = 5 files / 45 lines / template | `find backend/shared -type f`, `wc -l`, `git log --diff-filter=A -- "backend/shared/**"` |
| `:shared` has no `jvm()` target | `cat backend/shared/build.gradle.kts` |
| Interface-layer line counts, 7 endpoints, 29 slider rows | `wc -l backend/merged/src/main/java/energy/lux/{server,catalog,results}/*.java`; `CatalogServer.java:97–103`; `grep -c "new SliderDef(" SliderCatalog.java` |
| 81 JSON keys | `grep -oE '\.put\("[a-zA-Z_0-9]+"' RapidRunSerializer.java \| sort -u \| wc -l` |
| Kotlin already on the classpath | `backend/merged/build.gradle.kts`; `unzip -l libs/vallum-*.jar \| grep kotlin_module`; `grep -rn "com.zenmo" backend/merged/src/main/java` |
| KMP cold build 1m10s, prod 53,727 B, dev 1,450,551 B | `cd backend && ./gradlew.bat :shared:jsBrowserDevelopmentLibraryDistribution` then `:shared:jsBrowserProductionLibraryDistribution`; `du -cb build/dist/js/*/*.mjs` |
| Generated `.d.mts` | `cat backend/shared/build/dist/js/developmentLibrary/sharedLogic.d.mts` |
| `Long` fails, `List`→`KtList`, data class → TS class, TS2739 | standalone KMP probe in the session scratchpad (`kmpprobe/`, Kotlin 2.4.10, `jvm()` + `js()`), then `tsc --strict` against the generated `.d.mts` |
| Zenmo org language/authorship figures, `lux-data-portal` structure | `gh repo list Zenmo --limit 200`, `gh api repos/Zenmo/<r>/languages`, `gh api repos/Zenmo/<r>/contributors`, `gh search code --owner Zenmo` |
| Ate's diagram | `gh issue view 13 --repo Zenmo/lux2 --json body,comments`, image fetched with the `gh` token and read |
| `NON_EXPORTABLE_TYPE` degrades to `any`; sealed/enum/collection shapes; `@JsNoRuntime`; wasm `@Target(FUNCTION)`; `commonMain` rules; Lombok-plugin limits; Meta/Allegro reports | Kotlin compiler golden test files (`js/js.translator/testData/typescript-export/` on `JetBrains/kotlin` master), kotlinlang.org (`js-to-kotlin-interop`, `java-to-kotlin-interop`, `wasm-js-interop`, `whatsnew24`, `lombok`, `multiplatform-discover-project`), engineering.fb.com Dec-2024, blog.allegro.tech May-2018 + zsmb.co rebuttal |
| `typescript-generator` v4.1.1 / KxsTsGen as the non-Kotlin alternative | GitHub release pages, May 2026 |

**One finding outside Track K's scope, recorded here so it is not lost:** lux2's `SliderCatalog` carries **29** slider rows; `C:\dev\lux-refactor\spike\src\main\java\com\zenmo\zero\catalog\SliderCatalog.java` carries **38**. Nine sliders present in lux-refactor are absent in lux2 — `company_heat_pump_pct`, `company_hybrid_heatpump_pct`, `company_gas_burner_pct`, `company_eboiler_pct`, `company_district_heating_pct`, `company_custom_heating_pct`, `company_spread_charging`, `household_ht_district_heating`, `household_lt_district_heating`. That belongs in the [[Port completeness register]], not in this decision.
