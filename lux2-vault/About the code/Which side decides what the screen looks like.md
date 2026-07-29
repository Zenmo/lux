# Which side decides what the screen looks like

*A question asked while reading ask 1 of [[Evaluation - how much of Erik's API design is built]]: that note says the connection between engine and screens "decides what the screen looks like". Which decisions are those, and which side should be making them? Answered here by telling the same story three times — once as ordinary software practice would have it, once as our code actually does it, and once as Erik's document asks for it. Written to be read with no prior knowledge.*

**Measured on `48d77f7`**, 28 July 2026.

## The ten names

**No other name for any part of this system appears anywhere in this note.** If you meet one, that is a mistake in the note, not a gap in the reader.

| Name | What it is |
|---|---|
| **the engine** | The simulation itself: houses, heat pumps, cables, the year being calculated. A proper name; never translated. |
| **the Java program** | The program that runs on one computer and holds the engine inside it, together with the service layer and the listener. |
| **the service layer** | A written-out list of the big instructions, one entry each. Sits inside the Java program. |
| **the listener** | The part of the Java program that receives a message and sends one back. It changes the form of information and does no work of its own. |
| **an instruction** | A command telling the engine to change something or to report something. Comes in two sizes — see below. |
| **the browser app** | The web page the person looks at and clicks. Runs on the person's computer. |
| **a screen** | One page of the browser app. There are several: the main screen, the company screen, the energy-hub screen. |
| **a message** | Text sent from the Java program to the browser app, or back. It is text, not software. |
| **a setting** | Something about the simulation a person is allowed to change. Example: *what share of the houses has an electric heat pump*. |
| **a control** | The thing on a screen you drag or tick in order to change a setting. Example: *a bar you slide from 0 to 100*. |

Three of these sit inside a fourth: the **Java program** contains the **listener**, the **service layer** and the **engine**, in that order from the outside in. The **browser app** contains the **screens**, and each screen carries **controls**.

**Instructions come in two sizes.** The engine only understands small ones: *give this one house a heat pump*. A screen only ever wants a big one: *give a fifth of the houses a heat pump*. Turning one big instruction into the many small ones it consists of is what the service layer is for, and all it is for.

**A setting and a control are not the same thing, and that difference is the subject of this note.** A setting is a fact about the simulation. A control is a thing on a screen. The same setting can be shown by different controls, or by no control at all.

Two words are deliberately **not** used here. **"API"** — in our conversations it means at least three different things (the message, the listener, and loosely the whole Java program); where Erik is quoted using it, his intended meaning is written in square brackets inside the quote. **"Front" and "back"** — only meaningful relative to the person, who sits at the browser app, and easy to read backwards; this note says *the Java program* and *the browser app* every time.

*That the note keeps to these ten names is checked by machine, not promised: `C:\dev\lux2\tools\vocab-scan.mjs` holds 39 banned words for English and reports each with its line number, skipping code, direct quotes, note titles and file paths. Measured on this note: **1 reported, reviewed and correct** — the title of another note. Command at the end of the note.*

## The one example, used in all three stories

Everything below follows a single real setting, chosen because **Erik's document names this exact case as the one he wants automatic checks for**: *"the sliders that set the heating system for a portion of houses"*.

| What | Value, read from `SliderCatalog.java:238` |
|---|---|
| Name of the setting | `household_heat_pump_pct` |
| What it does | sets what share of the houses has an electric heat pump |
| Limits | 0 to 100, in steps of 1, unit `%` |
| Its Dutch wording | "Woningen met warmtepomp (elektrisch)" |
| Where its control sits | tab `warmte`, shown as "Warmte", under the heading "Woningen" |
| Which kind of control | recorded as `ASSET_PERCENTAGE` |
| Ready-made values | 20 / 60 / 60 for the three residential scenarios |

A person opens the residential area, goes to the Warmte tab, and drags that control from 20 to 40.

## Story 1 — what ordinary software practice does

**1. The browser app already knows everything about the control.** Before any message is sent, the browser app holds: that this control belongs to the setting `household_heat_pump_pct`; that it is drawn as a bar you slide; that it reads "Woningen met warmtepomp (elektrisch)" in Dutch and "Homes with an electric heat pump" in English; and that it sits on the Warmte tab under the heading "Woningen". **None of that knowledge ever travels.**

**2. The person lets go, and the browser app sends one message.** In effect: *set `household_heat_pump_pct` to 40*. A name and a number. No Dutch, no mention of a bar, no tab, no heading.

**3. The listener receives it and only changes the form.** Text arrives, a number comes out. It makes no decision of any kind.

**4. The service layer turns one big instruction into many small ones.** It holds one entry for *set the share of houses with an electric heat pump*. That entry knows what the big instruction consists of: walk every active house, count them, work out how many must change to reach 40 %, and issue one small instruction per house to swap its heating equipment.

**5. The engine carries out the small instructions**, and recalculates the year — when it is asked to, which is a separate decision from changing the setting.

**6. A message comes back carrying numbers only.** Totals, series, per-house results. No words in any language, no layout.

**7. The browser app decides how to show them**: which chart, which colours, on which screen, in which language.

**Where the appearance decisions live in this story: entirely in the browser app.** The reason is simple. Suppose a second reader ever reads that same message — a report, an automatic check, or the browser app of a different project. It wants the numbers. It does not want Dutch words, does not want to be told to draw a sliding bar, and does not want a tab layout. Anything in the message that only makes sense to one particular browser app is in the wrong place.

There is a way of building software that does the opposite, in which the Java program sends the layout and the browser app only draws what it is told. It exists for one reason: to change an application without installing a new version of it — classically a phone app that must first pass through an app store. **That reason is absent here.** Erik's document states that the message and the browser app are always installed together, which is also why he says old messages need not keep working.

## Story 2 — what our code does today

**0. Before anything else, the browser app has to ask what to draw.** On startup it sends a message and receives back **24,650 bytes** for the business park. That one message contains the tabs, the headings under them, which settings sit under which heading and in what order, the Dutch wording of each, which kind of control draws each, **19,134 bytes of Dutch help text (78 % of the message, sent identically for both areas whether that area uses it or not)**, and a **1,067-byte** list of which charts and which map buttons should be visible.

So in our code the browser app **does not know it has a control called "Woningen met warmtepomp (elektrisch)"** until the Java program tells it — including which tab to put it on.

**1. The person drags the control.** It reports its new value on every movement of the mouse.

**2. The browser app waits 220 milliseconds after the person stops, then sends a message** with the setting name and the number. So far the same as story 1.

**3. The listener receives it — but our listener is not thin.** `CatalogServer.java` is one file of 890 lines that is the listener **and** much of the service layer **and** the list of settings **and** the keeper of which simulation is loaded. There is no separate service layer under that name anywhere in the code, although about 7,500 lines sit in that position.

**4. It applies the value, and then, as its last act and without anyone asking, tells the engine to recalculate the whole year.** Nobody decided that; the 220-millisecond timer did. Set three controls one after another and that is three full recalculations, two of them thrown away.

**5. A message of 1,030,981 bytes comes back** — every number for every screen, whether the person is looking at that screen or not.

**6. The browser app draws it.**

**Where the appearance decisions live in this story: in the Java program.** But the browser app does not agree with itself about that, and this matters more than the headline:

- **Four parts of the browser app already make their own appearance decisions**, looking each name up in a 1,096-row two-language table: `overlays.ts` (329 lines), `filters.ts` (500), `results.ts` (247), `ehub.svelte.ts` (254).
- **The company screen already ignores the layout it is sent** — it receives 8 headings with Dutch wording and draws none of them, using its own list instead.
- **Tab names are already decided in the browser app**; the wording sent by the Java program survives only as a fallback that never fires.
- **The lists of which charts and which map buttons appear are read by no file in the browser app at all** — 1,067 bytes per message that nothing obeys.

So the accurate description is not "the Java program decides the screens". It is: **the main screen is the last screen where it still does.** The rest already moved, one screen at a time, without anyone writing the rule down.

## Story 3 — what Erik's document asks for

Erik lists five parts of the system and states which of them he set out to describe: *"The scope of this design document is the Service, API Server and Client."* In the names used here that is the **service layer**, the **listener**, and a small piece on the browser side that sends and receives messages and does nothing else. **He deliberately describes neither the engine nor the parts that draw the screens.**

**1. The control is the browser app's business.** His instruction on that is explicit and points one way: *"The API [= the message] does not prescribe which UI elements should be visible. This is not the case in the current proof-of-concept. This logic should be removed."*

**2. The message has a fixed shape.** He asks that a message not be loose text but a declared shape, so that misspelling `household_heat_pump_pct` is caught when the code is compiled. In our code today an unrecognised name is silently ignored and then echoed back as if it had been applied — so a typing mistake currently reports success and changes nothing.

**3. The listener only changes the form.** He has no strong preference for the language it is written in: *"The Server can be written in Java or Kotlin"*, and keeping today's Java one *"is OK too"*.

**4. The service layer does the real work, and is checked automatically.** This is where he names our example: he would like automatic checks of the complicated big instructions, *"for example of the sliders that set the heating system for a portion of houses"* — literally the control in this story. Today nothing checks it directly.

**5. Changing the setting must not recalculate anything.** In his words, changing a setting should influence the live simulation but **not** start a recalculation; asking for one is a separate instruction, and that is how LUX v1 behaved. This is the one point where our code does the exact opposite.

**6. The message coming back is small.** Doing the recalculation *"should not return a lot of data"*; each screen then asks for what it needs. Today one message of 1,030,981 bytes comes back whatever screen is open.

**7. The browser app decides how to show it** — but he does not describe how, because he put that outside what he set out to write.

**Where the appearance decisions live in this story: out of the message, and therefore in the browser app — but he says only the first half.** He states where they must not be. He does not say how the browser app should then be arranged, because he put that part outside what he set out to describe. By elimination there is nowhere else for them to go.

### Does he ask for two contradictory things?

No. He gives one clear instruction — the appearance decisions leave the message — and separately names one open point, hoping to *"find a happy medium where the API [= the message] stays data-centric but is still maps to the use cases of the frontend"*. Those do not fight: a message can be organised around what the screens need done, one message per need, while carrying no words, no kinds of control and no layout. He also lists the exact shape of the messages among the things he skipped for time, so the precise line is knowingly left undrawn rather than drawn twice.

There is one real collision, and it is between two of his own rules rather than between his instruction and his hope. It appears the moment anyone touches the field that records which kind of control draws a setting:

- his **naming** rule says do not invent new words for things the old AnyLogic app already named — and its word for one of those values is literally `CHECKBOX`, the name of a kind of control;
- his **other** rule says do not use loose text for things already known when the code is compiled — and obeying it means replacing `CHECKBOX` with a word describing what kind of number the setting holds, which the old app never had.

Both cannot be followed literally on that one field. His own document resolves it: keep the better name as a comment.

That field is worth seeing, because it states the whole problem by accident. `SliderKind.java` is 22 lines and its own comment reads:

> It tells the frontend which control to render **and** the engine which effect family applies.

One field, two jobs. Its five values are three unrelated vocabularies in one list: `ASSET_PERCENTAGE` — the value our example carries — says what the number *means*; `CHECKBOX` names a kind of control; `ENUM` says only that the value is one choice out of a list.

## The three stories side by side

| Step in the story | Ordinary practice | Our code today | Erik's document |
|---|---|---|---|
| Who knows the control's wording, kind and place | the browser app | the Java program sends it | out of the message; he does not say more |
| What the outgoing message carries | a setting name and a number | a setting name and a number | the same, but in a declared shape |
| What the listener does | changes the form only | that, plus much of the service layer's work | changes the form only |
| Who turns a big instruction into small ones | the service layer | `CatalogServer.java` and the catalogue files | the service layer, with automatic checks |
| When the engine recalculates | when asked | automatically, 220 ms after the control stops | only when asked — a separate instruction |
| What the returning message carries | numbers only | 1,030,981 bytes of every number for every screen | little; each screen then asks for what it needs |
| **Where the appearance decisions end up** | **in the browser app** | **in the Java program** (except on four screens that already ignore it) | **out of the message, so in the browser app** |

## The six kinds of decision, now that the stories have been told

The stories separate six different kinds of thing that travel from the Java program to the browser app today, using our one example throughout.

| # | The decision | For `household_heat_pump_pct` | What it is about |
|---|---|---|---|
| 1 | That a setting exists | there is a setting called `household_heat_pump_pct` | the simulation |
| 2 | What the setting does to the engine | it sets what share of the houses has an electric heat pump | the simulation |
| 3 | Between which limits the setting runs | 0 to 100, in steps of 1, unit `%` | the simulation |
| 4 | What the setting is called, in Dutch | "Woningen met warmtepomp (elektrisch)" | the appearance |
| 5 | Which kind of control shows it | recorded as `ASSET_PERCENTAGE` | the appearance |
| 6 | Where the control sits, and whether it is shown | tab "Warmte", heading "Woningen" | the appearance |

**Kinds 1, 2 and 3 belong in the message in all three stories.** The browser app cannot invent that this setting exists or that it stops at 100; only the Java program knows. **Kinds 4, 5 and 6 are the whole argument**, and both ordinary practice and Erik's document put them in the browser app.

Across the whole application, kinds 4, 5 and 6 amount to 37 setting names, 9 headings, 7 scenario names, 43 names on the company screen and 60 help paragraphs.

### Three fields that sit genuinely on the line

- **the unit** (`%` here, elsewhere kW or ha) — counted here as the simulation: the unit is part of what the number is, while how it is printed is appearance.
- **the step size** (1 here) — the simulation when the engine can only accept whole numbers; appearance when it only controls how smoothly a control drags.
- **whether a control is switched off, and the sentence saying why** — that it cannot be used is the simulation; the sentence explaining that to a person is appearance.

Nothing in the three stories depends on where these three land.

## What Ate's drawing adds on top of Erik's text

Ate's drawing in [issue #13](https://github.com/Zenmo/lux2/issues/13) is an attempt to **draw Erik's proposal**. It is not a second opinion, and therefore not separate evidence: where it agrees with Erik's text it is the same evidence drawn, and where it says more, that marks something the text left unclear or undecided.

It is faithful on the two things Erik states most firmly: the list of parts, and the idea that a general version is extended by a project-specific one. On three points it is **more specific than the text it draws**, and each of those is a question for Erik rather than an answer.

| # | What the drawing shows | What Erik's text says |
|---|---|---|
| 1 | The listener is written in Kotlin | *"I have no strong opinions… The Server can be written in Java or Kotlin"*, and keeping today's Java one *"is OK too"* |
| 2 | The browser app splits into a general and a project-specific builder | The parts that draw screens are **outside** what he set out to describe; he only says the browser app *"does its own configuration and state management"* |
| 3 | The browser app exchanges messages directly with the Java program | He lists a fifth part between them, inside what he set out to describe, with a full worked code example. The drawing has no box for it. |

Point 2 touches this note's question and cuts both ways: the drawing puts the appearance decisions in the browser app, agreeing with story 1 and story 3 — but as an addition by the person drawing, in an area the text excludes. Worth asking Erik directly.

## What is actually open

1. Where the line falls for the three fields listed above.
2. The naming collision on the field that records which kind of control draws a setting.
3. The three points in the previous section, put to Erik as questions about what he meant.

Worth carrying into the Monday debrief (card **A-05**).

---

*Re-run the vocabulary check with:*

```
node tools/vocab-scan.mjs "lux2-vault/About the code/Which side decides what the screen looks like.md" en
```
