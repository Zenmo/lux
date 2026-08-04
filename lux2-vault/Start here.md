# Start here

*The cockpit: where do we stand right now? One screen, always current. Everything else is one click away in the index below.*

## The project

**LUX Energy Twin v2** (`C:\dev\lux2`, GitHub `Zenmo/lux2`) — the team's shared, AnyLogic-free home for the energy twin: verbatim-ported engine, Gradle backend, JSON API, Svelte frontend. What it's *for*: [[Strategy — LUX v2]]. The code tree: [[Repo map]]. How to watch the work yourself, without trusting a status line: [[Watching the work — a director's guide]].

## Where we stand (2 August 2026)

- **Everything open on GitHub is now in one ordered list**: [[State of play — everything open on LUX2]] — the seven issues assigned to Auke, the three open pull requests, the six people owed an answer, and the order to work in. Three things in it are urgent because Ate's [PR #74](https://github.com/Zenmo/lux2/pull/74) lands on `main` on Monday: our branch has to catch up with `main` first (two commands, [[The branch and main — why the 208 conflicts are false]]), PR #74 carries a folder-name collision that breaks any Windows copy, and [PR #39](https://github.com/Zenmo/lux2/pull/39) is still sitting in Ate's review queue 13 days after Auke withdrew it verbally.
- **The team's written rules are in the vault**: [[Zenmo development conventions]], exported from Nextcloud on 2 Aug, with the six pages verbatim in `How we work\Zenmo conventions\`. Their commit format now wins over the old house style ([[Workflow]] updated). Their "avoid Tailwind" line is with Erik for discussion before it stands as policy.
- **The team's feedback on the new screens is sorted, and the seven agreed points are built** (`7927219` on `ui-remake-part2`). Naud, Bas and Peter wrote 24 remarks in [issue #14](https://github.com/Zenmo/lux2/issues/14); Auke answered every one; [[Feedback on the new interface - sorted into three piles]] sorts them by what acting on them costs. The seven with nothing open are in the app: the four type buttons and the page pager left the Scenario card and now head the sliders they steer (seam **0 px**, both boxes **332 px** wide); every chart is as wide as its panel allows and none stand side by side any more — **410 px** each against **183 px** in a pair, **0** pairs left over nine result tabs; the type pictures are **30 px** instead of 19 and the word under them fits on **one line**; the slider percentages are black instead of teal; and **"afname" reads Import, not Offtake, in 49 strings**, with **0** visible "offtake" left in the English interface. Gates: svelte-check **186 files, 0/0**, build **2,71 s**, `gate-commit.sh` **GREEN in 12 s**, 0 browser errors in both themes. **What is left of that issue**: six remarks need one written-out question answered first (three of them by Auke), six need research or more than one person — the floating-panel question is the parent of three of those.
- **The graph runs along with the year, and nothing on the screens says "nog niet gebouwd" any more** (night of 28→29 July, 10 commits on `ui-remake-part2`, `bd518a7`…`dd15407`). Energie → Profielen → **Live simulatie** plays the whole computed year on a clock — play/pause, back to 1 January, speeds 0,5× / 1× / 4× / 12×, four windows and a slider to any moment — reading the same cursor as the sun, so the map and the graph move together. Measured: **4,8 simulated hours per real second at 4×**, the line grows exactly to the cursor (hour 600 → 101 points, 4.117 → 687), and **31 updates in 3,02 s, all merge-only, zero full redraws**, so the flicker of 27 July cannot recur. It is playback of an already-computed year and says so on screen. The eleven places that admitted a gap: **nine now carry real numbers**, two were taken off the screen because no engine field can fill them (card **A-50**). **0 occurrences of the phrase anywhere under `frontend\src` and 0 in the built bundle.**
- **Every box is round on all four corners again** (`37e2f09`), at the team's request: the four radius tokens are single values, 15 declarations went back, and `tools\corner-audit.mjs` is deleted. Measured in the running app, both themes, 0 browser errors: **0 boxes left with a squared top-right** (dark 59 rounded / 21 circles, light 67 / 23). Glued tabs keep their joined edge square, which is what makes a tab read as attached.
- **The app runs, and the interface is the AnyLogic one.** Step 1 of the interface is on `main` (`4dc00ed`, referee GREEN twice), with rounds 2 and 3 of corrections on top of it (`877aec1`, `11ecda9`) and two broken screens repaired (`93fcfe8`): a white top bar **29,6 % shorter** (81 → 57 px), words on it replaced by icons that say their name on mouse-over, the six sub-tabs on one row, the left column as one card, and both logos dropping out one at a time instead of letting the bar wrap — **0 px of overflow at every window width**, against 334 px running off the screen at 700 px before. Gates on the newest tree: svelte-check **183 files, 0 errors, 0 warnings**; build green in **~2,6 s**. Running app: `http://localhost:5175`.
- **The interface is English end to end.** 1113 rows in the word list, best-guess English on every one; walking the app on **EN** leaves exactly one Dutch text on purpose (the language switch's own tooltip) plus five names the *engine* sends, which need a backend change. To correct a word: type a better English in [[Worksheet - UI terms NL-EN]] — since A-48 the one and only sheet, five columns, with the *Screen* column that says where a row appears — and tell any session "ingest the term sheet".
- **The map no longer flickers, and 3D+ colours per building** (`bebfc2f`, `bfb6a34`). Background rebuilds went **11 → 0 per second**; in 3D+ every roof now takes its own building's colour, the same one the flat map gives that building — **384 of 384** roofs in the Woonwijk, **141 of 141** on the Bedrijventerrein, none wrong. Honest limit on both: this machine's browser pane does not composite, so these are measured out of the running app, not looked at.
- **Nothing computes by itself any more, on either screen** (`51c6a50` for the company screen, `2dda8bf` for the main one). Moving a slider or picking a scenario **queues** it; the grey banner that already said *Klik hier om een jaar door te rekenen* is the button that runs the lot. Measured on the business park: two sliders = **0 requests**, the run = **exactly 1**, 12,9 s. Out-of-date results say *verouderd* in words and then grey out — **charts included**, which is the half that had to be built twice. **A queued change survives an F5**: measured **0** recomputes on reload, where every refresh used to cost a full year run nobody could see. The live view keeps playing and says which run it is showing, because it replays an already-computed year rather than calculating one.
- **Erik's API design is now scored against the code** (28 July): [[Evaluation - how much of Erik's API design is built]]. His document separates into **14 asks — 0 fully met, 8 half-built, 4 missing, 2 doing the opposite**. The two opposites are the server deciding what the screen looks like, and a main-screen slider still starting a full-year run by itself. Better than it sounds: **~7,500 lines already sit where the missing middle layer belongs**, so that job is naming and moving rather than building. Nothing was built or changed — the note is a reading of the code plus 23 proposed work packages.
- **The chart menu is one menu now** (`ec98b16`). The six-button ceiling and the indented second row that caught its leftovers are gone from the code; every chart of a mode is an equal button in one strip that wraps. Measured on the Bedrijventerrein, 0 browser errors: Energie **9 buttons on 2 lines (7 + 2)**, Financieel 4 on 1, Duurzaamheid 1 on 1, **0 px** sideways overflow, **0** clipped labels. The ceiling was AnyLogic's, because its six buttons were shapes on a canvas it could not add to while running. Account: [[Analysis - where the results menu deviates from AnyLogic]].
- **The right column exists twice as a try-out page, one for each argument.** [[The right column, ten ways]] (port 5180) draws it in ten *looks*; [[Choosing a chart, eleven ways]] (port 5181) makes the *picking* work eleven different ways with icons in place of words. Neither is the app, neither can ship, both are meant to be deleted once chosen. The second is the one to answer first.
- **What is in flight** — the live list, not a copy of it: [[Task board]]. What happened when and how it was checked: [[Log]].

## What's waiting on you

Lives in exactly one place: **[[Auke's board]]** — the kanban cockpit in `Personal (Auke)\`.

## Next

- **Monday, with Erik and Ate**: the debrief (card **A-05**), carrying [[Monday update — the weekend in numbers]] and, for Erik personally, [[Engine requests — what the screens still need from the API]] — the six things the screens still need from the server, each with its measurement — plus [[Evaluation - how much of Erik's API design is built]], which answers his own design document point by point.
- **The decision cards above** decide what gets built next in the interface; nothing else is blocked while they wait.
- **Auke's taste pass** (card **A-17**, ~30–45 min): open the screens and say what you don't like. Every remark becomes a to-do item.
- **A way to settle the looks instead of arguing about them** (card **A-53**): one block of the screen gets a page of its own, three looks side by side, labelled A/B/C. Written up, costed and nothing built: [[Proposal - a try-out page for one part of the screen]].
- **On the [[Task board]]**, unblocked and next in line: the sweep of older notes for process-talk, and icons-with-mouse-over-words for the three remaining button rows (the six sub-tabs, the three big tabs, the four type buttons) — that one starts with a decision, not with code.

---

## Where everything is

Five areas, each with its own index; the index lists everything in it. This is the short list — the notes worth knowing about.

- **[[Index - the code notes]]** — `About the code/`: how the app is built and what talks to what. **If you write code, this is the only area you need.**
- **[[Index - working now]]** — `Working now/`: the live boards, the open plans, the worksheets waiting for an answer.
- **[[Index - how we work]]** — `How we work/`: the working agreement, the decisions behind it, the lessons and the research.
- **[[Index - the archive]]** — `Archive/`: finished plans, delivered reports, session records. Nobody has to read it.
- **[[Auke's board]]** — `Personal (Auke)/`: the only cockpit for what Auke has to do. Binds nobody else.

### In the root

- [[Workflow]] — the working agreement: what every session does, when it commits, how a decision is put to Auke. Loaded into every AI session, so its path never moves.
- [[About this vault]] — the front door for Erik and Ate: what this folder is and which parts concern them.

### The code — `About the code/`

- [[Repo map]] — what lives where in the code tree, and what talks to what.
- [[Contract inventory — the 9 API endpoints]] — what the frontend asks the server, and what comes back.
- [[Engine requests — what the screens still need from the API]] — the six things the screens still need from the server, each with the measurement behind it. The note to hand Erik.
- [[Reference — the scripts in this repo]] — all 25 helper scripts we wrote, what each is for, and whether anything still runs it.
- [[Port completeness register]] — how much of the AnyLogic original has been carried over, and what has not.
- [[Reference - AnyLogic screen atlas]] — the original app's screens, the reference our screens are measured against.
- [[Research - UI text management (NL-EN)]] — how the words on screen are stored, checked and translated.
- [[Kotlin middleware — Track K research]] — the middle layer between the Java engine and the Svelte interface: what it would buy, what it would cost.
- [[Machine 2 setup]] — getting a second machine to build and run everything, click by click.

### Working now — `Working now/`

- [[Task board]] — what still needs doing, what is in progress, what is done.
- [[Log]] — what happened when, and how it was checked. Newest on top.
- [[Delivered]] — which output exists, where it is (full path), and which version is "the good one".
- [[Plans]] — every plan as its own note, with its status.
- [[Architecture review — LUX v2 forward plan]] — 30 agents, 164 judged findings: what the port still owes, and where the real structural debt sits.
- [[Monday update — the weekend in numbers]] — where the rebuild stands, for Erik and Ate, numbers first.
- [[Analysis - where the results menu deviates from AnyLogic]] — why our chart menu shows more than the original's, chart by chart.
- [[Proposal - a try-out page for one part of the screen]] — how to see three looks for one block of the screen side by side without touching the app, what other teams do, and how Auke and a session work round by round on it. Waiting on card **A-53**.
- [[Plan - the simulation clock and the run button]] — the running clock and the stop-recomputing-by-itself asks, measured and costed.
- [[Worksheet - UI terms NL-EN]] — all 1113 words on screen, with the screen each belongs to and its English; type over a cell and a session ingests it. (Until 3 Aug there was a second, six-column reading sheet; A-48 folded its *Screen* column into this one and retired it.)

### How we work — `How we work/`

- [[Decision archive]] — what was chosen and why. Nothing open for Auke lives there; open items are on [[Auke's board]].
- [[Where a new note goes]] — which of the five areas a new note belongs in.
- [[Vault reorganisation — what changed and why]] — where a note you remember from the old layout ended up.
- [[Proposal — gate the commit, not the desk]] — why a session proves the commit it pushed instead of the files on its desk, and what it costs.
- [[How to Git]] — the commit-message template this repo follows.
- [[Watching the work — a director's guide]] — six independent windows on the work, how fresh each is, and what each one cannot tell you.
- [[Money meeting — what the rebuild proves]] — one page, no code names, for the money conversation.
- [[The rebase trap - how a pull request grew behind our back]] — how a pull request silently grew, and what stops it happening again.
- [[Research - Knowledge bases for humans and AI]] — the evidence behind how this vault is set up.

### The archive — `Archive/`

[[Index - the archive]] lists all of it. The pieces most often looked up again:

- [[Demo - Svelte in the AnyLogic order]] — before and after, with pictures, of the screens moving into the original's order.
- [[POC - corner shapes]] — the four corner try-outs and the shape that shipped.
- [[Monday debrief — input for Fable]] — the written handover of the weekend's work.
- [[Marathon progress board - the 25-26 July run]] — the follow-along screen of the weekend run, as it stood when it finished.
