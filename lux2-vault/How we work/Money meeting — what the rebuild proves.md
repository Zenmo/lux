# Money meeting — what the rebuild proves

*One page for people outside the project. No internal shorthand. Every number below was measured on the running software; where something is an estimate, it says so. Written 26 July 2026.*

## What LUX is

A working model of a whole neighbourhood or business park's energy system — electricity, heat and transport in one calculation. You change something (more solar panels, more electric cars, a battery, a bigger grid connection) and it computes what that does to grid load, peaks, self-supply, cost and CO2 over a full year.

## What was rebuilt, and why that matters commercially

The model used to live inside AnyLogic, a commercial simulation program. Three consequences followed from that: only people with a licence and the program installed could run it, it could not be put behind a web address, and every demonstration meant a laptop with the right software on it.

The same model now runs as an ordinary server program with a browser interface in front of it. No simulation licence is needed to run it, and what a client sees is a normal web page. That is the commercial point of the whole exercise: the model can now be shown to anyone, from anywhere, without installing anything.

## It computes the same numbers as the old model — signed off

- **Four headline totals per demo area reproduce to the last decimal.** Not "close enough" — the identical number. That comparison runs automatically on every change to the code, on both demo areas (a business park and a residential neighbourhood).
- **The books close.** Energy in equals energy out to eleven decimal places (measured: 0.0000000000146 MWh out on one machine, 0.0000000000728 on the other — rounding noise, nothing more).
- **The alarm was proved able to ring** before it was trusted: one last digit was broken on purpose and the check went red; a tiny energy imbalance was injected on purpose and the check went red.
- **It catches real faults.** One example from the record: a business park computed straight after a neighbourhood used to return 47,954.45 where the reference says 47,786.55129723124. A shared random-number pool was the cause; it is fixed and held by a test.
- **Formally signed off on 25 July 2026** by Auke Hoekstra, with Ate Hempenius — one of the model's own builders — agreeing on first look. It has not been reopened since.

## It is a working interface, not a mock-up

Measured by walking the running app in a browser against the live calculation engine:

| what | working |
|---|---|
| map layers | 8 of 8 |
| ways to select and filter connections | 13 of 14 |
| charts | 15 of 17 |
| controls on the single-company screen | 40 of 43 |

Two things that had been written off as unbuildable work: the nine vehicle sliders and the week grid of driving times. Dragging *electric cars* from 7 to 20 on one connection converted all 13 petrol cars and moved that connection's yearly use from 2,592 to 2,603 MWh — real numbers out of the engine, in the browser.

**Exactly one item on the whole screen is not fed by the calculation**, and it says so on screen in words. That is enforced by machinery, not by memory: every such item has to be listed in one file, and the build refuses to finish if one is left behind unlisted.

## It now looks like the original

The five screens sit where the original AnyLogic app puts them, behind the same clicks, with the original's proportions and colours: **45 colours sampled from the pixels of the original's own screenshots** (not guessed), and the original's own two house fonts now ship with the web app. Zero browser errors on every recorded run.

Pictures exist, and both sides are on disk:

- the rebuilt app, 8 screenshots of it running: `C:\dev\lux2\lux2-vault\assets\anylogic-order\`
- the original, 88 screenshots: `C:\dev\lux2\screenshots-anylogic\`

Where the original leans on colour alone, the rebuild adds a shape or a word — so the screens are readable by someone who cannot distinguish the colours.

## What is honestly still open

1. **About a dozen things the original has and the rebuild does not.** The larger ones: the month-by-hour heat map, the investment/cost window with its asset list, the weather read-outs, comparing two scenarios side by side, and CO2 for a single connection. Each one shows a panel *in the exact place the original has the real thing*, saying in words that it is not built yet — nothing is quietly missing.
2. **Dark mode does not look like the original yet.** It works and it is readable; the original's colours were applied to the light version first.
3. **English is a best-guess translation.** All interface text now has an English version and a language switch, but no domain expert has reviewed the English wording.
4. **Nothing is hosted yet.** There is no log-in and no server address. One of the two demo areas contains address-level personal data, so access control has to exist before any shared web address does — that is a legal requirement, not a preference.
5. **No customer has seen it.** Everything above is measured on our own machines.

## What it took

- **Calendar**: Saturday 25 July 11:30 to Sunday 26 July night — about 35 hours, over a weekend.
- **Work merged in that window**: 45 batches of change, each one blocked from merging until an automatic check passed. Nothing had to be undone.
- **Human time**: roughly two hours of decisions and looking, batched into a few sittings (an estimate; it was not clocked).
- We deliberately do **not** translate machine time into "what a team would have needed". That comparison is not measured, so it is not claimed.
