# Where the screen logic belongs

*One question, asked while reading §1 of [[Evaluation - how much of Erik's API design is built]]: when that note says the interface "decides what the screen looks like", which logic is that exactly, and where should it live instead? This note fixes the vocabulary first, then answers the question three times — by general software practice, by the code as it stands, and by Erik's design document — and puts Ate's architecture diagram beside all three.*

**Measured on `a63dccf`**, 28 July 2026. The vocabulary in §1 is **proposed, not agreed**: it is a reading of Ate's diagram in [issue #13](https://github.com/Zenmo/lux2/issues/13), not a decision anybody has confirmed. It needs a yes from Auke, Erik and Ate — it rides on the Monday debrief (card **A-05**) unless settled sooner.

## 1. The three words, and the two collisions

Ate's diagram splits the system by language (Java · Kotlin · JavaScript) and by ownership (**Project File** = what one specific project supplies · **Default LUX** = what every project gets for free). Read off that picture, the three words mean:

| Word | In Ate's diagram | Language | Its one job |
|---|---|---|---|
| **The API server** | the box "(Kotlin) API Server", in Default LUX | Kotlin | **Translating, and nothing else.** Its own caption: turn JSON coming from the website into Java calls on the model, and Java model output back into JSON. No decisions. |
| **The service layer** | "Generieke Interface logica (Service laag)" in Default LUX, extended by "Project specifieke Interface logica (Service laag)" in the Project File | **Java** | Reconfiguring the engine and answering questions about it — one method per thing the screens can ask for. |
| **The UI** | two boxes: "Generieke interface builder" + "Project specifieke Interface builder" (which sends "instructies voor bouwen van UI"), and the "UI" itself | JavaScript | Deciding what a person sees, and drawing it. |

Two vocabulary collisions are worth naming, because both are live in our own conversations:

- **"The server" means two different things.** In Ate's diagram it is a thin Kotlin translator. In our repository today `CatalogServer.java` is a Java class that is the translator *and* the service layer *and* the control catalogue *and* the session lifecycle, all in one 890-line file. When someone says "the server does X", ask which of the two they mean.
- **"Kotlin middleware" means two different things.** In Ate's diagram the only Kotlin in the whole system is that translator. In Erik's document Kotlin is proposed for the *shared typed data classes* (usable from both Java and the browser), and optionally for the service layer and the client too. [[Kotlin middleware - Track K research]] is about the second meaning. They are not the same proposal and they do not compete.

One more distinction that only Ate's diagram makes: **the UI is two things, not one.** The *interface builder* holds the instructions for what to build (which controls, on which page, in which order); the *UI* holds the generic components that do the drawing. Our frontend today has no such split — it is one Svelte application.

## 2. What "screen logic" means here, and what it does not

Six different things travel from the engine side to the browser today. They are not the same kind of thing, and the whole question is where the line falls between them.

| # | The thing | Example from the code | What it really is |
|---|---|---|---|
| 1 | **That a setting exists at all** | there is a control `pv_rooftop_pct` | domain |
| 2 | **What it does to the model** | moving it adds rooftop solar until N % of houses have it | domain |
| 3 | **What its bounds are** | `min` 0, `max` 100, read live off the engine | domain |
| 4 | **What it is called, in Dutch** | `label` on all 37 sliders, 9 group names, 7 scenario names, 43 company controls, 60 help paragraphs | screen |
| 5 | **Which widget draws it** | `/company` sends `kind` as `slider`, `button`, `checkbox`, `radio`, `combo`, `editbox`, `composite` | screen |
| 6 | **Where it sits, and whether it shows at all** | `/catalog` sends tabs containing groups containing sliders; `/capacity-sharing` sends `column: week\|weekend\|none`; `ProjectSettings` sends lists of which charts and which map buttons are visible | screen |

**Rows 1 to 3 are not the complaint.** An interface that says "this setting exists, it runs from 0 to 100, and here is its current value" is doing exactly its job. Rows 4 to 6 are the complaint.

### The clearest single exhibit

`backend/merged/src/main/java/energy/lux/catalog/SliderKind.java` is 22 lines and its own documentation states the problem without meaning to:

> It tells the frontend which control to render **and** the engine which effect family applies.

One field, two jobs, two audiences. Its five values are three different vocabularies mixed together: `SLIDER_GC_CAPACITY`, `ASSET_PERCENTAGE` and `PROFILE_SCALING` say what the number *means* (domain); `CHECKBOX` names a widget (screen); `ENUM` names a data type (neither). Splitting that one field is most of the work of row 5, and it is why the improvement in the evaluation note is "say what a value is, not which widget to draw".

### The grey zone, stated honestly

Three fields sit genuinely on the line and reasonable people will place them differently:

- **`unit`** (`kW`, `%`, `ha`) — this note treats it as domain: the unit is part of what the number *is*, and the *formatting* of it is the screen's business. An earlier reading put it under presentation.
- **`step`** — how finely the value may be set. Domain when the engine can only accept whole units; screen when it is only about drag smoothness.
- **`disabled` / `disabledReason`** — that a control cannot be used is domain (the physics behind it is not ported); the sentence explaining it to a person is screen.

Nothing below depends on where these three land.

## 3. The same question, answered three times

### a. If we follow general software practice

Rows 4 to 6 belong in the browser; rows 1 to 3 belong behind the interface. The reasoning is ordinary separation of concerns: an interface is a boundary of the *subject*, not of the *view*. Words in one language, widget choices and page layout are all properties of one particular way of showing the data, and a second consumer of the same interface (a report, a test, another project's screen) wants none of them.

The counter-case deserves saying, because it is a real school and not a mistake: **server-driven UI**, where the backend does send layout and the client is a dumb renderer. It exists to change an application without redeploying it — the standard case is a mobile app that has to pass through an app store. That reason does not apply here: Erik's document states the interface and the frontend are always deployed together, which removes the only strong argument for the pattern.

### b. If we follow the application as it stands today

Rows 4 to 6 sit in Java, in `energy.lux.catalog` — `SliderCatalog.java` (1,266 lines), `SliderDef.java`, `InfoTexts.java` (172 lines), `ProjectSettings.java`, `CapacitySharingCatalog.java` — and travel over `/catalog`, `/company` and `/capacity-sharing`. The browser renders what it is handed.

But the application does not actually agree with itself, and that matters for the decision:

- **Four parts of the frontend already own their own screen logic**, keyed by control name against a 1,096-row two-language table: `overlays.ts` (329 lines), `filters.ts` (500), `results.ts` (247), `ehub.svelte.ts` (254).
- **The company screen already ignores the server's layout entirely** — it receives 8 named groups with Dutch labels and renders none of them, using its own registry keyed by control id instead.
- **Tab names are already frontend-owned**; the server's `tabLabel` survives only as a fallback that never fires.
- **The chart-visibility and map-button lists are read by no file in the browser at all** — 1,067 bytes of instruction per request that nothing obeys.

So the honest description of the current setup is not "the server owns the screen". It is: **the slider screen is the last place where it still does**, and the rest of the frontend already moved.

### c. If we follow Erik's document

His instruction on rows 4 to 6 is explicit and one-directional:

> The API does not prescribe which UI elements should be visible. This is not the case in the current proof-of-concept. This logic should be removed.

**He does not ask for two contradictory things.** He gives one clear instruction, and separately names one open question — in his own words, the hope to *"find a happy medium where the API stays data-centric but still maps to the use cases of the frontend"*. Those are compatible: an interface can be organised around what the screens need to do (one call per use case) while carrying no words, widgets or layout. He also lists "specific endpoints and data structures" under what he skipped for time, so the exact line is knowingly left undrawn rather than drawn twice.

The word *contradicts* in [[Evaluation - how much of Erik's API design is built]] is about the **code** against the **document**, not about the document against itself.

There is one genuine small collision between two of his own rules, and it will come up the moment anyone touches `SliderKind`:

- his **naming** rule says do not invent new terms for concepts the domain already names — and the domain's own name for that thing is literally `CHECKBOX`;
- his **typing** rule says do not use untyped strings for things known at compile time — and obeying it here means replacing `CHECKBOX` with a value type that the domain has never had a word for.

Both cannot be satisfied literally at the same time on that one field. His own instruction covers it: keep the better name as a comment. That is a five-minute conversation, not a design problem.

### d. Ate's diagram already answers it, and agrees with (a)

This is the useful part. Ate's picture is not neutral on this question — it draws the answer:

- **rows 4 to 6** → "Project specifieke Interface builder" and "Generieke interface builder", in **JavaScript**, split into a generic half and a per-project half;
- **rows 1 to 3** → "Interface logica (Service laag)", in **Java**, likewise split generic and per-project;
- **the API server** → translation only, no decisions of either kind.

The grey line at the top of his diagram labelled **"Moet kunnen samenwerken"** runs between the project-specific service layer (Java) and the project-specific interface builder (JavaScript). That line is Ate marking the same open boundary Erik names: those two must agree about *what a setting is* without the Java side dictating *how it looks*.

**All three answers land in the same place.** There is no disagreement to resolve here — only work not yet done.

## 4. Ate's boxes against what exists today

Reading the diagram box by box against the repository. This is what the diagram is asking for, minus what is built.

| Box in Ate's diagram | In the code today |
|---|---|
| Input excels → Data Reader (generic + project) | `energy.lux.loader.ZeroDatabase`, `LoaderData` — real, but **not split** generic versus project |
| Loader (generic + project) | `HeadlessLoader` — one class; project differences are `if` branches on a residential flag, not a subclass |
| **Generieke Engine** | `energy.lux.model`, 210 Java files — **exists, and is the faithful part** |
| Vallum (API) → ZORM (online database) | the Vallum jar is on the classpath and `SurveyProvider.java` really calls it |
| **Generieke Interface logica (Service laag)** | **no class of this name exists.** The nearest thing is ~7,500 lines already sitting in that position across `energy.lux.catalog` (4,123), `energy.lux.scenario` (1,923) and `energy.lux.results` (1,467) |
| **Project specifieke Interface logica (Service laag)** | absent — project differences are 18 branch points across 8 files |
| **(Kotlin) API Server** | `CatalogServer.java` — **Java, not Kotlin**, and it holds the session lifecycle plus ~268 lines of subject-matter work as well as the translating |
| **Generieke interface builder** | absent as such; the four id-keyed registries listed in §3b are this idea, built four times without a name |
| **Project specifieke Interface builder** | absent |
| **UI** | the Svelte application in `frontend/` |

The engine is built. The two ends of Ate's picture — the named service layer in the middle, and the interface builder on the right — are the two boxes that are drawn and not written.

## 5. What is actually still open

Only one thing, and it is small:

**Where exactly does the line between "a setting" and "a control" fall, and who writes down each half?** Everything else in this note is agreed by all three sources at once. The three grey-zone fields in §2 and the `SliderKind` naming collision in §3c are the whole of the remaining argument, and both are a conversation rather than a design.

Worth carrying into the Monday debrief (card **A-05**), together with the vocabulary in §1, which nobody has yet confirmed.
