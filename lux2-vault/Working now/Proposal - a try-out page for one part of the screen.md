# Proposal - a try-out page for one part of the screen

> [!success] BUILT, 29 July 2026 — for the **right column**, with **ten** alternatives instead of three.
> Auke's answer to card **A-53** was to build it: *"build this isolated html page for the right column… give me 10 alternatives based on how other designers do it."* It exists: **double-click `C:\dev\lux2\design-lab\start.bat`**, and the browser opens on eleven versions of the right column — today's, plus ten. What was built, what it measures and where it lies: **[[The right column, ten ways]]**. The choice now waiting is card **A-54**: which one.
> Everything below is the reasoning that produced it, and it stays true — with one deviation stated out loud: the evidence says **three** variants per round, and ten were built because ten were asked for. What that costs is in the new note.

*Can we put one block of the screen on a page of its own, see three looks for it side by side, and pick one — without touching the app? Yes. It is about an hour of build time for the frame and ten to twenty minutes per look. This note says how, what other teams do, where it lies to you, and how you and I would work together on it.*

**Where the numbers come from.** Nine agents on 29 July 2026: six read the open web (about 25 sources opened in full, including six research papers and the accessibility standard itself), three measured this repository on branch `ui-remake-part2` between `17fbc53` and `3f9fe45`. Three more agents then attacked the result — one on the repository facts, one on the working method, one checking every citation against its source. Where they found the first answer wrong, this note carries the corrected version and says so. Roughly 1.52 million agent tokens, 503 tool calls, 38 minutes of machine time.

---

## The answer in five lines

1. **One extra file, `frontend\lab.html`, plus a small `frontend\lab\` folder beside it.** It imports the *real* components and the *real* colour and spacing values, draws the chosen block three times, and labels the three boxes **A**, **B**, **C** in words.
2. **It rides the dev server you already run.** No new server, no new port, no change to the app: `http://localhost:5175/lab.html`.
3. **It cannot reach the shipped app** — the build only ever opens `index.html`. Measured: `frontend\vite.config.js` is 9 lines with no build section at all, and Vite 8.1.4's own code reads `rolldownOptions.input || resolve("index.html")`. *One exception, found by the attack pass, in the traps below: the styling scanner has a wider reach than the page builder.*
4. **The block is yours to name.** Three are being argued about right now: the left column with the sliders, the row of chart buttons top right, and the playback clock. Each needs a slightly different build — see the table.
5. **I produce and measure; you judge.** I cannot see this machine's rendered screen reliably, so I never say "cleaner" or "nicer" about a variant. I publish numbers; your eyes decide. That split is the whole method.

---

## What is normal elsewhere

Graded honestly: **[study]** = a controlled experiment, numbers below · **[practice]** = documented and widely done, nobody measured it · **[opinion]** = craft consensus.

### How designs get compared

| Rule | Why | Grade |
|---|---|---|
| Make several designs **before** asking for any reaction | 33 people, same total time, same amount of feedback: making three first produced 445 versus 398 clicks per million in a real ad campaign, and 24.4 versus 21.7 on a 50-point expert rating. About 12 %, one small study — [Dow et al., ACM ToCHI 2010](https://www.cs.cmu.edu/~spdow/files/PrototypingParallel-TOCHI10.pdf) | **[study]** |
| Show **all** of them, never only your favourite | 84 people: sharing three ads beat sharing the best one (106 clicks on 98,867 impressions versus 57 on 77,558) — [Dow et al., CHI 2011](https://hci.stanford.edu/publications/2011/PrototypingDynamics/PrototypingDynamics-CHI2011.pdf). And 48 people rated the *same* design lower and criticised it harder when it sat beside two others (9.08 → 8.13, p=.004) — [Tohidi et al.](https://www.billbuxton.com/rightDesign.pdf) | **[study]** |
| Put them **next to each other** on one page | Nobody tested this. The measured finding is "show more than one"; side by side is a convenience that removes the memory load. Corrected here after the fact-check flagged it | **[practice]** |
| **Three** per round | Three is the number all three experiments used. **No experiment anywhere varied the count**, so three has evidence behind it but is not a proven optimum. The fear that more choice paralyses people does not apply: two pooled reviews over ~12,000 people found the average effect of more options is essentially zero, and their "large" sets were 12 to 80 items — [Scheibehenne 2010](https://scheibehenne.com/ScheibehenneGreifenederTodd2010.pdf), [Chernev 2015](https://chernev.com/wp-content/uploads/2017/02/ChoiceOverload_JCP_2015.pdf) | **[practice]** |
| **Equal effort on every variant** — never a weak one to flatter a favourite | Adding a deliberately worse option measurably raises how often people pick the one it is worse than ([Huber, Payne & Puto 1982](https://academic.oup.com/jcr/article/9/1/90/1839380)). Tohidi's three were built "consistent in terms of fidelity, functionality and quality" — that control is why the criticism was worth anything | **[study]** |
| Hand the judge a **short written list of criteria** first | With one, a non-expert's feedback was rated as helpful as an expert's: how specific the wording was rose from 0.47 to 0.62 (d=1.74), and specificity correlated 0.63 with rated helpfulness. n=34, crowdworkers, and it measured *perceived* helpfulness — [Yuan et al., CSCW 2016](https://people.eecs.berkeley.edu/~bjoern/papers/yuan-crowdcrit-cscw2016.pdf) | **[study]** |
| Judge **blind**, in shuffled order | Every research team here hid the source and shuffled: 7 raters "blind to condition" in 2010, random order for 30 judges in 2011, blind again in 2016. It is how they ran their judging, not something they measured | **[practice]** |
| Write your reaction **before** asking anything | Reaction first, rationale second, so the maker's explanation cannot steer the judge — [Nielsen on design critique](https://www.uxtigers.com/post/design-crit) | **[opinion]** |
| Say what you **see**, not what to change | "My eye lands on the legend before the map" leaves ten ways open; "make the legend smaller" closes nine — [NN/g](https://www.nngroup.com/articles/derailed-design-critiques/) | **[opinion]** |

**One finding that sets the ceiling on the whole exercise, and it is not comfortable:** in the same study, showing three alternatives made people *better critics but not better designers* — the number of substantial suggestions did not differ. Expect a variant round to tell you reliably which one is worse and why. Expecting it to tell you what to build instead is expecting something the research says does not happen.

**And one that sets the pace:** in Dow's data, designs made later in a session were rated *more similar to each other* than designs made early (3.41 versus 2.97 over 14,850 pairwise judgements). Rounds 2 and 3 converge exactly when you keep going. Front-load.

### How an AI gets used as the one who produces the variants

| Rule | Why | Grade |
|---|---|---|
| Ask for the whole set **in one request, with a stated weight per option** | This is the correction the fact-checker caught: the first draft of this note said "ask in separate runs" and cited a paper that measures the opposite. [Verbalized Sampling](https://arxiv.org/html/2510.01171v2) asks for k options *in one call* and makes the model state a probability for each — 1.6 to 2.1 times more diverse, recovering 66.8 % of the model's own spread against 23.8 % for plain asking. Measured on writing and dialogue, **not** on layout | **[study]** |
| Write the **two or three things allowed to vary** down first, and keep a log | Copied from the most-adopted anti-sameness prompt in the wild ([Hallmark](https://github.com/Nutlope/hallmark)): a fixed list of structures, a log of the last 20, and a redirect when two of three axes match the previous output. That it actually raises diversity is measured nowhere | **[practice]** |
| **Never ask me which one is better** | Asked to criticise interfaces, a 2024 model produced 5,927 comments of which 776 — **13.1 %** — were valid; humans were preferred **81 %** of the time even after eight worked examples ([UICrit](https://arxiv.org/html/2407.08850v2)). Narrow reading: that measured *critique validity on single screens*. Nobody has measured a model ranking variants against each other, so treat it as unknown, not as demonstrated | **[study]** |
| **No commentary beside a variant that was not measured** | Feedback picked at random did worse than no feedback at all on clicks (157 versus 179 versus 203 for targeted). Honest other half: on the twenty-expert ratings random came out slightly *ahead* of nothing (15.1 versus 14.4) | **[study]** |
| **Save each variant to its own file; never regenerate one to look at it again** | A model can produce different output on a second run even with randomness switched off. Regenerating variant B may quietly give a different B, which destroys the comparison | **[practice]** |
| A **table of numbers** stands in for the eyes I do not have | One 2026 study measured a model's task success rising from 21.7 % to 28.3 % when it could see its own render — almost all of the gain in *spotting* problems, not fixing them. So the loss is real and bounded. That a numbers table substitutes for seeing is **not** measured anywhere; it is the best available stand-in | **[practice]** |

### How a throwaway stays a throwaway

| Rule | Why | Grade |
|---|---|---|
| Give the page an **owner and a deletion date on the day it is made** | The practice already has a name and a budget — a *spike*: the thinnest code that answers one question, "half a day is ideal", "we plan to throw away the code" ([c2](https://c2.com/xp/SpikeSolution.html)). Leftover exploratory code is an industry-scale cost: Uber built a tool purely to generate deletion patches and it produced them for **1,381** stale items over eighteen months ([Piranha, ICSE 2020](https://2020.icse-conferences.org/details/icse-2020-Software-Engineering-in-Practice/16/Piranha-Reducing-Feature-Flag-Debt-at-Uber)) | **[practice]** |
| **Import** the app's real styles; never copy the values across | A page that imports changes when the app changes and breaks when the app breaks. A copied page freezes a snapshot that can look perfect while the real screen has already moved, with nothing in the build ever complaining | **[practice]** |
| Write the decision down **before** deleting, in five parts: title · situation · choice · status · what it costs | The standard decision-record shape, and its stated reason is exactly our problem: teams either blindly accept or blindly reopen past decisions until nobody dares touch anything ([Nygard](https://cognitect.com/blog/2011/11/15/documenting-architecture-decisions.html)) | **[practice]** |
| Put the winner back in the **real** screen before anyone believes it | Looking at a piece on its own is how you reach awkward states fast; it is also how you miss conflicts that only appear next to its real neighbours | **[practice]** |
| **Do not install a component workshop for this** | Storybook is the default tool and on paper it fits (Svelte 5 + Vite 8 supported). Three reasons not to: its price is a second file per component kept honest forever; its lighter rivals are out (Ladle is React-only, Histoire's Svelte plugin still declares Svelte 3–4 against our Svelte 5); and its test add-on broke on precisely this combination in March 2026 (issue #34304, since fixed) — the point being that this class of breakage recurs. A workshop is a catalogue of many components kept alive for years; we want one block, three looks, judged once, deleted | **[opinion]** |

---

## The five ways to build it, side by side

Costs are **estimates unless marked measured**. The only anchor we own is the corner try-out of 26–27 July ([[POC - corner shapes]]): 3.8 + 5.1 + 6.9 + 8.6 minutes of build time for four styling-only variants, about 24 minutes for four.

| | What it is | Build time | How truthful | Can it ship by accident? |
|---|---|---|---|---|
| **A — one extra page, real components** *(recommended)* | `frontend\lab.html` + `frontend\lab\`. Imports the same `.svelte` files and the same `app.css` the app uses, draws the block three times in three labelled wrappers, each wrapper redefining the named values | ~45–90 min for the frame, then 10–20 min per look | Truthful for free on anything that is a *value* — colour, spacing, type, radius, border — because it imports the real thing. Four ways it can lie, all in the traps below | Strongest of the five, and structural: the build never opens the file. One hole, in the traps |
| **B — same page, a forked copy of the component per look** | As A, but each look gets its own copy of the component, so the *markup* can differ: nine buttons in two rows versus six in one versus a dropdown; icons versus words | A's frame + 20–40 min per fork | Higher for questions of structure. Its lie is the opposite one: a fork is a snapshot and starts drifting the moment someone edits the original | Same as A |
| **C — one self-contained file, opened off disk** | A single `.html` in a scratch folder outside the repository, markup hand-copied, styles linked from the built stylesheet | 60–90 min, then ~10 min per look | Lowest, and the bad kind of low: what you judge is a replica. No Svelte behaviour at all. Measured upside: fonts do load from a `file://` page, and it can still reach the engine (it answers with a permissive cross-origin header, status 200) | Absolute — it is not in the repository at all |
| **D — a hidden address inside the running app** | `http://localhost:5175/?lab` mounts a lab component in development only. There is no router in this project, and `#` already carries the app's state, so `?lab` is the only clean hook | 20–30 min to wire, plus the lab itself | Highest **if** the block needs the map or a real chart under it — the only option that shows a canvas honestly | Real but weaker in kind: it is a line of code someone can get wrong, and it edits a file that ships |
| **E — a branch, a separate checkout and its own server per look** | What we did for the corners: four branches, four checkouts, four ports | **Measured: ~24 min for four looks**, one evening | Perfect — each look is the whole app, running | Strongest on paper, weakest in practice: the sweep only safe-deletes branches already merged, so a throwaway branch is never cleaned automatically. Last time it left a packages folder in each checkout and four dead launcher entries. Disk measured now: ~520 MB per look |

**Which for which block** — measured 29 July by counting how each component is written:

| Block | Written in | Right option |
|---|---|---|
| **Left column, the SCENARIO rail** — `ControlPanel.svelte`, 548 lines (+ the scenario list, four type buttons, sliders, the ⓘ buttons) | Named values: 82 reads against 32 class attributes. Pulls 9 modules / 2,980 lines, **no chart library, no map library** | **A** — a value swap really moves it |
| **Chart buttons top right** — `ResultsPanel.svelte`, 1,760 lines, driven by the 247-line list in `results.ts` where `MAX_CHART_SLOTS = 6` and the energy list has nine entries | Utility classes: 183 class attributes against 119 value reads. Pulls 22 modules / 7,848 lines **including the chart library** | **B** — a value swap barely moves it |
| **The playback clock** — `LiveSimControls.svelte` 162 lines + `LiveSimChart.svelte` 475 | Takes **no properties at all**; the chart takes four, all present in the snapshot on disk | **A**, and it is the easiest of the three — it can be shown completely truthfully with no engine at all |

One component ties all three together: `SegmentedControl.svelte` (298 lines) is used **27 times across 10 files** — it is the scenario list *and* the four type buttons *and* the six chart slots *and* the speed picker *and* three switchers in the top bar. Restyling it changes four areas at once. Its own header already encodes [[Colour never carries meaning alone]] with four simultaneous cues for the selected segment (filled background, a large brightness step, weight 800 against 600, a lifted card shape); any variant has to keep at least three of them.

---

## How you and I would work on it

The starting fact this is built around: **I cannot see.** I can read the page's structure and every computed styling value exactly; capturing a picture of the map pane on this machine is unreliable. So I produce numbers, you produce the verdict, and neither of us pretends to do the other's job. I never write "cleaner", "better" or "nicer" about a variant, and when I need to know something visual I ask a yes-or-no factual question ("on B, is the small ⓘ button visible?"), never an opinion question.

**Once, at the start** *(my time ~1½ h · your time ~5 min)*

0. **The instrument test, before any design work.** Two deliberately different boxes on the page; I read back their computed spacing, type size and colour; you confirm one yes/no fact that only holds if the reading is right. If that fails, I say so and we downgrade honestly — your eyes become the only instrument and the numbers table is dropped.
1. I build the page and give you the exact address in one line, plus the proof it cannot ship, **run as a build, not quoted from an old one**.
2. You open it once and confirm you see a large **LAB PAGE** banner. This check matters: a mistyped address silently serves the *real app* instead of an error.

**Per round** *(my time ~½–1 h · your time ~15 min)*

3. **You name the block and the feeling.** One sentence, plus two or three word-pairs: dense or airy, quiet or loud, plain or decorated. No design words needed — the vague ones are the useful ones.
4. **I offer five to seven things that could vary**, each with the number behind it; **you cross out all but two or three** (~2 minutes). This matters: whoever writes the choice set decides more than whoever picks from it, and I am a measured 13 %-valid judge of interfaces.
5. **One thing varies per round, three points on it, everything else held identical and stated as held.** Round 1 varies density only; round 2 varies emphasis only, at the density that won. That is what turns "we chose B" into "denser wins, at level 2" — a sentence that survives into the decision note and answers the next argument. It is the difference between settling this once and settling it again in September.
6. **The current screen is always one of the three, unlabelled.** If it wins, the argument closes at zero cost. Today's loop cannot return that answer; this one can.
7. **Before you look**: I publish only the pass/fail floor, so a failing variant never reaches you. The differences table comes *after* you have written — numbers anchor at least as hard as prose.
8. **You look and write before you ask.** Per box, three lines: one thing you like, one thing you wish were different (**"nothing" is allowed**), optionally one "what if". Then one required line: *if we shipped one of these tomorrow, which letter — and what single change would you want in it?* **"None of them, because X" is a valid answer** and ends the exercise.
9. **Erik and Ate write theirs on the same page, blind, before seeing yours** (~10 min each). You still decide alone and the note records that you did. This is the cheapest fix for the actual complaint: a decision you reach alone in a private page does not end an argument you are one party to — it moves it to the next review.
10. **I translate and do not argue.** I apply my best reading of each wish and build the next round, saying in one line what I read it as. I ask a clarifying question only when two readings would look opposite — at most one per round. You react to the built thing, which is what you can actually judge.

**It stops — whichever comes first**

- You name a winner.
- A round produces no wish that lands on an untried point of a logged axis. *(Checkable against the log, no judgement needed.)*
- **Three rounds, no winner.** Then it is not a question about how the block looks, and it goes back to you as a different question: what is this block for, and who is it for. A fourth set of variants at that point is the failure, not the fix.
- **A tie**: the variant closest to today's screen wins, because it is cheapest. Written down now so it is not negotiated at the moment it bites.

**Closing — the same for all four endings, including "no change"**

11. One decision note in the vault, five parts, written *before* anything is touched. "We changed nothing, because X" is a decision and is the one most worth recording.
12. I implement the winner as an ordinary unit of work, commit it naming the files, and look at it inside the real screen.
13. I delete the page and prove it with numbers in the closing line.

---

## The words you can steer with

You do not need design vocabulary. Say the vague word; I turn it into numbers and report both.

| What you say | What it moves | What I can print without seeing anything |
|---|---|---|
| "cramped", "give it air", "more breathing room" | padding, margin, gap, line height | the four numbers, before and after, per box |
| "denser", "fit more in", "it wastes space" | the same four, downward, plus type size | the same |
| "this should shout louder", "this should step back" | type size, weight (400 / 500 / 700), text lightness, border thickness | the ratio between levels, and the contrast of each |
| "the wrong thing catches my eye" | which element is largest, heaviest, most contrasty | a ranked list of the elements by each of those |
| "it feels restless", "it zig-zags" | shared left edges, spacing drawn from one small ladder | how many distinct spacing values appear, and which break the ladder |
| "things that belong together don't look together" | space around a group versus inside it | a straight numeric comparison — outside must exceed inside |
| "busy", "noisy" | how many *different* treatments appear | counts of distinct type sizes, weights, border widths, colours |

Two phrasings that are worth more than all of the above: **"my eye lands on X first"** and **"I wish X were different"**. Both name what you see instead of what to change, which leaves me ten ways to fix it rather than one.

---

## The floor every variant must clear

Pure arithmetic from computed values — I decide these with no eyes involved, and a variant that fails never reaches you.

| Floor | Number | Where it bites here |
|---|---|---|
| Text contrast | **4.5:1**; 3:1 for large text (18pt ≈ 24px, or 14pt bold ≈ 18.5px) | grey "quiet" text on a tinted panel is the usual casualty |
| Everything that is not text — borders, icons, map symbols, chart lines | **3:1** against what sits next to it | the hardest one on a map, by a distance |
| Anything clickable | **24 × 24 px**, or spaced so a 24px circle on each does not touch its neighbour's. Five named exceptions, of which "inside a sentence" really fires | the ⓘ buttons and the small chart-slot buttons |
| Keyboard focus | must be visible, and not hidden behind a sticky panel | the first thing a "cleaner look" variant deletes |
| Layout survives narrow | no two-direction scrolling at 320px wide | the left rail |
| Layout survives text-spacing overrides | line height 1.5×, paragraph 2×, letter 0.12×, word 0.16× | dense variants |

All Level AA of WCAG 2.2. **Do not let anyone swap in the newer perceptual contrast maths**: it was pulled from the draft in July 2023 and the April 2026 draft still says the algorithm is "yet to be determined" — a model proposing a different threshold is inventing one.

**And the number that is not enough.** A passing contrast score says nothing about whether you can tell two colours apart: the formula measures brightness only. A 2025–26 study of 18 colourblind men rated red-and-green pairings around 2 out of 5 while blue-based schemes scored above 4.3 and three-way-spaced ones 3.8–4.5, and measured contrast only weakly predicted the rating. Three consequences, all built into the loop above: **no round may vary hue alone**; every variant carries a *meaning inventory* naming the non-colour carrier for anything that conveys state (any row whose carrier reads "colour" fails the round); and for every colour pair carrying different meanings I report their difference after a red-blind and green-blind transform as a number in the table. Then one yes/no question to you per round: *on B, can you tell the two states apart?* Standing rule: [[Colour never carries meaning alone]].

Honest limit: automated accessibility checking covers at most ~57 % of problems by the tool vendor's own study of its own tool, and the half it misses is the meaning half — including "this element's meaning is carried only by colour", the one that matters most here.

---

## Nine traps, each measured in this repository

The attack pass found these. Six were not in the first version of the plan, and two of them would have made the page half-work in a way that reads as a bad *design* rather than a bad *harness*.

1. **The styling scanner reaches further than the page builder.** The page builder only ever opens `index.html` — that part is solid. But Tailwind's class scanner is rooted at `frontend\` and scans `**/*`: measured, it walks 90 files, 18 of them outside `frontend\src`. So a utility class written *in the lab* is compiled into the shipped stylesheet even though the lab page itself never ships. Fix, and it costs nothing: **the lab writes plain CSS for its own wrappers, labels and grid, and no utility classes.** The imported real components keep theirs, which are already generated.
2. **The proof must be an act, not a listing.** "The built folder contains one HTML file" reads a machine-local folder from an earlier build, older than the components. The honest proof is one build with the lab present and one without, comparing the number of HTML files, the byte size of the built stylesheet and its rule count. Anything less is theatre.
3. **The named values are not evenly split between light and dark.** Dark declares 61, light declares 31; **30 names exist in dark only** — including the four tints of the left rail's context card, which is one of the blocks under discussion. So a variant wrapper must **not** reuse `data-theme` for its identity: it uses its own attribute and leaves the theme matching the page, or it re-declares all 61.
4. **Same address means shared browser storage.** The lab page and the app are one origin, and three modules write to it (theme, language, saved scenarios). A lab page that renders the theme toggle silently rewrites what your real app opens in. Rule: **the lab imports nothing that writes browser storage**; it reads the saved theme once, stamps it on itself, and prints which theme it is in.
5. **A mistyped address silently serves the real app.** The dev server falls back to the application rather than returning an error. That is what the big **LAB PAGE** banner is for — and the address gets pasted from my message, never typed.
6. **Nothing in this repository checks the lab.** The type check reads only `frontend\src`, and the word-list check hard-codes the same folder — which is exactly why the lab must not live there (a made-up label key would turn the shared check red). The flip side: a broken lab page fails silently and reads as a bad variant. Your banner check plus a browser console at zero errors is the only gate it gets.
7. **The desk is shared, and the commit hook will notice.** With the lab untracked, every parallel session that commits any Svelte file gets a leftover warning naming the lab's files — teaching sessions to scroll past the warning that exists to catch the [PR #39](https://github.com/Zenmo/lux2/pull/39) shape. With it tracked, it rides the branch. **Decide on day one and say which**; and if untracked, every variant is copied to the scratchpad the moment it exists, because a routine cleanup command would otherwise destroy the comparison irreversibly.
8. **Charts and the map will not follow a variant.** The colour lookup used by the charts reads the top of the page (144 calls, plus 23 more in the map component). Any variant whose point depends on a chart or map colour is a lie on this page — and that is the one case where option **D** earns its keep.
9. **The catalogue is free; do not hand-write a stub.** The left rail refuses to draw without a live engine, but `GET /catalog?dataset=businesspark` is 24,641 bytes of exactly the right shape and the engine answers with a permissive cross-origin header. One saved response replaces a hand-written stub, is cheaper, and cannot drift.

**Timebox.** If the frame is not showing three variants at 90 minutes, I stop and say so, and we fall back to option **E** for that one decision — with the reason written down.

---

## What we do not know

- **No study anywhere compares "the AI makes the variants" with any other way of settling a visual argument.** Everything found on that way of working is experience report and vendor blog, with no time or iteration numbers attached.
- The comparison evidence comes from 90–150 minute lab sessions, novice designers, web banner ads judged by click-through, 33 to 84 participants, effects around 12 %. There is no evidence at all for the real case: one contested block of a working map-and-data application, judged by a domain expert who will live with the result for years.
- **No experiment varied the number of alternatives.** Three is what was tested. Since a variant costs minutes here, more per round may well be better; the binding constraint is your comparison time, not production.
- Nothing measures whether stating the colourblind rule in a prompt actually produces output that obeys it.
- Nothing measures whether a colourblind reviewer specifically benefits from side-by-side over one-after-another. The letter labels and shuffled order are borrowed from how the researchers ran their judging.
- The diversity numbers for asking with stated weights were measured on writing and dialogue, not on layout.
- **Every build-time figure above except option E's is an estimate.** Nothing was built.
- Whether a lab page can import these components without dragging in the whole bundle is untested — only that the three candidate blocks make no network calls of their own.
- That the block you mean is the left rail is inferred from the open cards and the commit history, not from you saying so. If it is the chart-button row instead, the recommendation moves from **A** to **B**.

---

## The decision

Mirrors card **A-53** on [[Auke's board]].

**Do we build a try-out page, and for which block?**

- **A** — build it for the **left column with the sliders**, the light way (one extra page, real components, values swapped). *(~1½ h for the frame, then 10–20 min per look; a value swap really moves that column)* **← recommended**
- **B** — build it for the **row of chart buttons top right**, with a forked copy per look. *(the frame plus 20–40 min per look; that column is written in a dialect a value swap barely touches — and this is where cards A-41 and A-42 are stuck)*
- **C** — build it the **full running way**: a separate copy of the whole app per look. *(measured 24 min for four looks last time, ~520 MB of disk each, and nothing cleans the branches up automatically)*
- **D** — **don't**. Keep settling looks in chat and on cards, as now. *(no work; the arguing stays where it is)*

**Answer nothing and nothing changes** — nothing is built, and this note waits.

---

## Sources

The 25 opened in full, grouped. Every number above traces to one of these.

**Experiments** — [Dow et al. ToCHI 2010](https://www.cs.cmu.edu/~spdow/files/PrototypingParallel-TOCHI10.pdf) · [Dow et al. CHI 2011](https://hci.stanford.edu/publications/2011/PrototypingDynamics/PrototypingDynamics-CHI2011.pdf) · [Tohidi et al.](https://www.billbuxton.com/rightDesign.pdf) · [Yuan et al. CSCW 2016](https://people.eecs.berkeley.edu/~bjoern/papers/yuan-crowdcrit-cscw2016.pdf) · [Scheibehenne 2010](https://scheibehenne.com/ScheibehenneGreifenederTodd2010.pdf) · [Chernev 2015](https://chernev.com/wp-content/uploads/2017/02/ChoiceOverload_JCP_2015.pdf) · [Huber, Payne & Puto 1982](https://academic.oup.com/jcr/article/9/1/90/1839380)

**AI as producer and as judge** — [UICrit](https://arxiv.org/html/2407.08850v2) · [Verbalized Sampling](https://arxiv.org/html/2510.01171v2) · [visual feedback for generated interfaces](https://arxiv.org/html/2604.19750v1) · [AlignUI](https://arxiv.org/html/2601.17614v1) · [Hallmark's anti-sameness prompt](https://github.com/Nutlope/hallmark)

**The standard** — [WCAG 2.2](https://www.w3.org/TR/WCAG22/) · [contrast minimum](https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html) · [non-text contrast](https://www.w3.org/WAI/WCAG21/Understanding/non-text-contrast.html) · [target size](https://www.w3.org/WAI/WCAG22/Understanding/target-size-minimum.html) · [use of colour](https://www.w3.org/WAI/WCAG22/Understanding/use-of-color.html) · [WebAIM on what contrast does not measure](https://webaim.org/articles/contrast/) · [colour-vision study, 18 participants](https://pmc.ncbi.nlm.nih.gov/articles/PMC12387176/) · [where WCAG 3 contrast stands, April 2026](https://adrianroselli.com/2026/04/wcag3-contrast-as-of-april-2026.html) · [what automated checking covers](https://www.deque.com/blog/automated-testing-study-identifies-57-percent-of-digital-accessibility-issues/)

**Tools and hygiene** — [Vite build entries](https://vite.dev/guide/build.html) · [Tailwind class detection](https://tailwindcss.com/docs/detecting-classes-in-source-files) · [Tailwind theme](https://tailwindcss.com/docs/theme) · [Svelte unused-selector removal](https://svelte.dev/docs/svelte/compiler-warnings) · [Storybook issue #34304](https://github.com/storybookjs/storybook/issues/34304) · [Ladle is React-only](https://ladle.dev/docs/) · [why Storybook](https://storybook.js.org/docs/get-started/why-storybook) · [a practitioner giving it up](https://spin.atomicobject.com/using-storybook-reconsider/) · [spike solutions](https://c2.com/xp/SpikeSolution.html) · [Piranha at Uber](https://2020.icse-conferences.org/details/icse-2020-Software-Engineering-in-Practice/16/Piranha-Reducing-Feature-Flag-Debt-at-Uber) · [decision records](https://cognitect.com/blog/2011/11/15/documenting-architecture-decisions.html)

**Critique craft** — [Nielsen on design critique](https://www.uxtigers.com/post/design-crit) · [NN/g on derailed critiques](https://www.nngroup.com/articles/derailed-design-critiques/) · [Refactoring UI on white space](https://archive.org/stream/RefactoringUIStartWithTooMuchWhiteSpace/Refactoring%20UI%20-%20Start%20with%20too%20much%20white%20space_djvu.txt)

---

*Related: [[POC - corner shapes]] — the last time we tried four looks side by side, and what the cleanup cost. [[Analysis - where the results menu deviates from AnyLogic]] — the argument behind cards A-41 and A-42. [[Colour never carries meaning alone]] — the standing rule any variant has to clear. [[The method - what we do instead of reading the code]] — the same instruments-not-opinions split, applied to code instead of looks.*
