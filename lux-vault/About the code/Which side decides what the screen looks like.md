# Which side decides what the screen looks like

*A question asked while reading ask 1 of [[Evaluation - how much of Erik's API design is built]]: that note says the connection between engine and screens "decides what the screen looks like". Which decisions are those exactly, and which side of the system should be making them? This note builds the answer from the bottom: first the names, then the border, then the six kinds of decision, then the answer.*

**Measured on `215e740`**, 28 July 2026. Written to be read without prior context: every term is defined before it is used, and each piece of software gets exactly one name that is used everywhere.

**One thing to be clear about before anything else.** Ate's drawing in [issue #13](https://github.com/Zenmo/lux2/issues/13) is an attempt to **draw Erik's proposal**, not a second opinion about it. It is therefore not independent evidence for anything: where it agrees with Erik's text it is the same evidence drawn, and where it says something the text does not, that is a place where the text was unclear, or was read differently, or has not been decided yet. §6 lists the three places where the drawing is more specific than the text. This note treats the drawing as an illustration and a set of questions, never as a source.

## 1. The pieces, and the one name each gets

Six pieces matter for this question. Each gets one name here and that name is used everywhere below.

| Name used in this note | What it physically is | Where it is today |
|---|---|---|
| **the engine** | The simulation itself: houses, heat pumps, cables, the year being computed. Proper name, never translated. | `energy.lux.model`, 210 Java files. Built and working. |
| **the service layer** | A list of whole tasks, one per thing a screen could want — "set 20 % of houses to a heat pump", "give me the totals for this neighbourhood" — each turning one screen-sized request into the many small engine operations it takes. See §1a. | **Does not exist under that name.** About 7,500 lines sit in that position across three packages. |
| **the listener** | The one piece that holds a network port open, receives a request from the browser, and sends an answer back. It converts formats and nothing else. | `CatalogServer.java`, a Java class of 890 lines — which also does several other jobs, see §1b. In Erik's proposal this is the "API Server"; Ate draws it as the "(Kotlin) API Server". |
| **the message** | The JSON text that actually travels over the network. Not a piece of software — a piece of text. | Nine kinds of request, described key by key in [[Contract inventory - the 9 API endpoints]]. |
| **the client library** | A small typed library on the browser side whose job is to send those messages and hand back proper objects, so the screens never touch raw text. | `frontend/src/lib/api.js`, 135 lines of untyped JavaScript. |
| **the browser app** | The web page the person looks at and clicks. | The Svelte application in `frontend/`. |

**Never used in this note: the bare word "API".** It has at least three meanings in our conversations — the message, the listener, and loosely "everything on the Java side" — and mixing them is the main way this discussion goes wrong. Where a source is quoted using it, the intended meaning is stated in square brackets.

### 1a. What a service layer is, from scratch

The engine has thousands of small controls inside it, at the level of one house and one heat pump. No screen ever wants that level. A screen wants one bigger thing: *set a fifth of the houses to a heat pump*, or *what are this neighbourhood's totals*.

A **service layer** is a written-down list of exactly those bigger tasks — one function per task — living on the same side as the engine. Each function knows how to turn one screen-sized wish into the many small engine operations it requires.

Why it is a different thing from the listener: the listener only changes the *form* of information (text to numbers and back). The service layer does the *work* (knowing that "a fifth of the houses" means walking every house and swapping equipment). Form-changing versus real work.

### 1b. Why `CatalogServer.java` is confusing to talk about

In Erik's proposal and in Ate's drawing, the listener is a thin thing that only converts formats. In our code today, that one class is the listener **and** a large part of the service layer **and** the catalogue of settings **and** the keeper of which model is loaded. So the sentence "the server does X" is ambiguous in our repository in a way it is not in the proposal. Where this note means today's class it says `CatalogServer.java`; where it means the thin thing it says the listener.

## 2. Where the border runs, and what "front" and "back" mean

There is exactly **one** hard border in this system: the **network connection**. Everything else is a matter of how one side is organised internally.

- **The Java side** — one program running on a computer. It holds the engine, the service layer and the listener.
- **The browser side** — a web page, possibly on a different computer. It holds the client library and the browser app.
- Between them, over the network, travel **messages**: JSON text, and nothing else.

"Front" and "back" are only meaningful relative to the person using the system. The person sits at the browser. So **front** means the browser side and **back** means the Java side. Because that is easy to get backwards, **this note does not use those two words at all** — it says *the Java side* and *the browser side*, which cannot be misread.

## 3. The six kinds of decision that cross the border

Six different kinds of thing travel from the Java side to the browser side today. They are not the same sort of thing, and the entire question is where the line falls between them.

| # | The decision | A real example from our code | What it is about |
|---|---|---|---|
| 1 | **That a setting exists at all** | there is a control called `pv_rooftop_pct` | the subject |
| 2 | **What it does to the engine** | moving it adds rooftop solar until N % of houses have it | the subject |
| 3 | **Between which bounds it runs** | `min` 0, `max` 100, read live from the engine | the subject |
| 4 | **What it is called, in Dutch** | 37 slider names, 9 group names, 7 scenario names, 43 company control names, 60 help paragraphs | the appearance |
| 5 | **Which kind of control draws it** | the company message sends `slider`, `button`, `checkbox`, `radio`, `combo`, `editbox`, `composite` | the appearance |
| 6 | **Where it sits, and whether it is shown at all** | tabs containing groups containing sliders; `column: week\|weekend\|none`; lists of which charts and which map buttons are visible | the appearance |

**The complaint in ask 1 of the evaluation is only about 4, 5 and 6.** A message that says *this setting exists, it runs from 0 to 100, it currently reads 20* is doing exactly the job it should. Nothing in this note argues against 1, 2 or 3.

Where a single collective word is needed below, **appearance decisions** means kinds 4, 5 and 6, and nothing else.

### The clearest single exhibit

`backend/merged/src/main/java/energy/lux/catalog/SliderKind.java` is 22 lines, and its own documentation writes the problem down without meaning to:

> It tells the frontend which control to render **and** the engine which effect family applies.

One field, two jobs, two audiences. Its five values are three different vocabularies mixed together: `SLIDER_GC_CAPACITY`, `ASSET_PERCENTAGE` and `PROFILE_SCALING` say what the number *means* (kind 2); `CHECKBOX` names a kind of control (kind 5); `ENUM` names a data type (neither).

### The grey zone, stated plainly

Three fields sit genuinely on the line, and reasonable people place them differently:

- **`unit`** (kW, %, ha) — this note counts it as subject: the unit is part of what the number is, while how it is *printed* is appearance.
- **`step`** — subject when the engine can only accept whole units, appearance when it only controls how smoothly a slider drags.
- **`disabled` and `disabledReason`** — that a control cannot be used is subject (the physics behind it is not ported); the sentence explaining that to a person is appearance.

Nothing in the answer below depends on where these three land.

## 4. This is two questions, not one

They get mixed together constantly, so they are separated here and only the first is answered:

- **Question A — which side decides?** Should appearance decisions be made on the Java side and shipped in the message, or made on the browser side? *This is ask 1 of the evaluation, and the subject of this note.*
- **Question B — how is the Java side organised inside?** Should there be a named service layer between the engine and the listener, and in which language? *This is ask 2 of the evaluation, and a different discussion.*

A wrong answer to B does not change the answer to A, and vice versa.

## 5. Question A, answered

There are **two** independent yardsticks, plus one fact and one illustration. Counting the illustration as a third yardstick would be counting Erik twice.

### Yardstick 1 — ordinary software practice

Appearance decisions belong on the browser side. The reasoning is plain separation of concerns: a message across a network is a boundary of the *subject*, not of one particular *picture* of it. Words in one language, the choice of control, and page layout are all properties of one way of showing the data, and any second consumer of the same message — a report, an automated test, another project's screen — wants none of them.

The counter-case is real and deserves stating: there is a school called **server-driven UI** in which the Java side does send layout and the browser is a dumb renderer. It exists for one reason — to change an application without redeploying it, classically a mobile app that must pass through an app store. **That reason does not apply here**, because Erik's document states the message contract and the browser app are always deployed together, which is also why he says no versioning is needed. The single strongest argument for the pattern is absent.

### Yardstick 2 — Erik's document

His instruction is explicit and one-directional:

> The API [= the message] does not prescribe which UI elements should be visible. This is not the case in the current proof-of-concept. This logic should be removed.

Same answer as yardstick 1.

Two things about that sentence are worth knowing, because they bound how far it reaches:

- **He states what the message must not carry. He does not say how the browser side should then organise itself.** That is deliberate: his layer list is engine, service layer, listener, client library, UI components — and he writes that *"the scope of this design document is the Service, API Server and Client"*. **UI components are explicitly out of scope**, as is the engine.
- **He names one open question himself**, hoping to *"find a happy medium where the API [= the message] stays data-centric but is still maps to the use cases of the frontend"*. That is not a contradiction with the instruction above: a message can be organised around what the screens need to do — one call per task — while carrying no words, no control types and no layout. He also lists "specific endpoints and data structures" among the things he skipped for time, so the precise line is knowingly left undrawn rather than drawn twice.

### The fact — what our code does today

All six kinds are decided on the Java side, in `energy.lux.catalog`: `SliderCatalog.java` alone is 1,266 lines. The browser app draws what it is handed.

But the application does not agree with itself, and that matters more than the headline:

- **Four parts of the browser app already own their appearance decisions**, keyed by control name against a 1,096-row two-language table: `overlays.ts` (329 lines), `filters.ts` (500), `results.ts` (247), `ehub.svelte.ts` (254).
- **The company screen already ignores the layout it is sent** — it receives 8 named groups with Dutch names and renders none of them, using its own list keyed by control name.
- **Tab names are already decided on the browser side**; the name sent from the Java side survives only as a fallback that never fires.
- **The lists of which charts and which map buttons are visible are read by no file in the browser app at all** — 1,067 bytes of instruction per request that nothing obeys.

So the accurate description is not "the Java side decides the screen". It is: **the slider screen is the last place where it still does.** The rest already moved, one screen at a time, without anyone writing the rule down.

### Conclusion on question A

Both yardsticks give the same answer, and most of the browser app has already adopted it in practice: **appearance decisions (kinds 4, 5 and 6) belong on the browser side; the subject (kinds 1, 2 and 3) belongs in the message.** The remaining argument is only about the three grey-zone fields in §3.

## 6. What Ate's drawing adds on top of Erik's text

The drawing is faithful on the two things Erik states most firmly: the layer stack, and the idea that one generic version is extended by a project-specific one. On three points it is **more specific than the text it is drawing**, which makes each of them a question rather than an answer.

| # | What the drawing shows | What Erik's text says | Status |
|---|---|---|---|
| 1 | The listener is **Kotlin** | *"I have no strong opinions… The Server can be written in Java or Kotlin"*, and keeping the current Java one *"is OK too"* | The drawing settles a choice the text deliberately leaves open. |
| 2 | The browser side splits into a "Generieke interface builder" and a "Project specifieke Interface builder" | UI components are **out of scope**; he only says the frontend *"does its own configuration and state management"* | Entirely the drawing's addition, in an area the text excludes. It is a reasonable reading, but it is not Erik's stated design. |
| 3 | The browser app talks JSON straight to the listener | The **client library** is one of his five layers and one of the three in scope, with a full worked code example | The drawing has no box for it. |

Point 2 is the one that touches this note's question, and it cuts both ways: the drawing puts appearance decisions on the browser side, which agrees with both yardsticks — but as an addition by the person drawing, not as something Erik wrote. It is worth asking him directly whether that is what he meant.

## 7. What is actually still open

Three things, all small, all conversations rather than design problems:

1. **Where exactly the line falls between a setting and a control** — that is, the three grey-zone fields in §3.
2. **One genuine collision between two of Erik's own rules**, which surfaces the moment anyone touches `SliderKind`. His naming rule says do not invent new words for concepts the domain already names — and the domain's own word for that thing is literally `CHECKBOX`. His typing rule says do not use loose text for things that are known when the code is compiled — and obeying it means replacing `CHECKBOX` with a value type the domain has never had a word for. Both cannot be followed literally on that one field. His own document resolves it: keep the better name as a comment.
3. **The three points in §6**, to be put to Erik as questions about his intent, not as disagreements.

Worth carrying into the Monday debrief (card **A-05**).
