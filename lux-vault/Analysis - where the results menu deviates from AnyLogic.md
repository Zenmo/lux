# Analysis — where the results menu deviates from AnyLogic

*Written 27 Jul 2026, after Auke asked why the top-right menu of the Svelte app does not read like the AnyLogic one. Measured on working-tree `frontend/src/lib/results.ts` + `ResultsPanel.svelte` at commit `c946161`; the AnyLogic side is read from the two screenshots he pasted, from `C:\dev\lux2\screenshots-anylogic\` and from the derived specs in `Plans\Archive\` (the AnyLogic source itself is not in this repo — see §9 for what that limits).*

## The short answer

**Under *Energie* the original offers 4 buttons; we offer 9.** Two of the five extra ones (*Opslag*, *GTO*) are charts the AnyLogic app knows and can show — its demo project simply has them switched off. Three (*Balans*, *Apparaten*, *Gelijktijdigheid*) are ours: the underlying AnyLogic drawings exist, but in the original they have no button of their own — one lost its button in a rebuild, one is a *part of* the Profielen chart, and one never had one.

And **"nog niet gebouwd" is not the original's word — it is ours**, the honest marker Auke himself picked (option **B**, 26 Jul) for a control the original offers and we cannot serve yet.

Nothing here was invented as content: every one of the nine buttons draws numbers the engine really produces. What deviates is **where the menu puts them**.

---

## 1. How the menu is built — the same machine on both sides

The AnyLogic app Auke photographed is already the *rebuilt* results screen (the "UI-remake"), not the old long scroll list. Its menu works like this, and our Svelte version copies the machine exactly:

- up to **3 mode buttons** — Energie, Financieel, Duurzaamheid.
- under them a fixed pool of **6 chart buttons**, relabelled per mode. Six is a hard maximum: AnyLogic's own code throws away everything past slot 6.
- which charts go in those slots is **not fixed in the app** — it is a *setting of the project file*. AnyLogic's `f_initializeChartSelection_Energy` reads a list and fills the slots in list order, with Profielen forced into slot 1.

So the four buttons in Auke's screenshot are **the demo project's setting**, not a law of the app:

> Energie = `PROFILES, BAR_TOTALS, LOAD_DURATION_CURVES, SANKEY` → Profielen · Totalen · Netbelasting · Energie stromen

Our stand-in for that project setting is `CHART_SELECTION` in [results.ts:136](frontend/src/lib/results.ts:136). **That single list is where all five extra buttons come from.** Change it and the header follows; no component changes.

The **legal** membership list — what AnyLogic will *accept* in the Energie mode — is wider than the demo's four:

> `PROFILES, BAR_TOTALS, LOAD_DURATION_CURVES, SANKEY, GESPREKSLEIDRAAD_BEDRIJVEN, GESPREKSLEIDRAAD, BATTERY, GTO` (8)

## 2. The Energie row, button by button

| # | Our button | AnyLogic name | Is it an AnyLogic chart type? | Where it comes from |
|---|---|---|---|---|
| 1 | Profielen | Profielen | yes (`PROFILES`) | the demo's own list |
| 2 | Totalen | Totalen | yes (`BAR_TOTALS`) | the demo's own list |
| 3 | Net | Netbelasting | yes (`LOAD_DURATION_CURVES`) | the demo's own list |
| 4 | Stromen | Energie stromen | yes (`SANKEY`) | the demo's own list |
| 5 | Opslag | Opslag | **yes** (`BATTERY`) | legal in Energie, **commented out** in the demo settings — we switched it on |
| 6 | **Balans** | — | **no** | ours — see §3 |
| 7 | **Apparaten** | — | **no** | ours — see §4 |
| 8 | GTO | GTO | **yes** (`GTO`) | legal in Energie, **commented out** in the demo settings — we switched it on |
| 9 | **Gelijktijdigheid** | — | **no** | ours — see §4 |

Rows 1–6 are the six real buttons; 7–9 sit in the **second, indented row** underneath. That row is also ours: the original would silently discard buttons 7–9 (it keeps exactly six and drops the rest with a log line nobody sees). We kept the six-button rule — that part is faithful — but instead of dropping the surplus we show it, labelled, so nothing is unreachable. See [results.ts:189](frontend/src/lib/results.ts:189).

*(The screenshot also shows "Leidraad" and "Leidraad bedrijven" in that second row. Those two were removed on 27 Jul on Auke's instruction — [[Leidraad charts - parked until content]]. Today the second row has three items.)*

## 2a. The six-button cap has no reason to exist in our app *(Auke's question, 27 Jul)*

Auke asked why the six-slot maximum is still being treated as a rule now that we have left AnyLogic. The honest answer: **it is a leftover, and it is the direct cause of the split menu.**

**Why AnyLogic had it.** In AnyLogic the six buttons are *literal drawn shapes* — six rectangles with six text labels, placed on the canvas at design time (`c_chartButtons`, six 90×20 rounded rectangles). That presentation model cannot create a seventh shape while the app runs, so the code relabels the six it has and throws the rest of the list away with a log line. **It is a drawing-canvas limit, not a design opinion.**

**Why we have it.** Our row is generated from a list; a seventh button is a seventh array element. Nothing stops it. We reproduced the cap on purpose: while proving the port was faithful, the rule *itself* was part of what had to be demonstrated — the code comment says so, "deliberately MORE than 6 … so the 6-slot rule is visible in the running app instead of merely asserted" ([results.ts:130](frontend/src/lib/results.ts:130)). Then, because a silent drop is dishonest, we built a **second row** to make the dropped buttons reachable again.

So today the cap buys nothing and costs: a menu split into two rows that mean different things, an extra block of markup, and a paragraph of explanation. **We are working around a limitation we chose to keep.**

**The one real thing underneath it.** "How many buttons fit on one line" is a genuine question — the right rail is 440 px wide (560 px on wide screens), and card A-40 shortened four labels precisely so six would fit. Nine will not fit on one line at that width. So the layout constraint is real; *"exactly six, because the AnyLogic canvas had six shapes drawn on it"* is not the reason for it.

**Cost to drop the rule:** delete the trim in [results.ts:195](frontend/src/lib/results.ts:195) and the overflow block in [ResultsPanel.svelte:566](frontend/src/lib/components/ResultsPanel.svelte:566) — the row then wraps to two lines by itself, with every button equal. Roughly 15 minutes, no data or chart change. What is lost: the running app stops being evidence that the port reproduced AnyLogic's own rule. That mattered while parity was the deliverable; it is a demonstration, not a feature.

## 3. Where "Balans" comes from

Auke's reading is right that *Netto balans* is a sub-choice inside Profielen — **and it is also a separate drawing in AnyLogic**. Both are true, and that is the whole story:

- AnyLogic has a chart agent called **ChartBalans** with its own year/month sub-view. In the *older* AnyLogic UI it was what the **Totalen** button showed.
- In the rebuild, Totalen was repointed to a different drawing (`ChartBars`), and the ChartBalans line was **commented out**. ChartBalans still exists, still works, and no button reaches it any more.
- Inside Profielen, the *Netto Balans* radio does have a year case — and in AnyLogic that case **throws an error**: *"The Net Balance Year Graph does not exist."* The year picture was supposed to come from ChartBalans, which had just lost its button.

We drew that year picture anyway, and gave the orphaned drawing its button back. The result is a genuine duplication in our app: **Balans → Jaar** and **Profielen → Netto balans** call the same chart builder ([ResultsPanel.svelte:728](frontend/src/lib/components/ResultsPanel.svelte:728) and [:783](frontend/src/lib/components/ResultsPanel.svelte:783), both `yearBalanceOption`). The only things the Balans tab adds on top of the Profielen route are the **Maand** view (12 monthly bars) and two **CSV exports**.

**Deviation, plainly stated:** we promoted a drawing the original demoted, and we filled a hole where the original raises an error.

## 4. Where "Apparaten", "GTO" and "Gelijktijdigheid" come from

Auke's instinct that they carry valuable content is correct — all three draw real engine numbers. Their provenance differs:

**Apparaten** — this is *inside* Profielen in the original, not next to it. Look at his own AnyLogic screenshot: the **Consumptie** chart's legend reads "Elektr. behoefte basis · Opladen EVs" and **Productie** reads "Opwek zonne-energie · Opwek wind". Those legend entries **are** the per-device breakdown — the original stacks the devices inside the profile chart.

Our Profielen draws the same two charts but with **one line each** (total consumption, total production), and the device split moved to its own tab as horizontal bars of the year total per device.

The reason is a data limit, not a taste choice: the payload's week slices carry two summed series (`production_kW`, `consumption_kW`), while the per-device block carries **year totals only** — `{category, integral_MWh}`, no time series ([RapidRunSerializer.java:119](backend/merged/src/main/java/energy/lux/results/RapidRunSerializer.java:119)). A year total cannot be stacked into a week-long line chart. So the content could not go back where the original keeps it, and it got a tab instead of being thrown away. **Closing this properly means a serializer change** (per-category time series), not a menu change.

**GTO** — a full AnyLogic chart type (`GTO`), legal under Energie, that the demo project left commented out. It shows how much transport capacity the area needs contracted as one group versus the sum of the separate peaks. We switched it on because the engine already serves it at both model and group level. **No invention — a setting we changed.**

**Gelijktijdigheid** — an AnyLogic chart agent (`ChartGelijktijdigheid`) that has **no button anywhere in the original**: it is in no mode list and the screen-clearing routine does not even touch it. It draws the year electricity balance — generation, import, export side by side. We gave it a button. **This is the furthest we went from the original's menu.**

## 5. Where "nog niet gebouwd" comes from

Nothing in AnyLogic says this. It is **our** marker, and it exists because of Auke's own answer:

> Plan of 26 Jul, §8: the original has screens we deliberately don't have yet — **A** skip them · **B** show an empty panel in the right place saying "nog niet gebouwd" · **C** build them for real. Auke replied **"go = B"** at ~17:45.

Under Profielen it appears twice, and the reason differs:

| Control | Why the chip is there |
|---|---|
| **Live simulatie** | the original steps a clock and draws live; our version computes a whole year at once and has no stepping clock. |
| **Alle energiedragers** | measured on `GET /results` for both datasets: **only electricity has a time series** in the payload (`yearBalance_kW`, 35,040 quarter-hours). Gas, diesel & petrol, heat and hydrogen have year totals, monthly amounts and monthly CO₂ — nothing per quarter-hour or per week. There is nothing to stack, so the panel says so instead of inventing a split. |

The three radio rows themselves are **faithful, word for word**: Live Simulatie / Hoogste afname / Laagste afname / Jaar Overzicht · Alleen elektriciteit / Alle energiedragers / Netto Balans · Week / Dag. Only the chips are added.

## 6. Deviations the other way — what the original has and we don't

Naming only the ones inside this same screen:

1. **Profielen has no Export button in our app.** The original puts an Excel export at the right of the Profielen radio block (visible in Auke's screenshot). We have CSV exports on **Totalen** and **Balans**, and none on Profielen.
2. **The Profielen heatmap is missing.** The original has a "Bekijk heatmap" toggle on the year view that swaps the profile charts for a 12 × 24 month-by-hour consumption grid. We ported the *Netbelasting* heatmap and not this one.
3. **Profielen → Jaar overzicht shows something else.** The original draws year-long charts; we show the summer week and the winter week side by side. The word "year" and the picture do not match.

And one addition inside a faithful row: **Netbelasting has five view options with us, three in the original** (Jaar overzicht / Per seizoen / Heatmap). We added Dag-nacht and Week-weekend because our engine serves those curves — the original files them under Totalen instead.

## 7. The button words

Four of the six words were shortened on 27 Jul (card A-40) to keep the row on one line: Netbelasting → **Net**, Energie stromen → **Stromen**. Profielen and Totalen are unchanged. This is cosmetic and reversible in [labels.ts:54](frontend/src/lib/i18n/labels.ts:54); it does not touch which charts exist.

## 8. What each deviation costs to undo

| Deviation | Cost to revert | What is lost by reverting |
|---|---|---|
| Opslag, GTO on | one line in `CHART_SELECTION` | two working charts become unreachable |
| Balans as a button | one line + one row in `CHARTS` | the month view and the two CSV exports; the year chart stays reachable via Profielen → Netto balans |
| Apparaten as a button | one line + one row | the per-device breakdown becomes unreachable — it cannot go back into Profielen without a serializer change |
| Gelijktijdigheid as a button | one line + one row | the year electricity balance chart becomes unreachable |
| The second (overflow) row | delete a block in `ResultsPanel.svelte` | surplus charts go back to being silently dropped, as in the original |
| The six-button cap itself (§2a) | delete the trim + the overflow block | the running app stops demonstrating that we reproduced AnyLogic's own rule; the button row wraps to two lines instead |
| Short button words | six rows in `labels.ts` | the row wraps to two lines at the current rail width |

**Nothing in this list is expensive.** The menu is data, exactly as issue #5 asked for; reverting is editing a list, not rewriting screens.

## 9. Evidence, and what it does not cover

- Our side: read directly from the working tree — [results.ts](frontend/src/lib/results.ts), [ResultsPanel.svelte](frontend/src/lib/components/ResultsPanel.svelte), [labels.ts](frontend/src/lib/i18n/labels.ts), [charts.ts](frontend/src/lib/charts.ts), [RapidRunSerializer.java](backend/merged/src/main/java/energy/lux/results/RapidRunSerializer.java).
- AnyLogic side: the two screenshots Auke pasted, plus `screenshots-anylogic\chrome_qj2sOwbncI.png` (Profielen) and `chrome_p2nu40RPj7.png` (Totalen), plus the derived specs [[REMAKE_SPEC - UI_Results header + charts]] and [[REMAKE_DELTA - results]].
- **The limit:** the AnyLogic source tree is not in this repo. The AnyLogic statements above rest on those specs, which were written from the source and independently re-verified at the time (17 of 17 counts reconciled), not on a live re-read today. Everything about *our* app is measured directly.
- The 27 Jul screenshot in Auke's message predates the Leidraad removal, so it shows five items in the second row where the app now has three.

## Related

[[Demo - Svelte in the AnyLogic order]] · [[Reference - AnyLogic screen atlas]] · [[Port completeness register]] · [[Leidraad charts - parked until content]] · [[Plan - Svelte UI in the AnyLogic order]]
