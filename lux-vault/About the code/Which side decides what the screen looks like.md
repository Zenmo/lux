# Which side decides what the screen looks like

*A question asked while reading ask 1 of [[Evaluation - how much of Erik's API design is built]]: that note says the connection between engine and screens "decides what the screen looks like". Which decisions are those, and which side should be making them? This note is written to be read with no prior knowledge.*

**Measured on `535e64b`**, 28 July 2026.

## Read this first: the entire vocabulary

Seven names. **No other name for any part of this system appears anywhere in this note.** If you meet one, that is a mistake in the note, not a gap in the reader.

| Name | What it is |
|---|---|
| **the engine** | The simulation itself: houses, heat pumps, cables, the year being calculated. A proper name; never translated, never replaced by a description. |
| **the Java program** | The program the engine lives inside. It runs on one computer. |
| **the browser app** | The web page the person looks at and clicks. It runs on the person's computer. |
| **a screen** | One page of the browser app. There are several: the main screen, the company screen, the energy-hub screen. |
| **a message** | Text sent from the Java program to the browser app, or back. It is text, not software. |
| **a setting** | Something about the simulation a person is allowed to change. Example: *what share of the houses has a heat pump*. |
| **a control** | The thing on a screen you drag or tick in order to change a setting. Example: *a slider running from 0 to 100*. |

Two words are deliberately **not** used in this note:

- **"API"** — in our conversations it means at least three different things: the message, the part of the Java program that sends it, and loosely "everything on the Java side". Where Erik is quoted using it, the meaning he intends is written in square brackets inside the quote.
- **"front" and "back"** — only meaningful relative to the person, who sits at the browser app, so *front* would be the browser app and *back* the Java program. Because that is easy to read backwards, this note says **the Java program** and **the browser app** every time.

**A setting and a control are not the same thing, and that distinction is the whole subject of this note.** A setting is a fact about the simulation. A control is a thing on a screen. One setting can be shown by different controls, or by no control at all.

*That this note keeps to those seven names is checked by machine, not promised. `C:\dev\lux2\tools\vocab-scan.mjs` holds a list of 39 banned words — jargon, and near-synonyms of the seven — and reports every one with its line number, skipping code, direct quotes, note titles and the appendix. Measured on this note: **2 reported, both reviewed and correct** — the title of another note, and the one sentence that quotes an ambiguous phrase in order to retire it. Proved able to fail: a test sentence built from five of the banned words reports all five. Re-run it with:*

```
node tools/vocab-scan.mjs "lux-vault/About the code/Which side decides what the screen looks like.md" en
```

## 1. The two sides, and what crosses between them

There is exactly one hard border here: **the network**.

- On one side, **the Java program**. It holds the engine.
- On the other side, **the browser app**.
- Between them travel **messages**, and nothing else. They are written in a text format called JSON, which is just a way of writing numbers and words so both sides read them the same way.

Everything else — how the Java program is arranged inside, how the browser app is arranged inside — is a separate discussion. §7 covers the inside of the Java program for whoever wants it; nothing in the answer depends on it.

## 2. The six kinds of decision that cross the border

Six different kinds of thing travel from the Java program to the browser app today. The whole question is where the line falls between them.

| # | The decision | A real example from our code | What it is about |
|---|---|---|---|
| 1 | **That a setting exists** | there is a setting called `pv_rooftop_pct` | the simulation |
| 2 | **What the setting does to the engine** | raising it adds rooftop solar panels until that share of houses has them | the simulation |
| 3 | **Between which limits the setting runs** | 0 to 100, read from the engine while it runs | the simulation |
| 4 | **What the setting is called, in Dutch** | 37 setting names, 9 headings, 7 scenario names, 43 company setting names, 60 help paragraphs | the appearance |
| 5 | **Which kind of control shows it** | one message names seven kinds: `slider`, `button`, `checkbox`, `radio`, `combo`, `editbox`, `composite` | the appearance |
| 6 | **Where the control sits, and whether it is shown** | controls grouped under headings under tabs; `column: week\|weekend\|none`; lists of which charts and which map buttons appear | the appearance |

**The complaint in ask 1 of the evaluation is only about 4, 5 and 6.** A message saying *this setting exists, it runs from 0 to 100, it currently reads 20* is doing exactly what it should. Nothing here argues against 1, 2 or 3.

Below, **appearance decisions** means kinds 4, 5 and 6, and nothing else.

### The clearest single exhibit

`backend/merged/src/main/java/energy/lux/catalog/SliderKind.java` is 22 lines, and its own comment writes the problem down without meaning to:

> It tells the frontend which control to render **and** the engine which effect family applies.

One field, two jobs. Its five values are three unrelated vocabularies in one list: `SLIDER_GC_CAPACITY`, `ASSET_PERCENTAGE` and `PROFILE_SCALING` say what the number *means* (kind 2); `CHECKBOX` names a kind of control (kind 5); `ENUM` says only that the value is one choice out of a list.

### Three fields that sit genuinely on the line

- **the unit** (kW, %, ha) — counted here as the simulation: the unit is part of what the number is, while how it is printed is appearance.
- **the step size** — the simulation when the engine can only accept whole numbers; appearance when it only controls how smoothly a control drags.
- **whether a control is switched off, and the sentence saying why** — that it cannot be used is the simulation (the physics behind it was never ported); the sentence explaining that to a person is appearance.

Nothing in the answer depends on where these three land.

## 3. This is two questions, not one

- **Question A — which side decides?** Are appearance decisions made in the Java program and sent in the message, or made in the browser app? *This is ask 1 of the evaluation, and the subject of this note.*
- **Question B — how is the Java program arranged inside?** *This is ask 2 of the evaluation, and a different discussion. §7 has the vocabulary for it.*

A wrong answer to B does not move the answer to A, or the other way round.

## 4. Question A, answered

Two independent yardsticks, plus one fact. **Ate's drawing is not a third yardstick** — see §5.

### Yardstick 1 — ordinary software practice

Appearance decisions belong in the browser app. A message across a network is a boundary of *the simulation*, not of one particular picture of it. Words in one language, the choice of control, and page layout are properties of one way of showing the numbers; any second reader of the same message — a report, an automated check, another project's browser app — wants none of them.

The counter-case is real and worth stating. There is a way of building software (you may see it called *server-driven UI*) in which the Java program does send the layout and the browser app only draws what it is told. It exists for one reason: to change an application without installing a new version of it — classically a phone app that must pass through an app store first. **That reason does not apply here.** Erik's document states that the message and the browser app are always installed together, which is also why he says old messages need not keep working. The strongest argument for the pattern is simply absent.

### Yardstick 2 — Erik's document

His instruction is explicit and points one way:

> The API [= the message] does not prescribe which UI elements should be visible. This is not the case in the current proof-of-concept. This logic should be removed.

Same answer as yardstick 1. Two things bound how far that sentence reaches:

- **He says what the message must not carry, and deliberately says nothing about how the browser app should then be arranged.** He lists five parts of the system and writes: *"The scope of this design document is the Service, API Server and Client"* — the parts that draw the screens are **outside** what he set out to describe, as is the engine.
- **He names one open point himself**, hoping to *"find a happy medium where the API [= the message] stays data-centric but is still maps to the use cases of the frontend"*. That does not contradict the instruction: a message can be organised around the jobs the screens need done, while carrying no words, no kinds of control and no layout. He also lists the exact shape of the messages among the things he skipped for time.

### The fact — what our code does today

All six kinds are decided in the Java program. `SliderCatalog.java` alone is 1,266 lines.

But the browser app does not agree with itself, and that matters more than the headline:

- **Four parts of the browser app already make their own appearance decisions**, looking each name up in a 1,096-row two-language table: `overlays.ts` (329 lines), `filters.ts` (500), `results.ts` (247), `ehub.svelte.ts` (254).
- **The company screen already ignores the layout it is sent** — it receives 8 headings with Dutch names and draws none of them, using its own list instead.
- **Tab names are already decided in the browser app**; the name sent by the Java program survives only as a fallback that never fires.
- **The lists of which charts and which map buttons appear are read by no file in the browser app at all** — 1,067 bytes of instruction per message that nothing obeys.

So the accurate description is not "the Java program decides the screens". It is: **the main screen is the last screen where it still does.** The rest already moved, one screen at a time, without anyone writing the rule down.

### Conclusion

Both yardsticks give the same answer, and most of the browser app already works that way in practice: **appearance decisions belong in the browser app; kinds 1, 2 and 3 belong in the message.** What remains arguable is only the three fields listed at the end of §2.

## 5. What Ate's drawing adds on top of Erik's text

Ate's drawing in [issue #13](https://github.com/Zenmo/lux2/issues/13) is an attempt to **draw Erik's proposal**. It is not a second opinion, and therefore not separate evidence: where it agrees with Erik's text it is the same evidence drawn, and where it says more, that marks something the text left unclear or undecided.

It is faithful on the two things Erik states most firmly: the list of parts, and the idea that a general version is extended by a project-specific one. On three points it is **more specific than the text it draws**, and each of those is a question for Erik rather than an answer.

| # | What the drawing shows | What Erik's text says |
|---|---|---|
| 1 | The part that receives messages is written in Kotlin | *"I have no strong opinions… The Server can be written in Java or Kotlin"*, and keeping today's Java one *"is OK too"* |
| 2 | The browser app splits into a general and a project-specific builder | The parts that draw screens are **outside** what he set out to describe; he only says the browser app *"does its own configuration and state management"* |
| 3 | The browser app exchanges messages directly with the Java program | He lists a fifth part between them, inside what he set out to describe, with a full worked code example. The drawing has no box for it. |

Point 2 touches this note's question and cuts both ways: the drawing puts appearance decisions in the browser app, agreeing with both yardsticks — but as an addition by the person drawing, in an area the text excludes. Worth asking Erik directly.

## 6. What is actually open

1. Where the line falls for the three fields at the end of §2.
2. One real collision between two of Erik's own rules, which appears the moment anyone touches `SliderKind.java`. His naming rule says do not invent new words for things the old AnyLogic app already named — and its word for that thing is literally `CHECKBOX`. His other rule says do not use loose text for things that are already known when the code is compiled — and obeying it means replacing `CHECKBOX` with a word saying what kind of number it is, which the old app never had. Both cannot be followed on that one field. His own document resolves it: keep the better name as a comment.
3. The three points in §5, put to Erik as questions about what he meant.

Worth carrying into the Monday debrief (card **A-05**).

## 7. Appendix — the inside of the Java program

Two further names, needed only for question B. Nothing in §4 depends on them.

The engine can be told to do very small things: *give this one house a heat pump*. A screen never wants that size. A screen wants one bigger thing: *give a fifth of the houses a heat pump*. Call both of these an **instruction**, in two sizes.

- **the service layer** — a written-out list of the big instructions, one entry per instruction, living inside the Java program. Each entry knows which small instructions the big one is made of. **In our code there is nothing under that name**, although about 7,500 lines sit in that position.
- **the listener** — the part of the Java program that receives a message and sends one back. It only changes the form of information: text in, numbers out, and the other way round. It does no work of its own. Erik names this part `API Server`; Ate draws it as `(Kotlin) API Server`.

The difference between the two is form-changing versus real work. Knowing that *a fifth of the houses* means walking every house and swapping equipment is real work, and belongs in the service layer.

**Why `CatalogServer.java` is hard to talk about:** in Erik's proposal and in Ate's drawing the listener is thin. In our code that one file of 890 lines is the listener **and** much of the service layer **and** the list of settings **and** the keeper of which simulation is loaded. So "the server does X" is ambiguous in our code in a way it is not in the proposal.
