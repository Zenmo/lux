---

kanban-plugin: board

---

## Decide (answer or veto)

- [ ] Verhuisd naar het centrale bord: `C:\spock\dashboard.md` (besluit Auke, 3 augustus 2026). Details van de oude kaarten: git-historie van dit bestand.


## Do

- [ ] Verhuisd naar het centrale bord: `C:\spock\dashboard.md` (besluit Auke, 3 augustus 2026). Details van de oude kaarten: git-historie van dit bestand.


## Waiting on others

- [ ] Verhuisd naar het centrale bord: `C:\spock\dashboard.md` (besluit Auke, 3 augustus 2026). Details van de oude kaarten: git-historie van dit bestand.


## Done

- [x] **A-42 · The chart menu is split over two rows because AnyLogic could only draw six buttons — do we drop that limit?**
	**Auke besliste al: de limiet vervalt.**
	AnyLogic's menu had exactly six buttons because they were six shapes drawn on its canvas; it could not make a seventh while running. We copied that limit, and then built a second row underneath to reach the buttons the limit pushed out. In our app nothing stops a seventh button. Why it is written down: [[Analysis - where the results menu deviates from AnyLogic]] §2a.
	**Do you want one menu instead of two rows?**
	- **A** — drop the limit: one menu, every button equal, wrapping to a second line when it needs to. *(~15 min; no chart or number changes)* **← recommended**
	- **B** — leave it: six buttons plus an indented second row, as today. *(no work; the split stays, and it only makes sense if you know the AnyLogic story)*
	- **C** — keep six and hide the rest again, like the original. *(~5 min; three working charts become unreachable — only sensible together with option C on A-41)*
	**Answer nothing and nothing changes** — the two rows stay.
	Auke: we drop the limit and forget it ever existed.
- [x] **A-57 · CLOSED 29 Jul — you answered by saying you expected to see the folder renamed in Explorer, so it is renamed there now.** `C:\dev\lux2\lux2-vault` is the folder; `lux-vault` is gone from the directory. **157 files moved, 171 references rewritten across 64 files, 0 path references to the old name left.** [PR #68](https://github.com/Zenmo/lux2/pull/68) is merged. **The 46 files git does not track had to be moved by hand** — 34 MB of attachments under `assets\` and your Obsidian window layout — because git only moves what it tracks; they are all in the new folder. **Reopen your vault at `C:\dev\lux2\lux2-vault`**: Obsidian remembers a folder path, and that path no longer exists. Notes, layout, theme and settings all moved with it. *The one thing that stays true: `main` still has no vault at all, so the new name reaches the team when the interface work does — nothing waits on you for that.*
- [x] **A-55 · CLOSED 29 Jul — the note is back, without anyone deciding anything.** [[Analysis - shadows on the business park]] returned when the vault folder was renamed: the rename was built from the project's saved history, where the note was always safe, so it came back with everything else. It now sits at `C:\dev\lux2\lux2-vault\About the code\`, and the link from [[Index - the code notes]] leads somewhere again. **If you did delete it on purpose, deleting it again is one keystroke** — nothing here depends on it.
- [x] **A-54 · CLOSED 29 Jul — your words: "put them back with the same wording", and both blocks are back verbatim.** Transport page 2/2 *Bedrijven — voertuigmix* and the *Lokaal niveau* block under the four Regionaal-niveau sliders are on screen again in the Dutch you already reviewed: **6 label rows restored byte-identical**, not retyped. Your point — that the label was about *building* the missing function, never about the words — is now the rule in the code: the "nog niet gebouwd" label goes only where the original's function was really built. Measured against that rule, **1 of the 11** places qualifies (*Live simulatie*, which really does play the computed year), and the other **10** carry the label **above** their new content instead of in place of it. Checked in the running app on the business park: 1 chip in the Profielen chain, 0 labels on the live view, 3 in the company screen each above its content. Gate green in 4 s on the committed tree, `svelte-check` 186 files / 0 errors / 0 warnings. *(This card briefly also carried the number A-50, which the demo checklist already had.)*
- [x] **A-50 · CLOSED 29 Jul — this was the checklist for this morning's demo, and that moment has passed.** The runbook behind it stays useful for the next one: [[Demo runbook — tomorrow morning, on the laptop]] — 25.4 seconds from a cold double-click to a working screen, a slider recompute 13–17 s, the first Woonwijk click 6.8 s and every one after it 8 ms, 0 browser errors over nine result tabs and both areas. **One thing it found outlives the demo and is now on the [[Task board]]**: when a recompute fails, the error panel *replaces* the sliders and all the results instead of appearing above them, it has no close button, and it names the wrong cause. F5 remains the whole remedy until that is fixed.
- [x] **A-46 · CLOSED 29 Jul — your words: "it's perfect right now."** That is option A: the running clock stays in the results column on the right, where the original keeps it. Energie → Profielen → **Live simulatie** plays the computed year with play/pause, back to 1 January, four speeds, four windows and a slider to pick any moment, and it drives the map and the graph off the same cursor.
- [x] **A-45 · CLOSED 29 Jul — your words: "it works perfectly now."** The flicker that started this card was fixed earlier: the map's background had been deleted and rebuilt eleven times a second, and it is zero times now. You closed the rest of it on what the app actually does, so nothing further was built for it — the ground keeps its daytime look, which was option C.
- [x] **A-52 · CLOSED 29 Jul — you answered in chat: IFR is back, and the twenty names go to the team.** [[How we build software here]] runs on **IFR — Instrument Flight Rules**, with the aviation metaphor, the three-line division of labour (you set destination and acceptance, the machine implements, the instruments accept), and the twenty candidate names as the final section for the team to vote on. Four of the twenty are flagged as near-misses of names already taken. The table is the last section, so it lifts out in one keystroke once a name wins.
- [x] **A-51 · CLOSED 29 Jul — you said no meta information at all, and the note was rewritten end to end.** Every line about why the description was made is gone: the opening about how the word lands with coders, the naming shortlist and taglines, the "what a sceptic will say" section, and every defensive framing. [[How we build software here]] now opens on the name and the definition and never mentions itself. IFR is dropped; the name choice moved to **A-52**.
- [x] **A-44 · CLOSED 27 Jul — you said "the discarding of the ID is the step that is wrong and should just be removed", and that is exactly what was done: the buildings colour in 3D+.** Switch on a data layer and every roof takes its own building's colour, the same colour the flat map gives that same building. **Measured in the running app, both areas, no errors in the browser: Woonwijk 384 of 384 roofs exactly right, Bedrijventerrein 141 of 141, none wrong.**
	**Your fallback is in too**, and it turned out to be needed in a different form than expected: the buildings the national service has no 3D shape for are **exactly** the ones it has no height for either (4 of 658 in the Woonwijk, 12 of 162 on the Bedrijventerrein — all new-build, permit granted or construction started, because the service reconstructs from a laser scan that does not exist yet). So a "block at its own height" can never apply to them; they now show as their flat outline instead of disappearing, and nothing is given an invented height.
	**Nothing was thrown away to get this**: the 3D model files are the same size with the same triangles; only the list of which building owns which stretch was added back. Drawing costs the same as before — the whole neighbourhood is still one pass.
	**One honest limit**: no human has looked at it. Screenshots of this map freeze in the machine's browser, so every number above is read out of the running app rather than seen. Worth a glance in the app on **`http://localhost:5175`** — switch to 3D+ and turn on a layer. The full account: [[Proposal - colouring the buildings in 3D+]].
- [x] **A-16 · CLOSED 27 Jul — your waiver is executed: the interface is English end to end.** You said *"fill in english for anything Dutch, even if you are unsure"*, and that is done: 818 more texts moved into the word list (261 → 1079 rows), best-guess English on every one. Walking the running app with the switch on **EN**, exactly **one** Dutch frontend text is left — the language switch's own tooltip, which is bilingual on purpose — plus **five** names the *engine* sends (Buurtbatterij, Bedrijven, Bedrijven met PV op dak, Besparing elektriciteitsverbruik, Curtailment opwek), which need a backend change, not a frontend one.
	The file you asked for: [[Worksheet - UI terms NL-EN]] — every row with key, Dutch, English and the screen each belongs to. **To fix a word: type a better English in that note and tell any session "ingest the term sheet".** Nothing else waits on you. *(It used to be a separate sheet named "Translations — all NL-EN pairs"; on 3 Aug, A-48, its screen column moved into the worksheet and the second sheet was retired, so there is one place to type now instead of two.)*
- [x] **A-53 · CLOSED 29 Jul — you answered by asking for it: the right column, ten alternatives, built.** Your words: *"build this isolated html page for the right column… give me 10 alternatives based on how other designers do it that I can try out."* It exists — double-click `C:\dev\lux2\design-lab\start.bat` and eleven versions of the right column open in your browser: today's, plus ten. What each one is, what was measured and where it lies to you: [[The right column, ten ways]]. The reading behind the method stays in [[Proposal - a try-out page for one part of the screen]]. **Which look you want is a new card, A-56.**
- [x] **A-35 · REVERSED 29 Jul, at your own request — every box is round on all four corners again.** You asked on 28 July to “ditch the pointed upper right corner and return to all rounded corners”, so the shape and the script that checked it are gone. Measured in the running app, both light and dark, 0 browser errors: **0 boxes anywhere left with a squared top-right**. The original choice, for the record: You picked **B** in chat: *"make all rectangles have round corners except of the top right corner that would be truly rectangular."* It is on `main` and you can see it on **`http://localhost:5175`** — no separate try-out port any more, this is simply how the app looks now.
	**What it covers**: panels, cards, buttons, the outlines of the choice lists you asked for by name, inputs, pop-ups, the map legend, the results screen and the company screen. Counted on the running app: **68 boxes** carry the new corner, **0** are left with a round top-right, in both the light and the dark theme, with no errors in the browser.
	**Two things deliberately keep their old shape** — say the word if you want either changed: **round things stay round** (the radio dots, the zoom button on the map, the round icon buttons — a square corner on a circle just looks broken), and **the tiny colour blocks in the legends stay as they are** (they are 9–16 pixels wide; a notch that small reads as a printing fault, and their shape is what tells the rows apart, which matters more than style).
	**One thing worth knowing**: boxes that are glued to the box above them — the tab strips and the panel hanging under them — have no free top-right corner to square, so they look the same as before. That is the shape working, not a miss.
	The four try-out branches and their ports are gone; the write-up stays in [[POC - corner shapes]]. Nothing waits on you.
- [ ] Older closed cards live in [[Board archive - cards Auke has closed]].




%% kanban:settings
```
{"kanban-plugin":"board","show-checkboxes":false,"lane-width":400,"full-list-lane-width":true}
```
%%