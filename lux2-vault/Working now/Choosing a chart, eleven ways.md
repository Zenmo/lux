# Choosing a chart, eleven ways

> [!tip] **Double-click `C:\dev\lux2\design-lab-choosing\start.bat`.**
> A black window opens, your browser opens on `http://localhost:5181/`, and the right-hand results column appears **eleven** times. Close the black window when you are done. It needs nothing else running — no engine, no app, no internet.
> **The choice is card A-60 on [[Auke's board]].**

*Round 1 is [[The right column, ten ways]], on port 5180. That round drew the same column ten different ways and left the way you pick a chart identical in all ten. This round changes only that.*

## What is different from round 1

Two things, and everything else is held still on purpose.

**The mechanism, not the look.** All eleven show the same three modes, the same nine charts, the same three parameters and the same result panel underneath. What differs is what you physically *do* to get there: type it, throw the mouse in a direction, click the result itself, answer one question at a time, spin a wheel, sweep across nine charts, press two letters, add a chip, hold a tile, or pick a cell in a timetable.

**Icons instead of words, with the word one moment away.** Every control that picks a mode, a chart or a parameter is an icon. The word appears as a tooltip after **300 ms** — measured on the running page: hidden at 0 ms and at 150 ms, showing at 350 ms. Move to a second icon within 400 ms and it appears in **1 ms**, the way a toolbar behaves once you are already in it. On the keyboard the word appears with no delay at all, because a keyboard user cannot hover for a moment.

Press **`D`** on the page to change that delay (150 / 300 / 500 / 900 ms) and **`C`** to put the browser's own tooltip next to this one and feel the difference.

## The chart has the mouse-over the team likes

The same one the real screen has. Point anywhere at the chart and you get a vertical line at that moment, a dot on every series, and a box naming the moment and every value at it — not one point at a time, all of them at once. That is `trigger: 'axis'` in the real app (`frontend\src\lib\charts.ts:189-197`), rebuilt here by hand because this page deliberately loads no chart library.

It reads the real moment per period: **1 January** to **31 December** over a year, **Monday 00:00** to **Sunday 24:00** over a week, **00:00** to **24:00** over a day. On the duration curve there is no moment, so it says what the position means instead — *4,4k h of the year at or above this* — the way the real app's own duration tooltip does.

The arrow keys drive it too, and then the reading is spoken aloud. The real chart is mouse-only.

It sits in the shared result panel, so all eleven have exactly the same one and the comparison stays about the choosing.

**Measured**: box **181 × 71 px** inside the 440 px column, **0 px** page overflow at either end of the plot in all eleven, text contrast **16,88:1** light and **12,62:1** dark, no listener or node leak over 20 repaints (88 → 88), 33 ms for those twenty. Every value in the box is computed from the same arithmetic as the legend beside it — checked over **28 series across four periods and three carriers, all 28 agree exactly**.

**One thing left as it is, deliberately**: the box's border measures **1,86:1** in light and **2,25:1** in dark against what sits behind it, and in light its fill is white on a white chart surface. Both come straight from `--lux-overlay` and `--lux-border-strong`, the same two tokens the shipped app's own chart tooltip uses. It is a finding about the real screen, not about this page, and repairing it here would make the page stop matching the app. It belongs next to the ⓘ-button finding on the [[Task board]].

## The eleven

Look 0 is today's mechanism, in words, so "leave it alone" can win and so icons have something to be judged against.

| | Way | What you do | Where it comes from |
|---|---|---|---|
| **0** | **Now** | Click one of 22 buttons that are all on screen; six charts in a row, three in a second indented row | the screen as it ships |
| **K** | **Palette** | Type. One field, two letters, Enter — charts, modes and parameters all ranked in one list | command palettes: VS Code, Linear, Raycast |
| **L** | **Radial** | Hold the hub and move in a *direction*; distance picks the ring. Accuracy barely matters | pie and marking menus: Blender, Maya |
| **M** | **Direct** | No menu at all. Click a key figure to open its chart; drag across the chart to narrow the period | drill-down in Grafana and Datadog |
| **N** | **Drill** | One question at a time. Which mode → which chart → which period → which carrier | the macOS Finder's column view, iOS Settings |
| **O** | **Matrix** | A timetable: nine charts down, four periods across. **One cell sets both at once** | pivot tables, the airline fare matrix |
| **P** | **Dial** | Spin a wheel. The chart redraws *while your finger is still moving* | a camera mode dial, the iOS picker wheel |
| **Q** | **Scan** | All nine stand open. Point at one and it shows; click and it stays | hover previews: Wikipedia page previews, cover flow |
| **R** | **Keys** | Two keystrokes name a chart: the group, then the value. A hint line teaches itself | Gmail shortcuts, emacs which-key |
| **S** | **Facets** | Add chips. The chips are the query; a ghost chip shows what the default was | filter bars: Jira, Linear, GitHub search |
| **T** | **Peek** | Hold a mode tile and the chart list appears under it; let go and it is gone | iOS peek-and-pop, Android long-press |

Press **`why`** on any card for why it was built that way, what it costs, and a live link to a real product that works like it. Press **`A`** for all eleven side by side, **`T`** for dark, **`N`** for the numbers.

## What was measured

On the running page, both themes, **0 errors in the browser**:

| | Result |
|---|---|
| Cards | **11**, every chooser exactly **440 px**, **0 px** of sideways scrolling on the page |
| Words on a control | **0** in ten of the eleven. Look **0** has 22 (it is the word baseline); **M** shows 6 numbers, never a word |
| Native browser tooltips | **0** — every icon uses the lab's own, so the delay is the one being tested |
| Tooltip, cold | hidden at 0 ms, hidden at 150 ms, **showing at 350 ms** (set to 300) |
| Tooltip, second icon inside 400 ms | **1 ms** |
| Tooltips wired | **120 of 120** icon controls across the eleven fire with the right word |
| Column height | **45 px** (S) to **273 px** (O); today is **258** |
| Text contrast, dark | lowest **8,42:1** on any control |
| Size | **5.412 lines of JavaScript, 2.509 of CSS**, 29 files, **0** external references of any kind |

**The errand every mechanism was timed on**: from the default view, reach *Storage · winter week · heat*.

| | 0 Now | K | L | M | N | **O** | P | Q | R | S | T |
|---|---|---|---|---|---|---|---|---|---|---|---|
| **Clicks** | 3 | 4 | 3 | 3 | 4 | **2** | 3 | 3 | 6 | 4 | 3 |
| **Keystrokes** | 21 | 10 | 12 | **8** | 11 | 17 | **8** | 18 | **7** | **8** | 19 |
| **Controls visible at rest** | 22 | 1 | 1 | 13 | 5 | 7 | 4 | 19 | 6 | 5 | 6 |

**O is the only one that beats today on clicks**, and it does it by setting two things with one act. On the keyboard, R, M, P and S beat the baseline's 21 keystrokes by a factor of three.

## What is honestly wrong with it

**The click numbers in the table are declared by each mechanism, not measured by the page.** Every other number in the numbers panel is read off the live page as you look at it; these two are the author's own count of an errand the page cannot watch you do. The panel now says so on every one of those 22 rows — a *claim* pill, a warning wash and a column that reads "declared by the mechanism". Read them as claims.

**Nothing here was driven with a real mouse.** This machine's browser pane does not deliver mouse events to this page: a real hover and a real click both arrive nowhere. Every path was proved by firing the same events the page listens for, which shows the wiring is right and shows nothing about how it feels. **P's live scrubbing, Q's hover-preview and every hover state on the page are unexercised.** That is the single biggest gap, and the only instrument that can close it is you with a mouse.

**Two of the first ten were thrown away and rebuilt.** A checking pass read the handlers of all ten and asked whether, with the styling stripped off, the sequence of actions still differed from today's row of buttons. Two failed that test the same way round 1 failed it — a *Sentence* whose popovers were the baseline's radio groups behind a label, and a *Launcher* whose overlay held the baseline's own buttons at three times the size, at a cost of one extra click forever. They are gone; **O Matrix** and **Q Scan** stand in their place, and both were required to keep all nine charts on screen. Of what remains, **R is only different on the keyboard** — its mouse path is a two-click menu — and **S is different only marginally**, because underneath the chips it is still one-of-N pickers behind a disclosure.

**Only three of the eleven show you all nine charts at rest** (0, O, Q). The rest answer the crowded-menu question by hiding eight charts behind a door rather than by fitting nine. Whether that is a gain or a loss is the thing to look at: K and P show none at all, so a reader who cannot name the chart they want has nothing to point at.

**Two icons are still weak, judged by eye at their real size.** `clock-full` (resolution: day) is a solid black disc — the heaviest mark in the whole set, drawing the eye for the least important choice — and `duration` is the faintest. The pair that mattered most for the errand, summer week against winter week, was redrawn and now separates cleanly: a sun against a cloud, different silhouettes rather than two radial bursts.

## Where this page lies to you

- **The chart is drawn by hand here.** The real column uses a chart library this page deliberately does not load. Judge the choosing; judge the chart in the app.
- **The numbers are invented** but plausible for a business park year, and identical in all eleven.
- **Nothing here is the app.** The folder sits outside `frontend\`, which is the only place the build, `svelte-check`, the word-list check and the styling scanner ever look. Nothing in the app imports from it.
- **The colours, spacing, corner radii and both house fonts are real** — read live out of `frontend\src\lux\` while the page runs, not copied. Change a token in the app and this page changes with it.
- **It is meant to be deleted** once a mechanism is chosen.

## Related

[[The right column, ten ways]] · [[Proposal - a try-out page for one part of the screen]] · [[Analysis - where the results menu deviates from AnyLogic]] · [[Delivered]] · [[Log]]
