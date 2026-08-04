# Where the results menu differs from the AnyLogic app

*What the row of buttons in the top right shows, why it is not the same row the AnyLogic app showed, and what each difference would cost to undo. Checked against the running app on 27 July 2026.*

## The short version

Under **Energie**, the AnyLogic app showed four buttons. Ours shows nine.

Two of the extra five are charts the AnyLogic app could already draw — the demo file we photographed simply had them switched off. Three have no button anywhere in the AnyLogic app: one lost its button in the last rebuild, one is a *part* of the Profielen chart rather than a screen of its own, and one never had a button at all.

Nothing on the menu was invented. Every button draws numbers the engine really produces. What changed is **where the menu puts them**.

The words *"nog niet gebouwd"* are ours too. The AnyLogic app never says that.

## How the menu decides what to show

The AnyLogic menu was never fixed in the app. Each project file carried a list — *these charts, in this order* — and the app filled its buttons from that list. The four buttons in the photograph are that demo file's list, not a law.

Ours works the same way: one list decides the row. **So the difference between four buttons and nine is a list, not a rebuild.** Every change described below is editing that list.

## The nine buttons

| Button               | What it shows                                                                                        | Did the AnyLogic app have this button?                   |
| -------------------- | ---------------------------------------------------------------------------------------------------- | -------------------------------------------------------- |
| **Profielen**        | consumption and production over a week or a day                                                      | yes                                                      |
| **Totalen**          | how much energy came in and went out over the year, per carrier                                      | yes                                                      |
| **Net**              | how many hours a year the grid load sits at each level                                               | yes                                                      |
| **Stromen**          | where the energy comes from and where it goes, as a flow picture                                     | yes                                                      |
| **Opslag**           | how full the batteries are through the year, and how hard they work                                  | the app could draw it; the demo file had it switched off |
| **Balans**           | the net electricity balance per quarter-hour over the year — feed-in below zero, offtake above       | **no** — see below                                       |
| **Apparaten**        | the year total per device: what each one uses, what each one generates                               | **no** — see below                                       |
| **GTO**              | how much grid capacity the area needs contracted as one group, next to the sum of the separate peaks | the app could draw it; the demo file had it switched off |
| **Gelijktijdigheid** | generation, import and export side by side — how much of what is generated stays in the area         | **no** — see below                                       |

All nine are equal buttons in one strip, which wraps onto a second line when the words need it — seven, then two, at the current column width. The AnyLogic app would have discarded the last three (see *The six-button limit* below).

## Balans — a chart that lost its button

The net-balance chart exists in the AnyLogic app. In an older version of that app, the **Totalen** button showed it. In the rebuild, Totalen was pointed at a different chart and the balance chart was left behind: still there, still working, no way to reach it.

There is a second trace of the same history. Inside **Profielen** you can pick *Netto balans*, and combining that with *Jaar overzicht* makes the AnyLogic app stop with an error — *"The Net Balance Year Graph does not exist."* The year picture was supposed to come from the chart that had just lost its button.

We drew that year picture and gave the orphaned chart its button back. The result is one real duplication in our app: **Balans → Jaar** and **Profielen → Netto balans** show the same chart. What the Balans button adds on top is the **month view** (twelve bars instead of a year of quarter-hours) and two **spreadsheet exports**.

## Apparaten — a part of Profielen that became a tab

In the AnyLogic app this is not a separate screen. It *is* the Profielen chart. Look at the legend under **Consumptie** in the photograph: *Elektr. behoefte basis · Opladen EVs*. Those are devices. The AnyLogic app stacks the devices inside the profile, so you see the shape of the week and the breakdown at the same time.

Our Profielen draws one line for all consumption and one for all production, and the device breakdown moved to its own tab as bars of the year total per device.

**The reason is what the engine hands the screen, not taste.** For the week charts it sends two summed curves — everything consumed, everything produced. For the devices it sends one number each: the year total. A year total cannot be stacked into a week-long curve. So the breakdown could not go back where the AnyLogic app keeps it, and it got a tab of its own rather than being thrown away.

Putting it back where it belongs is an engine job — the engine would have to send a curve per device — not a menu job.

## GTO and Gelijktijdigheid — one switched on, one given a button

**GTO** is a full chart of the AnyLogic app that its demo file left switched off. It answers a question the grid operator asks: if you contract this whole area as one group, how much capacity does it need — and how much less is that than adding up everyone's separate peaks? We switched it on because the numbers were already there.

**Gelijktijdigheid** is a drawing in the AnyLogic app with no button anywhere: not in any menu, not reachable by any click. It shows the year's electricity balance — generation, import and export next to each other. We gave it a button. **This is the furthest we moved from the AnyLogic menu.**

## "Nog niet gebouwd"

This is our own label, on a control the AnyLogic app offers and we cannot serve yet. It is a deliberate choice: show the gap in the place where you would look for it, rather than quietly leave the control out.

Under Profielen it appears twice, for two different reasons:

- **Live simulatie** — the AnyLogic app steps a clock and draws while it runs. Ours computes a whole year at once and has no clock to step.
- **Alle energiedragers** — only electricity reaches the screen as a curve. Gas, diesel and petrol, heat and hydrogen arrive as totals per year and per month, never per quarter-hour. There is nothing to stack, so the panel says so instead of inventing a split.

The three rows of choices themselves are word-for-word the AnyLogic ones: *Live Simulatie / Hoogste afname / Laagste afname / Jaar Overzicht* · *Alleen elektriciteit / Alle energiedragers / Netto Balans* · *Week / Dag*.

## The six-button limit

The AnyLogic menu held exactly six buttons because they were six shapes drawn on its canvas. It could not make a seventh while running, so it relabelled the six it had and threw the rest of the list away.

**We do not have that limit and no longer pretend to.** Our row is built from a list; a seventh button is a seventh line in that list. The cap was copied at first, together with a smaller indented second row to reach the buttons the cap had pushed out; both are gone. Every chart of a mode is now an equal button in one strip.

What is left is the layout question underneath: how many buttons fit on one line. The right-hand column is about 440 pixels wide, which is why four of the words were shortened. Nine do not fit on one line at that width, so the strip wraps — measured in the running app, **seven on the first line and two on the second, with no label cut off and no sideways scrolling**. Financieel (4) and Duurzaamheid (1) each fit on one line.

## Where the AnyLogic app still does more than we do

1. **Profielen has no export button with us.** The AnyLogic app puts one at the right of the choices — visible in the photograph. Our exports sit on Totalen and Balans instead.
2. **The Profielen heatmap is missing.** The AnyLogic app can swap the profile charts for a grid of month against hour, showing where in the year consumption concentrates. We built that grid for **Net** and not for Profielen.
3. **Jaar overzicht does not show a year.** The AnyLogic app draws the whole year there. We show the summer week and the winter week next to each other. The word and the picture do not match.

And one place where we do more inside an otherwise faithful row: **Net** offers five views where the AnyLogic app offers three. We added *Dag-nacht* and *Week-weekend* because we have those curves; the AnyLogic app files them under Totalen instead.

## What each difference costs to undo

| Difference | Cost | What is lost by undoing it |
|---|---|---|
| Opslag and GTO switched on | one line in a list | two working charts become unreachable |
| Balans as its own button | one line, plus deleting its entry | the month view and the two exports; the year chart stays reachable through Profielen |
| Apparaten as its own button | the same | the device breakdown becomes unreachable — it cannot go back inside Profielen without an engine change |
| Gelijktijdigheid as its own button | the same | the year electricity balance becomes unreachable |
| The shortened button words | six lines in the word list | the row would wrap sooner than it does now |

**None of this is expensive.** The menu is a list; changing it is editing a list, not rebuilding screens.

## Both choices are made

**Every chart keeps its button, and there is one menu.** Nine buttons under Energie, four under Financieel, one under Duurzaamheid — all equal, all in one wrapping strip. The menu no longer matches the AnyLogic original's four, and that is the decision, not an oversight: everything the engine can draw stays reachable.

The three rows of the table above that were open questions — Opslag and GTO switched on, Balans, Apparaten and Gelijktijdigheid given buttons — stay as they are. Their undo cost is written down in case that ever changes.

## Where this was checked

Our side is read from the running app and its own code. The AnyLogic side comes from the screenshots in `C:\dev\lux2\screenshots-anylogic\` — in particular the Profielen and Totalen views — and from the written specifications of the AnyLogic app kept in `Plans\Archive\`, which were made from its source and checked at the time. **The AnyLogic source itself is no longer in this repository**, so every statement about that app rests on those two records rather than on reading it today. Everything said about our app is measured directly.

## Related

[[Demo - Svelte in the AnyLogic order]] · [[Reference - AnyLogic screen atlas]] · [[Port completeness register]] · [[Leidraad charts — parked until content]]
