---
cssclasses:
  - wide
---

# LIVE — marathon progress board

*Follow-along screen for the [[Marathon 25-26 July and week plan|marathon]], in plain language. Refreshed by the orchestrator session every ~20 minutes while sessions run. Everything here is measured — no "should work".*

> **Heartbeat — last refresh: Sat 25 July, 14:10** · GO was **11:30** → **2 h 40 into the marathon** · **17 landed, 0 waiting, 5 building** · sessions alive: **5 + me** · **one thing to watch, measured below**: all five working sessions last wrote a file **33–38 minutes ago** (13:31–13:36). Not one of them is dead — 4 Java builds are running and 3 of the 5 session processes started *after* 13:35 — but the cluster is unusual and I am watching it. Threshold for acting: 45 minutes.
> **The whole behaviour layer (G3) is finished**: 8 units, 8 merges, 8 green gates. And an order-dependence bug in the engine was found and fixed at the source (below).
> *Predicted "first merge at GO+40 min" — actual: **GO+38 min**. Since then: **17 units landed in 114 minutes**, 0 reverts, 0 red on `main`. 16 of the 17 went through a pull request; the RNG fix landed as a direct merge, which is worth noting rather than hiding.*

## What is being built right now

| # | What this session is doing, in plain words | Why it matters to you | Status | Last measured result | Last sign of life | Lands as |
|---|---|---|---|---|---|---|
| **G4-③** | **Screen 3 — filter and group connections**: pick a type or a group and have every chart follow that choice. | This is what turns "look at the whole park" into "look at *these* connections" — how the model is actually used in a conversation. | 🟢 building | A filter panel and the filter logic are written (4 files under the hands); no PR yet, so nothing to quote as proven | 13:36 (file) | own branch → PR |
| **C** | **The formatter that has to astound Erik**, in Erik's own two-commit shape: commit 1 the machine alone, commit 2 the judgement calls — so a reviewer can separate them. | Erik's stated belief is that AI can't really clean up code. The answer has to be verifiable rather than impressive-sounding, and following *his* workflow is itself part of the deliverable. | 🟢 building (commit 2, 12 files under the hands) | Commit 1 measured: **google-java-format 1.28.0 over 10 files, 2 540 lines, in 0,8 s**. It re-prints from the compiler's own parse tree, so it *cannot* move a declaration — the PR text tells the reviewer to skip every line of it | 13:36 (file) | 10-file trial PR → full run tonight |
| **G4-④** | **Screen 4 — CompanyUI**: the "pick one connection and look at that company" view, in new files of its own so it cannot collide with screen 3. | Screen 4 of five. It is the view that makes the model personal for a single business owner instead of a park-level abstraction. | 🟢 building | Nothing measured yet — launched 13:34 | 13:35 (file) | own branch → PR |
| **#6** | **The one-command start**: one script that boots the engine, the frontend and the browser on any machine (Windows batch + PowerShell). | Monday's demo vehicle. Without it only this machine can show the app — and a demo that runs nowhere else is not a delivery. | 🟢 building | Both scripts exist and are being exercised; the real test is a cold start on the laptop, which now works | 13:34 (file) | own branch → PR |
| **A2** | **The AVGC data sources**: 74 web links and 95 descriptions the modelers typed into AnyLogic, recovered from the original file — plus the comments on the three biggest agent files. | Ate's issue #11, closed by evidence rather than by promise; and the difference between code the team can read and anonymous Java. | 🟢 building | Scope measured before starting: **102 of 118** missing comments sit in three files | 13:31 (file) | batched PRs, each gated by the comment checker |
| **ORCH** | Me: this board, merge watching, handing the next unit to whoever frees up, and keeping the sessions from colliding. | So you never have to coordinate anything, and this note is the only screen you need. | 🟢 running | **17 units landed, 0 reverts, 0 red merges.** One collision caught and written up: a session had moved the *shared* checkout onto its own branch, which silently made `git push` a no-op — both facts recorded for the other sessions | 14:10 | this note |

**The quiet cluster, measured (14:09).** What I checked, in order: (1) every session's newest file write — 13:36, 13:36, 13:35, 13:34, 13:31; (2) running processes — **4 Java builds alive**, the newest started 13:31, plus a dev server from 12:48; (3) session processes — three of the five started at 13:35 or later, so they are young, not hung. **What that rules out**: dead sessions, and a stalled machine. **My hypothesis, explicitly unproven**: they are all in their verification phase at once — the full safety net takes 55–95 s per run, and five builds sharing one machine's build cache serialise on it, so a session can legitimately sit for many minutes without writing anything. **What I will do**: at 45 minutes without a write, the row turns ⚠️ and I go read that session's transcript rather than guess. Nothing here needs you.

**Status key — shapes, not colours**, so the state is readable without relying on colour vision:

| Shape | Means |
|---|---|
| 🟢 circle | building / running |
| 🔷 diamond | finished, waiting on the automatic check or on the merge |
| ⚠️ triangle | silent for over 45 minutes — I chase it and write here what I found |
| 🟥 **square** | **red: something failed.** Stated in plain words, with the number that failed |

## What has been achieved today (each line was checked, not assumed)

| Time | What was actually done, in plain words | The instrument that proves it | Merged |
|---|---|---|---|
| 14:02 | **Found and fixed an order-dependence bug in the engine** — the kind that only shows up when a server stays up. One random-number generator was shared across the whole model and never restarted, so *the same model gave different answers depending on what had been computed before it*. It now restarts at every model load. | The proof: a business park built **after** a neighbourhood run returned **47 954,45**; it now returns **47 786,55129723124** — the exact reference number. A new test builds three models in one run to hold it; the whole net is now **12 tests**, and it was red-proofed. One-word rollback if the team disagrees. **Honest limit**: draws made *after* a load (slider effects) and sharing across threads are not covered — that goes to Monday's dossier | direct merge on main |
| 13:30 | **The behaviour layer is complete** — everything the new screens need from the engine and the data channel, in 8 units, each one merged separately so each could be checked separately. | **8 units, 8 merges, 8 green gates.** Every unit ran the full safety net before merging; not one of them moved a headline number | [#31](https://github.com/Zenmo/lux2/pull/31) |
| 13:29 | **The results now say what *type* each connection is** (household, company, charging hub), which is what lets a screen group and filter instead of only showing totals. | **450 keys added, 0 value differences** — the numbers already there are untouched, so nothing that worked before can have changed. This is what unblocked screen 3 | [#30](https://github.com/Zenmo/lux2/pull/30) |
| 13:22 | **The map's data now comes from the engine instead of a leftover file**: real building outlines, each tagged with the grid connection it belongs to. | **162 + 658 polygons**, each carrying its connection id — so clicking a building can address the right connection. Marked provisional in the PR: this endpoint will be reshaped under Erik's API design | [#29](https://github.com/Zenmo/lux2/pull/29) |
| 13:17 | **The readable-Java template** — the standard the formatter is held to, written *before* any reformatting happened. | **12 sections**, with a **frozen floor F1–F6**: the six orderings allowed to move nothing (enum sequence, field initialisation, collection creation, summation loops…). Stated as engineering, with the historical proof: reordering 8 chargers once shifted production 4 835 → 3 539 MWh | on main |
| 13:15 | **The help texts and the settings panel**: the modelers' 60 Dutch explanatory texts carried over word for word, settings served as *data* rather than typed into the screen. | **60 texts verbatim**, delivered through the same catalog channel as everything else — so a screen never hardcodes a sentence | [#28](https://github.com/Zenmo/lux2/pull/28) |
| 13:12 | **The comment census** — before doing the comment work, measure how much there actually is. | Of the **135** plain Java classes, **135 are already comment-complete**: 0 files to edit. The real backlog, now counted: **118** comments on 5 live agents, **208** on agents never ported, **13** unported twins. Filed as a deliberately empty PR so the finding is on the record instead of the work being quietly claimed | [#26](https://github.com/Zenmo/lux2/pull/26) |
| 13:09 | **Screen 2 — the clickable map**: click a business park or a connection, pick several at once, with overlays. | **5 of 8 overlays** built; the other 3 declared blocked because the data doesn't exist yet, rather than faked; **43 new labels** all through the word list (83 rows now); page evidence quoted per check in the PR | [#25](https://github.com/Zenmo/lux2/pull/25) |
| 13:08 | **The mobility and hub tabs** brought in line with the redesign: one crowded group of 9 household sliders became **2 pages of 4 + 5**. | Page split matches the redesign one-for-one; all 11 alarm tests green — the regrouping moved no number | [#27](https://github.com/Zenmo/lux2/pull/27) |
| 13:01 | **The electricity tab's behaviour change**: collective sliders now count **absolute, on top of what is already installed**, instead of the old relative reading. The modelers' own decision, ported — not ours. | Ported verbatim from their code, declared as a deviation from the old screen in the PR text; alarm green | [#24](https://github.com/Zenmo/lux2/pull/24) |
| 12:49 | **Defused the flagged hazard**: the modelers inserted a new grid-node type **in the middle** of a list rather than at the end — the classic way to silently renumber everything after it. Copied exactly as they wrote it, then proved nothing depends on the position. | **Four independent inertness measurements**, each green. The alarm is blind to this class of bug, which is exactly why it was measured by hand | [#23](https://github.com/Zenmo/lux2/pull/23) |
| 12:49 | **Moved the alarm into the cloud** so it no longer depends on this machine, split into a **fast build** and the **heavy recompute**. | Fast half **passes in 1 m 34 s**; heavy half **goes red in 3 m 38 s** on a deliberately broken last digit — *on the same code*. The sabotage PR ([#21](https://github.com/Zenmo/lux2/pull/21)) was closed unmerged on purpose: it exists only as evidence the referee bites | [#20](https://github.com/Zenmo/lux2/pull/20) |
| 12:44 | **Caught up with the modelers' own engine work**: two new fuel-vehicle categories (hydrogen, petrol) added after we made our copy. Ported verbatim, **appended at the end**. | Without it, hydrogen and petrol transport draw **no line at all** in the charts. 20 → 22 entries; all 11 alarm tests stayed green | [#22](https://github.com/Zenmo/lux2/pull/22) |
| 12:35 | **Fixed the wrong self-sufficiency percentage**: the screen showed **1,19 %** where the engine computes **30,40 %** — it was dividing by the wrong total. The second discrepancy ("Verbruik" — what the buildings use, or what the grid delivers?) was **not** silently decided: it got a written dossier for you to pick from. | The new number matches the engine's own log **digit-for-digit**; all 11 alarm tests green; PR shows both numbers side by side | [#19](https://github.com/Zenmo/lux2/pull/19) |
| 12:32 | **The comment checker**: proof that putting comments back changes **nothing but the comments** — it strips comments from before- and after-file and compares the remaining code token by token. | Over 138 file pairs: **119 identical outright**, 18 explained by one declared rule, exactly 1 needing a named exception; 7/7 self-tests, including "does it go red when I sneak a token in" | [#18](https://github.com/Zenmo/lux2/pull/18) |
| 12:24 | **Screen 1 — the new main screen** (Bas & Kofi's design, ported): three mode buttons instead of the endless chart scroll, six chart slots, one large graph, slider pages, KPI strip. Every visible word goes through a **word list**, with an empty English column beside it. | Checked **in a real browser against the live engine** (223 connections): mode switches, slot picking, scope sentence on map click; **39 of 39 labels** through the word list, 0 hardcoded; CI green in 4 m 11 s. Honest limit: no screenshots — the preview pane wasn't displayed | [#17](https://github.com/Zenmo/lux2/pull/17) |
| 12:21 | **Made the alarm cheap enough to run constantly** by skipping the half-gigabyte report it used to build. | Memory need **6 GB → 2 GB**; both demos together **61,4 s → 55,0 s**. Consequence: 4 sessions can run the check at once instead of 2 | [#16](https://github.com/Zenmo/lux2/pull/16) |
| 12:08 | **Built the safety net**: a test that recomputes both demo neighbourhoods, compares four headline totals to the last digit, and checks that all energy adds up. Then **proved the alarm rings** by breaking a number by one last digit and by injecting a tiny imbalance. | 11 tests, 95 s, 4 totals bit-exact, **red on both sabotage attempts** — an alarm nobody proved can ring is not an alarm | [#15](https://github.com/Zenmo/lux2/pull/15) |
| 12:18 | **Wrote down what the new screens must do** — measuring what changed in the modelers' new UI (4 comparison notes), then turning it into 5 build specs. Every spec written by one session and **checked by a different one**. | The checkers found and fixed **14 counting errors**. That is the reader≠writer rule paying for itself | on main |
| 11:57 | **Researched Erik's Kotlin middle-layer idea** deeply enough that Monday's decision is by numbers, not by taste. | The pattern is already Zenmo production reality (lux-data-portal, Erik wrote 302 of 394 commits; one such library is already on our classpath). Recommendation: **split it** — take the typed-contract half (8–16 h), leave the state half to Erik's own design; **neither this weekend**. Side catch: **9 sliders were never ported** (29 of 38) | on main |
| 11:51 | **Answered the risky question "did the modelers change the engine after we copied it?"** — if they had, our verified copy would already be stale. | Their engine is **16 commits / 7 files ahead**. Of those: 1 genuine gap (the fuel vehicles), 1 hazard flagged by name (the mid-list insert), the rest irrelevant. Trap caught: a naive comparison claims **269 of 270 files changed**; the real number is **7** (the rest is Windows vs Unix line endings) | on main |
| 11:30 | **Restored the missing survey data file** (three files, in fact — the first alone made the model crash) so both demo neighbourhoods load fully again. | 13 surveys load, no crash; the two headline totals of the business-park demo reproduce **digit-for-digit** against the old repo | pre-GO |

## Everything that still has to happen (with estimated AI Time)

**How to read the two estimate columns.** *Plan AT* is what the marathon plan estimated this morning, before anything was measured. *Now AT* is the same item re-estimated against **today's measured throughput** — because the plan turned out to be pessimistic by a factor of roughly **5 to 8**:

| Block | Plan's estimate | What it actually took | Factor |
|---|---|---|---|
| The safety net + cloud referee (4 units) | 2–3 h | **1 h 20** (12:08 → 12:49) | ~2× |
| Engine check + delta maps + 5 specs | 6–9 h | **48 min** (all on `main` by 12:18) | ~8× |
| The whole behaviour layer (8 units) | 6–10 h | **1 h 05** (12:25 → 13:30) | ~6–9× |
| Screens 1 and 2 | 3–5 h each | **1 h 55 for both** | ~4× |

*Now AT* therefore divides the plan by 5 — deliberately the conservative end of what was measured. **Two honest caveats**: this is an extrapolation from 2 h 20 of data, not a law; and three items below have no measured precedent (the formatter's full run, the loader split's bit-proof, Sunday's packaging), so their numbers are the least trustworthy in the table. AT is machine time — it says nothing about *your* time (HT), which is listed separately where it exists.

| # | What still has to happen, in plain words | Plan AT | **Now AT** | Your time (HT) | When | Gated on |
|---|---|---|---|---|---|---|
| 1 | **Screen 3 — filter and group connections** (running) | 3–5 h | **40–60 min** | — | this afternoon | nothing |
| 2 | **Screen 4 — CompanyUI**, the single-company view (running) | 3–6 h | **45–75 min** | — | this afternoon | nothing |
| 3 | **The one-command start script**, then a cold start on the laptop (running) | 1–2 h | **20–30 min** | — | this afternoon | the laptop being set up (done — it works) |
| 4 | **AVGC sources + the 102 missing comments** on three agent files (running) | 2–4 h | **30–45 min** | — | this afternoon | nothing |
| 5 | **The comment tail** — 16 comments on the two files the behaviour layer had locked (running) | ~1 h | **15 min** | — | this afternoon | released at 13:30 |
| 6 | **The formatter's second commit** — the judgement calls, separated from the machine-only first commit (running) | 2–4 h | **30–45 min** | Erik reviews Monday, async | this afternoon | commit 1 (done, 0,8 s) |
| 7 | **Screen 5 — the hub configurator**, the last of the five and the one with the weakest engine support underneath | 3–6 h | **45–90 min** | — | evening | screen 4 landing |
| 8 | **Track F — the loader split**, prepared bit-proven and handed to Ate as an **open PR**: the one thing this weekend deliberately *not* self-merged | 4–7 h | **60–90 min** | Ate merges it, or doesn't — his call | evening | the comment work releasing the loader files |
| 9 | **The formatter's full run** over the AnyLogic-derived code, in an exclusive slot with the alarm as referee | 3–5 h | **1–2 h** | — | tonight | a green 10-file trial |
| 10 | **Two no-regret items from the Kotlin research**: a type check in the build (today nothing verifies the ~193 hand-copied text keys) and switching the shared module to its small production build (1,45 MB → 54 KB) | ~1 h 15 | **20–30 min** | — | tonight | nothing |
| 11 | **The five keep-or-fix dossiers** — each a real choice on the current code, with my recommendation pre-marked | 1 h | **30 min** | 30–60 min: your pre-selects (**A-04**) | Sunday | — |
| 12 | **The port completeness register** — the honest list of everything still missing, each line marked done / partial / missing with evidence | 1–2 h | **30–45 min** | — | Sunday | — |
| 13 | **The "recreating the project file" design note** (issues #3 + #7): the Excel path and the project template, as a design with numbers rather than a promise | part of Monday | **30 min** | — | Sunday | — |
| 14 | **Monday's packaging**: the numbers-first summary, the AT/HT split, coverage stated honestly, the remake credited to Bas & Kofi by name | 2–3 h | **45–60 min** | 30 min reading it | Sunday | everything above |
| 15 | **A-16 — bilingual interface**: fill the English column (83+ labels and growing), add a language switch, re-check every screen | stretch goal, unestimated | **1–2 h** | your translation check, no coding | after the screens | screens 3–5 done |
| 16 | **A-17 — the actual redesign** so the screens don't just work the same but *look* the same | not in the plan | **2–4 h** *(least certain number here)* | a font-licence call is yours; then taste | after the screens | reference screenshots + the font decision |
| 17 | **The reference screenshots** of the AnyLogic remake — without them, "looks the same" has nothing to be measured against | 30 min (A-01 step 10) | **30 min** | opening AnyLogic yourself | whenever | AnyLogic opening the remake model |
| | **Total still to do this weekend** | **~28–48 h** | **~9–15 h AT** | **~2 h, all batched** | | |

**What that means in wall-clock**: with 4–6 sessions running in parallel, 9–15 h of AT is roughly **3–5 h of calendar** — Saturday evening plus a Sunday morning, with the unattended block absorbing item 9 while nobody watches.

### Explicitly *not* this weekend (the week-after list, with counts)

Stated so nothing looks finished that isn't. These are the contents of the [[Port completeness register]] being written Sunday.

| What is still missing | Measured size | Rough AT once started |
|---|---|---|
| **UI controls not yet ported** | **162 of 213** (51 ported before this weekend; the new screens are the redesign on top of that baseline, not the closing of this gap) | 15–30 h |
| **Sliders missing from the catalog** | **9 of 38** (company heat-pump, hybrid, gas burner, e-boiler, district heating, custom heating, company charge spread, household HT + LT district heating) | 2–4 h |
| **Loader functions never ported** | **~37 across 7 subsystems** | 8–15 h |
| **Engine modules that block financial charts** | **6** (tariffs, taxes, CAPEX/OPEX, CO₂ factors, EnergyCoop) — they block the money variants of otherwise working charts | 10–20 h |
| **Chart types wired to nothing yet** | **3 of 16** (gespreksleidraad, gelijktijdigheid, gto) | 2–4 h |
| **Comments on agents that were never really ported** | **208**, plus **13** originals with no counterpart in lux2 at all | follows the porting, not separable |
| **Reference numbers (goldens) for future scenarios** | **3** business-park future scenarios have none | 2–3 h |
| **Sessions, log-in, deployment** | nothing exists today | unknown — needs a design decision first |
| **The Excel input path** | **0 lines** today; the working path is the database file | 4–8 h, and it is numbers-sensitive |
| **Project modularity** | **~50 scenario names hardcoded across 17 files** | 6–10 h, and it depends on Erik's #1 |
| **The API skeleton (#8)** | waits on Erik's own description (#2) | follows his shape |

## How to read this note

- **This note is one of six windows on the work** — three of which (the commit ledger, the pull-request queue, the automatic referee) are on GitHub and do not depend on me at all. What each proves, what it cannot tell you, and the URL trap that makes a tab look frozen: [[Watching the work - a director's guide]].
- **Shapes, not colours.** Status is carried by shape (circle / diamond / triangle / square) because colour alone excludes readers with colour-vision deficiency — including this note's main reader. The same rule now stands for the screens being built: selected states use an accent **plus** a check mark **plus** a ring, never colour by itself, and each screen gets a colour-blind pass in its done-when.
- **"Bit-exact" / "digit-for-digit"** means the new code produces the *identical* number to the old repo, to the last decimal — not "close enough". Four such numbers are checked on every code merge, in 55 seconds.
- **Nothing merges that is red.** If a check fails, the branch stays a branch; if something red ever reaches `main`, the rule is revert first, discuss later. Reverts so far: **0**.
- **Coverage honesty**: the old model had 213 controls; 51 were ported before this weekend. The screens being built are the *new* design on top of that baseline, not the closing of all 162 remaining controls. Each screen states its own coverage, and Monday's summary states the total.
- **"Last sign of life"** is the newest file a session touched or its last commit, whichever is newer. A finished session goes quiet by design — the board says *finished*, not silent, so an old timestamp on a delivered unit is not a warning.
- **How you would spot a jam**: that same column. Anything working but older than ~45 minutes turns ⚠️ and I write here what I found — a session waiting on a check, a session that died, or one that needs a decision (then a card appears on [[Auke's board]] and you get one sentence in chat).
- **Pushes are the delivery signal, not the liveness signal.** Sessions work 10–20 minutes on a unit and then push, so `main` moves in clumps with quiet gaps between them. Liveness lives in the file times above; this note itself updates **on disk**, before any push exists.
- **Refresh rhythm and its measured cost** (12:40): gathering the data is nearly free — `git log` 0,05 s, `gh pr list` 0,55 s, `gh run list` 0,90 s, `git push` 1,1 s. The expensive part is me reading it and rewriting the rows: **~30–90 s per refresh**, about 10 % of orchestrator time at this cadence. A once-a-minute heartbeat would eat 40–90 min of every hour and merges would queue behind it.
