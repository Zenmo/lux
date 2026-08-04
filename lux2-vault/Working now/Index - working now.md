# Index - working now

*Live work only: the boards, the plans being executed, and the notes waiting for an answer. Finished work does not stay here.*

**The boards.** [[Task board]] holds the work a Claude session picks up. [[Plans]] indexes every plan, one note each in `Working now\Plans\`. [[Log]] records what happened when and how it was checked. [[Delivered]] says which output exists, where it is, and which version is the good one. What waits on Auke personally is not here — that is [[Auke's board]] in `Personal (Auke)\`, his only cockpit.

**When something is finished, MOVE the note to `Archive\` — never rename it.** Links keep working, the entry in [[Log]] keeps pointing at the same note, and nobody has to work out whether two names are the same thing.

| Note | What it answers, and when to open it |
|---|---|
| [[State of play — everything open on LUX2]] | Everything open on GitHub in the order it should be done: the 7 issues assigned to Auke, the 3 open pull requests, who is owed an answer, and the two decisions that are not work. Measured 2 Aug. |
| [[Task board]] | What still needs doing, what is in progress, what is done. Read at the start of every session. |
| [[Plans]] | Which plans exist and what state each is in. The index for the `Working now\Plans\` subfolder. |
| [[Log]] | What happened when, and how it was checked. Newest on top. |
| [[Delivered]] | Which output exists, its full path, and which version is the good one. |
| [[Analysis - where the results menu deviates from AnyLogic]] | Why the row of buttons top right is not the row the original showed, and what each difference costs to undo. |
| [[The right column, ten ways]] | The right column drawn eleven ways on a page of its own — how to open it, what each look is, what was measured, and where it lies to you. Waiting on card **A-56**. |
| [[Proposal - a try-out page for one part of the screen]] | Why we settle looks on a throwaway page at all: what other teams do, and the round-by-round loop between Auke and a session. Built out as the note above. |
| [[Corrected wording for the wave-2 numbers]] | The sentences to use for anything shown to the team about the cleanup numbers. It wins over any older wording. |
| [[Monday update — the weekend in numbers]] | The weekend's result for Erik and Ate, numbers first. |
| [[GitHub workflow - for Monday discussion]] | The open questions about how we use GitHub, laid out for the three of them to settle together. |

## Plans

| Note | What it covers |
|---|---|
| [[Architecture review — LUX v2 forward plan]] | What should happen next to make the port future-proof. Some lanes cleared, the rest open. |
| [[Plan - the simulation clock and the run button]] | A running clock with a start day and a speed, and a play button instead of automatic recalculation. |
| [[Plan - UI remainder after the transposition]] | Filling the empty panels left after the screens were rebuilt in the original's order. |
| [[Plan — visual redesign of the five screens]] | Making the five screens look like the original. |
| [[Plan — AnyLogic cleanup wave 2]] | Everything in the ported code that can still be cleaned safely, measured first and gated always. |
| [[_Plan template]] | The skeleton to copy when writing a new plan. |

## Worksheets

*Sheets Auke types into. A worksheet changes nothing by itself: a session carries the typed answers into the work.*

| Note | What it answers |
|---|---|
| [[How to change a word in the interface]] | The how-to for both word lists: which sheet the importer reads, and the route from a typed word to production. Open before typing into either sheet. |
| [[Worksheet - UI terms NL-EN]] | Every user-visible text in the interface, Dutch and English. Type over a cell and a session ships it. |
| [[Translations — all NL-EN pairs (best guess)]] | The full 1079-row Dutch/English table behind that sheet. |
| [[Dossier — Verbruik KPI scope-mix]] | Which consumption the "Verbruik" number counts, with the options and their cost. |
| [[Dossier — post-load RNG stream sharing]] | Whether random draws made after a model is loaded should share one stream. |
| [[Dossier - setCapacities_kW writes before validate]] | A ported routine that writes its values before it checks them, and what to do about it. |
| [[Dossier - getTotalProduction_kWh guard + inert asset-flow categories]] | Two faults inherited from the original that are inert in our code today. |
