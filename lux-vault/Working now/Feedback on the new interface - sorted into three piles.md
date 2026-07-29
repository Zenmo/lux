# Feedback on the new interface - sorted into three piles

Four colleagues wrote down what they think of the rebuilt screens in [issue #14](https://github.com/Zenmo/lux2/issues/14): Naud (5 remarks), Bas (4), Peter (15). Auke answered every one of them in the same issue. This note sorts those 24 remarks by what it costs to act on them.

The three piles:

- **Pile 1 — agreed, nothing open, and built.** Auke agreed with the complaint and no question was left. All seven are in the app.
- **Pile 2 — one question first.** Agreed in substance, but one answer is needed before the work is ordinary work. The question is written out in full, and it is named who can answer it.
- **Pile 3 — needs research or more than one person.** The design question underneath is not settled, or Auke deliberately handed it to someone else.

Every remark carries a code — **N** for Naud, **B** for Bas, **P** for Peter, numbered in the order they stand in the issue — so the same item can be named in a commit, a card and a chat line. The full index is at the bottom.

## Pile 1 — built

Seven items, all frontend-only; none of them changed a calculated number. **All seven are in the app** — commit `7927219` on `ui-remake-part2`, measured in the running app with the engine live, both themes, 0 browser errors. The numbers per item are in [[Log]]; what each one looks like now is written under it below.

**1 · The four type tabs sat in the wrong block** (N1 · B2 · P3, all three said it). *Elektriciteit · Warmte · Transport · E-Hub* and the page dots read as if they belonged to the scenario list, while they steer the sliders underneath. Auke: *"Iedereen is het er over eens dat het andere logischer is dus ik geef me over."* Bas also asked for a title on the lower block.
**Now**: the tab strip and the page pager head the block that holds the sliders, and the group name (BEDRIJVEN, COLLECTIEF) titles the whole of it. Seam to the slider body 0 px, gap to the Scenario card 12 px, both boxes 332 px wide. The strip is a *sibling* of the panel it controls, never a child of it — a tab list living inside its own target reads to a screen reader as a control nested in the thing it steers.
This did not wait on the floating-panel question in pile 3, and did not have to: moving the strip down is independent of it. Where the whole panel ends up is not.

**2 · The charts had become narrower again** (P9). Auke: *"200% eens. Ga ik regelen."* The last UI remake was largely about making them wider.
**Now**: every chart is as wide as its panel allows — 410 px against 183 px for a chart in a pair. Most of that came from stacking (item 3); the rest from 32 px of card padding that was applied twice, once by the results surface and once by the panel inside it.

**3 · Summer and winter charts stood side by side instead of stacked** (P10 · B4). Auke: *"Absoluut! Zo breed mogelijk en onder elkaar."*
**Now**: one column, full width, everywhere. Nine result tabs walked with the engine live: 0 side-by-side pairs left. The week charts went from half height to 300 px in the results column, 150 → 260 px in the company screen, 150 → 300 px in the scope screen. Six places, not the four the first reading of the code found — the scope screen had two more.

**4 · The pictures in the type tabs were too small and less handsome than the original** (P4). Auke: *"100% eens."*
**Now**: 30 × 30 px instead of 19 × 19 — the same drawings in a bigger box. The icon shape is also one of the cues that carry the selected state when colour is gone, so a bigger one reads better in greyscale as well.

**5 · The text in those tabs was too large — "Elektriciteit" barely fitted** (P5).
**Now**: 11 px instead of 12, and it sets on one line in every state — 58,16 px in a 64 px box. At 12 px it needed 63,44 px in a 63,5 px box, which is why the word broke in half instead. This is the one place in the app under the 12 px floor the design tokens set, and the exception is written down where the floor is declared. Auke's own preference, icons with mouse-over words instead of the word, is a separate idea and sits in pile 3.

**6 · The percentages next to the sliders were teal; they should be black** (P13). Auke added a second thing in the same breath: the sliders should sit closer together.
**Now**: New black `#1d1d1b`, turning `#f4f3f0` in the dark theme. The unit beside the number stays the quieter grey, so the pair keeps the hierarchy it used to get from the teal. Slider rows sit 16 px apart instead of 24.

**7 · "Afname" was translated as "offtake"; it should be "import"** (B3). Auke: *"helemaal eens."*
**Now**: 49 English strings say Import. Walking the English interface leaves 0 visible "offtake" — the word survives only as key names and code identifiers, which were deliberately not renamed, because renaming them would touch a dozen component files for no reader's benefit. All 1.094 Dutch texts are untouched.
The trap this had to avoid: the results screen already has a KPI whose English is *Import* — energy crossing the area boundary, in the same row as Export and Zelfvoorziening. *Afname* means something else: what one connection draws off the grid. That KPI keeps its own meaning and its own string; the word Auke asked for went only to the connection-level rows. The two now share an English word at different scopes, which is the mix-up [[Dossier — Verbruik KPI scope-mix]] is about — a note in the code says so where the strings live.

## Pile 2 — one question, then ordinary work

**8 · The scenarios stay Dutch in the English interface** (B1). Auke: *"Eens. Het is nog niet compleet."* The scenario names are not the frontend's own text — the engine serves them with the catalogue, which is why they escaped the translation round ([[Translations — all NL-EN pairs (best guess)]] leaves five served names Dutch for the same reason).
**Question, for Auke: do we patch the names in the interface now, or wait for the engine to send codes instead of Dutch words?** Patching means a lookup from the served Dutch name to English — half an hour, and it breaks the day someone rewords the Dutch. The clean fix is the proposal already standing for Erik in [[Engine requests — what the screens still need from the API]] and on card **A-05**: send `CURRENT_SITUATION`, not `"Huidige situatie"`.

**9 · Per day / per week seems to be missing** (N3). Naud asked whether we still need day and week views if the charts let you zoom; Auke: *"Vind ik wel. Dat mist nog volgens mij."* Measured in the app: the Profielen tab does have both — a period row (year · highest · lowest · live) and a which-day row, driving the day and week charts.
**Question, for Auke: what is missing — zooming inside the chart itself, or the day and week choice on the other tabs, where it indeed does not exist?**

**10 · Time, date, wind, sun and temperature are gone from the top** (P2, first half). Peter wants them back because they make it feel like a running simulation; Auke: *"prima om de lopende tijd en grafieken terug te brengen als de simulatie loopt. Zou die ruimte wel voor iets anders willen gebruiken als de simulatie stil staat."*
**Two questions, both for Auke: what fills that strip when the simulation is standing still?** And a factual one that has to be looked up before anyone estimates this: which of those five the engine actually serves. The clock and the sun position are computed in the interface and are already on screen; live wind and temperature are engine series, and whether they leave the server today is unverified.

**11 · Many components do not carry the HolonLine font** (P7 · P8). Auke: *"Geen probleem om aan te passen"* — and in the same answer that he finds all-HolonLine overdone in places. The rule the app was built on is a standing one: titles in HolonLine, the lowest level in Source Sans 3. Under that rule the type tabs are lowest-level, which is exactly why they are not HolonLine — so Peter's remark and the rule disagree.
**Question, for Peter and Auke together: which components should be HolonLine, and does the title-versus-lowest-level rule change?** With that list it is a mechanical pass.

**12 · Cables run over the transformer stations on the map** (P14). Auke: *"Die moet je even uitleggen."*
**Question, for Peter: what should it look like instead — the cable stopping at the station, or the station drawn on top of the cable?** Either is a small change to the drawing order; nobody can start without knowing which one is meant.

**13 · An information block about whatever is selected** (P12, second half). Peter asks for building year, yearly heat demand, address and BAG identifier next to the legend. A selection panel already exists for grid connections; for buildings, no such panel does.
**Question, for Peter: which fields must be in it?** Then a lookup follows — which of those fields the dataset actually holds per building — before the work can be sized. Where the block goes depends on the floating-panel question in pile 3.

## Pile 3 — needs research or more than one person

**14 · Floating panels over a full map, or a bounded map with a fixed canvas around it** (P1, with N2 and the second half of P2 hanging from it). Peter finds a bounded map calmer and feels the charts and input boxes are in the way; Naud wants the map viewers pruned or folded into the legend, Peter wants filters, layers and 2D/3D moved into the map and the legend. Auke calls this *"de grootste design afwijking"* and does not defend it as fixed: *"dat kan natuurlijk prima anders."* This is the parent question — three other remarks resolve themselves once it is answered, and rebuilding the shell is days of work in either direction. It needs a decision with the team, not a session.

**15 · Where the legend lives** (P12, first half). Peter wants it back at the bottom, permanently. Auke pushes back hard — with floating panels he finds a permanent legend *"spuug en spuug lelijk"*, the legend is not gone but folds out of the header, and he asks the team a question in return: does the legend really have to stay visible while we show details, or was that a limitation of AnyLogic that we are now copying for no reason? Nobody has answered it.

**16 · The grey block behind the chart buttons** (P15, and the second half of P11). Peter finds the *Profielen · Totalen · Net · Stromen* buttons less handsome embedded in one grey field. This is the only point on which Auke openly disagrees, and he says why: what he replaced was a mixture of fully round buttons, square tabs and radio buttons in one column, and he considers the single grey choice field more orderly. He asks for a designer's verdict rather than a majority vote. Related and already on [[Auke's board]]: **A-41** (the Energie menu has nine buttons where the original has four) and **A-42** (the menu is split over two rows because AnyLogic could not draw more than six).

**17 · The colours of the grid-load heat map** (N4). Naud wants green-to-red as more intuitive. Auke: *"Over kleuren moet je mij niet vragen… laten we een kleurvrijwilliger aanwijzen."* Nobody has been appointed. One fact for whoever is: green-to-red is the single pair a red-green colour-blind reader cannot separate, and Auke reads these screens himself — so that ramp needs a second carrier (numbers, pattern, labels) or a different ramp. That is what [[Colour never carries meaning alone]] asks for.

**18 · The chart dashboard as a whole** (N5). Naud finds it illogical, many terms mixed together. Auke agrees it is not finished and wants two things in it: more icons, and a discussion about dropping round buttons and radio buttons. That is the same argument as item 16 and it should be held once, not twice.

**19 · Icons with mouse-over words instead of words on the buttons** (from P5, Auke's own proposal). He hopes to convince the team; it is not agreed. Already written up as a card on the [[Task board]], including the thing that can go wrong: an icon-only button loses its name for anyone who does not hover, so each one needs a spoken name and a keyboard-reachable word, and the icons must be tellable apart by shape.

## Already settled — no work left

- **The pointed top-right corner is gone** (P6 and the first half of P11). Peter wants rounded rectangles everywhere; that was carried out on 29 July at Auke's own request. Measured in the running app, both themes, no browser errors: no box anywhere still has a squared top-right corner. Card **A-35**.
- **Svelte is not a problem.** Ate asked whether the framework choice still needed discussing; Erik answered in the issue that an extensible frontend in Svelte fits the architecture, that he sees no technical barriers, and that it looks easy to learn.

## Where every remark went

| Code | Remark | Pile |
|---|---|---|
| N1 | Link the type tabs to the sliders | 1 (item 1) |
| N2 | Prune the map viewers / put them in the legend | 3 (item 14) |
| N3 | Do we still need per day / per week? | 2 (item 9) |
| N4 | Heat map colours green-to-red | 3 (item 17) |
| N5 | The chart dashboard is illogical | 3 (item 18) |
| B1 | Scenarios are not translated | 2 (item 8) |
| B2 | Type tabs and page dots belong to the sliders | 1 (item 1) |
| B3 | "Afname" as offtake should be import | 1 (item 7) |
| B4 | Summer/winter charts too small | 1 (item 3) |
| P1 | A bounded map in the middle is calmer | 3 (item 14) |
| P2 | Time, wind, sun, temperature back at the top | 2 (item 10) + 3 (item 14) |
| P3 | Type tabs belong to the sliders | 1 (item 1) |
| P4 | Pictures in the type tabs too small | 1 (item 4) |
| P5 | Text in the type tabs too large | 1 (item 5) + 3 (item 19) |
| P6 | Type tabs need a rounded shape | done |
| P7 | Type tabs lack the HolonLine font | 2 (item 11) |
| P8 | Many components lack the HolonLine font | 2 (item 11) |
| P9 | The charts are narrower again | 1 (item 2) |
| P10 | Summer and winter side by side | 1 (item 3) |
| P11 | Rounded rectangles everywhere | done + 3 (item 16) |
| P12 | Legend at the bottom, info block beside it | 3 (item 15) + 2 (item 13) |
| P13 | Teal percentages should be black | 1 (item 6) |
| P14 | Cables run over transformer stations | 2 (item 12) |
| P15 | The grey block behind the chart buttons | 3 (item 16) |

## Related

[[Auke's board]] · [[Task board]] · [[Plan — visual redesign of the five screens]] · [[Analysis - where the results menu deviates from AnyLogic]] · [[Engine requests — what the screens still need from the API]] · [[Colour never carries meaning alone]]
