# The right column, ten ways

> [!tip] **Double-click `C:\dev\lux2\design-lab\start.bat`.**
> A black window opens, your browser opens on `http://localhost:5180/`, and the right-hand results column is drawn **eleven** times: as it is today, plus ten alternatives. Close the black window when you are done. It needs nothing else running — no engine, no app, no internet.
> **The choice is card A-54 on [[Auke's board]]: which one.**

*The reasoning behind working this way — what other teams do, and the round-by-round loop — is [[Proposal - a try-out page for one part of the screen]]. This note is what got built and what it measures.*

> [!info] **This round changed only the look. Round 2 changes how you pick.**
> All ten variants below leave the selection mechanism exactly as it is: a row of word buttons you click. [[Choosing a chart, eleven ways]] is the second page, on port 5181, where the picking itself works eleven different ways and every control is an icon. **Answer that one first** — what a radial menu should look like is a different argument from what a row of buttons should look like.

## What you are looking at

The right-hand column of the main screen: the three big tabs (Energy · Financial · Sustainability), the grey *click here to compute a year* banner, the row of six chart buttons with the three that did not fit underneath, the three rows of radio choices, and then the chart with its title, its key figures and its legend.

**Same words, same numbers, same shapes in all eleven.** Only the design differs, so anything you notice is a design decision and never a different page.

- **Pick a look** with the buttons at the top: `0 Now`, then `A` to `J`.
- **`why`** on any card opens a popup: why that look was made that way, three to five concrete things that changed, and a link to a real place in the world that does something similar.
- **Dark theme** (`T`), **all eleven side by side** (`A`), **numbers** (`N`).

## The ten

| | Look | In one line | Where it comes from |
|---|---|---|---|
| **0** | **Now** | The column exactly as the app draws it today — the baseline, so *leave it alone* can win | the AnyLogic original and the corrections since |
| **A** | **Terminal** | A trading screen: everything small, everything on one slab, nothing decorative | [UI density, and where it stops paying off](https://mattstromawn.com/writing/ui-density/) |
| **B** | **Material** | Tonal fills instead of borders, big pill buttons, a bar under the open tab | [Material Design 3 — tabs](https://m3.material.io/components/tabs/specs) |
| **C** | **Cupertino** | Rounded white cards on a tinted base, and a sliding iPhone-style switch | [Apple HIG — segmented controls](https://developer.apple.com/design/human-interface-guidelines/segmented-controls) |
| **D** | **Carbon** | Square corners, layered greys, a 2 px bar that shows what is switched on | [IBM Carbon — tabs](https://v10.carbondesignsystem.com/components/tabs/style/) |
| **E** | **Ledger** | Almost no chrome: the boxes are gone, the numbers are large and quiet | [Stripe on accessible colour systems](https://stripe.com/blog/accessible-color-systems) |
| **F** | **Console** | Four separate panels, each with its own header strip, built for a dark screen | [Grafana — what a panel is made of](https://grafana.com/docs/grafana/latest/panels-visualizations/panel-overview/) |
| **G** | **Swiss** | No boxes at all — ruled lines and type only, like a printed annual report | [International Typographic Style](https://en.wikipedia.org/wiki/International_Typographic_Style) |
| **H** | **Blocks** | Every control a hard-edged box with a thick outline and a shadow you can count | [NN/g — neobrutalism](https://www.nngroup.com/articles/neobrutalism/) |
| **I** | **Tufte** | Everything that is not a number rubbed out; the chart is the page | [Tufte on sparklines](https://www.edwardtufte.com/notebook/sparkline-theory-and-practice-edward-tufte/) |
| **J** | **Rail** | The chart menu stands up on its side, so a seventh button costs nothing | [How Linear redesigned its interface](https://linear.app/now/how-we-redesigned-the-linear-ui) |

**J is the only one that answers an open argument by itself.** Cards **A-41** (nine buttons where the original has four) and **A-42** (six buttons plus an indented second row) both exist because the buttons sit in a horizontal row that runs out of width. Stood on its side there is no limit and no second row, and the labels can be longer.

**A is the shortest and B the tallest**: 653 px against 1,247, with today's column at 910. If the argument is really "too much scrolling", that column of numbers is the answer to look at first.

## What was measured

In the running page, both themes, **0 errors in the browser**:

| | Result |
|---|---|
| Width and overflow | all eleven columns **440 px**, **0 px** of sideways scrolling |
| The six chart buttons | **one line in all ten horizontal looks**, **0** labels cut off (J is a 6-row vertical rail on purpose) |
| Text contrast | lowest **4.86:1**, floor 4.5 — every look, both themes |
| Control borders | lowest **3.01:1**, floor 3.0 |
| Clickable sizes | every control **24 × 24 px** or larger, in all ten |
| Column height | **653 px** (A) to **1,247 px** (B); today 910 |
| Stylesheets | **2,958 lines** of CSS across eleven files, **0** external references of any kind |

**Four repairs were made after a checking pass**, all of them things the eye would have read as bad design rather than a bad harness: **J**'s hairlines measured 1.30:1 and its unselected radio buttons had no edge at all until you hovered them; **F**'s chart buttons measured 1.31:1 and read as plain words in a header strip; **C** and **D** told their two chart lines apart by colour only, and now carry a dash as well. The standing rule, [[Colour never carries meaning alone]], is what those last two were failing.

## One real finding about today's screen

The lab's own numbers panel flags it on look **0**: the round **ⓘ button is 22 × 22 px** where the floor is 24, and its outline measures **1.86:1 in light and 2.25:1 in dark** where the floor for a control boundary is 3.0. That is the app as it ships, not the lab — it comes straight from `.lux-info` in the shared component stylesheet, so it is the same button on **every** screen. Deliberately **not** patched here, because look 0 has to stay a true copy of what ships. It is on the [[Task board]].

## Where this page lies to you

Four things, all of them worth knowing before you judge:

1. **The chart is a stand-in.** The real column draws with a chart library that this page deliberately does not load; the curve here is drawn by hand from a made-up but plausible year. Judge the *frame* around the chart here, and the chart itself in the app.
2. **The words and numbers are invented.** Six key figures, four legend rows, a year of load — plausible, not real.
3. **Ten is more than the evidence supports.** The research behind [[Proposal - a try-out page for one part of the screen]] found that people judge better when they compare several designs rather than refine one — but every experiment used **three**, and nobody has ever tested ten. Expect the first pass to be a shortlist, not a winner: walk them, throw out six, then look properly at the rest.
4. **What a session like this is good at is telling you which is worse and why.** The same research found that showing alternatives makes people better critics but not better designers. So the useful output of an hour with this page is *"B, but with A's spacing"* — not a finished design.

Everything the design system decides — the colours, the spacing ladder, the corner radii, the type sizes and both house fonts — is read **live** out of `C:\dev\lux2\frontend\src\lux\` while the page runs. It is not a copy, so it cannot quietly drift away from the app.

## It cannot reach the app

The whole folder sits at `C:\dev\lux2\design-lab\`, outside `frontend\`, which is the only place the build, the type check, the word-list check and the styling scanner ever look. Nothing in the app imports anything from it. It is meant to be deleted once a look is chosen and the choice is written down — a page that is deleted cannot drift.

## How it was made

Ten agents in parallel, one per look, each given the same fixed markup and the same rules and none of them able to see the others' work; then a checking agent that read all ten files and reported what was wrong; then the four repairs above. **1,271,071 agent tokens, 209 tool calls, 20 minutes.** Every external link was fetched afterwards and confirmed to open.

---

*Related: [[Analysis - where the results menu deviates from AnyLogic]] — the argument behind cards A-41 and A-42, which look **J** answers structurally. [[Colour never carries meaning alone]] — the rule every look had to clear. [[POC - corner shapes]] — the previous time we put try-outs side by side, and what the cleanup cost.*
