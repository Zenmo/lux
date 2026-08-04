# Vault reorganisation — what changed and why

*This note's subject is the reorganisation itself, so it describes a process on purpose. Every other note in this vault says only what is true now.*

## What happened, in numbers

On **27 July 2026** all **119** notes in this vault moved into **five** plainly-named folders, **5** notes were renamed, **9** notes were cut down, and **17** short notes were written (this one included). **Nothing was deleted, and no sentence was reworded**: text that moved from one note to another moved verbatim, cut with a tool rather than retyped. Of the 119 notes, **115** have a new path and **4** kept the exact path they had — [[Start here]], [[Workflow]], [[About this vault]] and [[Auke's board]]. The vault now holds **136** notes: the same 119, plus the 17 new ones.

The moves and the renames landed in three commits: `e2d644d`, `88c8f06`, `0fe3b79`. The five renames carried **21** wikilinks rewritten to match, so no link in the vault points at an old name; the vault's other links — **759** in total, counted on the working tree on 27 July — were untouched, because moving a note does not change a link. Obsidian resolves a link by the note's name alone, not by its folder.

`Workflow.md` stayed at the vault root on purpose. `C:\dev\lux2\CLAUDE.md` loads it from that exact path into every AI session, so that path must never change.

**How to check that nothing was lost.** Section 3 lists all 119 notes, old path on the left and new path on the right, grouped by where they landed. Section 4 names the 5 renames. Section 5 names every note that got smaller, what came out of it, and which note now holds that text. Nothing else was removed from any note.

## The five areas

| Folder | What is in it | Index note |
|---|---|---|
| `About the code\` | The application, the repository, the API, the model data, and everything about the AnyLogic app being copied. The only folder a coder needs. | [[Index - the code notes]] |
| `Working now\` | Live boards, open plans, and worksheets waiting for an answer. | [[Index - working now]] |
| `How we work\` | How this project runs, what we learned, and the research behind it. A new person or a new AI session reads this first. | [[Index - how we work]] |
| `Personal (Auke)\` | Auke's own planning space. It binds nobody, and it deliberately has no index note. | — |
| `Archive\` | Finished. Nobody grooms it and nobody has to read it. | [[Index - the archive]] |

The root keeps three notes and nothing else: [[Start here]], [[Workflow]], [[About this vault]].

**Why five, and why these names.** A folder is worth having only if its name predicts what is inside it. Before this pass, `Plans\` held 27 notes of which about 9 were plans, and the root held the working agreement next to a 176 KB data table. The five names above are the kinds of reader this vault has — the coder, the project itself, the director — plus the pile that falls out of them: things nobody has to read again. No numbering scheme, no codenames, no framework imported wholesale.

**The rule matters more than the tree.** `Plans\` became a mixed bag because nothing said what belonged in it, and moving notes into nicer folders without writing that rule down would reproduce the same drift within weeks, at the current rate of roughly 119 notes in three weeks. So the rule landed with the move: five questions in a fixed order, first yes wins, in [[Where a new note goes]], with the short form in [[Workflow]].

**How a note cools: by being moved to `Archive\`, never by being renamed.** That single sentence is what keeps the scheme safe under 759 links, and it is why eight names hold forever whichever folder they sit in: Start here, Auke's board, Task board, Plans, Delivered, Log, Repo map, Decision archive. Every live location has an archive counterpart that needs no rename — an open plan slides from `Working now\Plans\` to `Archive\Closed plans\`, an answered worksheet from `Working now\Worksheets\` to `Archive\Reports and answers\`, a finished report from `Working now\` to the same place.

## The 119 notes, old path to new path

Paths are relative to `C:\dev\lux2\lux2-vault\`.

### Stayed at the root — 3 notes

| Old path | New path |
|---|---|
| `About this vault.md` | `About this vault.md` |
| `Start here.md` | `Start here.md` |
| `Workflow.md` | `Workflow.md` |

### Into `About the code\` — 26 notes

| Old path | New path |
|---|---|
| `Analysis - deploying LUX2 on a Hetzner server.md` | `About the code/Analysis - deploying LUX2 on a Hetzner server.md` |
| `Engine requests - what the screens still need from the API.md` | `About the code/Engine requests - what the screens still need from the API.md` |
| `Leidraad charts - parked until content.md` | `About the code/Leidraad charts - parked until content.md` |
| `Machine 2 setup.md` | `About the code/Machine 2 setup.md` |
| `Reference - AnyLogic screen atlas.md` | `About the code/The original AnyLogic app/Reference - AnyLogic screen atlas.md` |
| `Reference - the scripts in this repo.md` | `About the code/Reference - the scripts in this repo.md` |
| `Repo map.md` | `About the code/Repo map.md` |
| `Research - sun rise and set in 3D-plus mode.md` | `About the code/Research - sun rise and set in 3D-plus mode.md` |
| `Screen prints Anylogic applicatie voor namaken in Svelte omgeving.md` | `About the code/The original AnyLogic app/Screenshot list - the 88 captures of the original app.md` |
| `Plans/Contract inventory - the 9 API endpoints.md` | `About the code/Contract inventory - the 9 API endpoints.md` |
| `Plans/Port completeness register.md` | `About the code/Port completeness register.md` |
| `Plans/Research - UI text management (NL-EN).md` | `About the code/Research - UI text management (NL-EN).md` |
| `Plans/UI key screenshots.md` | `About the code/UI key screenshots.md` |
| `Plans/Archive/Design note - recreating the project file (issues 3 + 7).md` | `About the code/Design note - recreating the project file (issues 3 + 7).md` |
| `Plans/Archive/Format provenance - Track C.md` | `About the code/Format provenance - Track C.md` |
| `Plans/Archive/Kotlin middleware - Track K research.md` | `About the code/Kotlin middleware - Track K research.md` |
| `Plans/Archive/REMAKE_DELTA - demo.md` | `About the code/The original AnyLogic app/REMAKE_DELTA - demo.md` |
| `Plans/Archive/REMAKE_DELTA - engine.md` | `About the code/The original AnyLogic app/REMAKE_DELTA - engine.md` |
| `Plans/Archive/REMAKE_DELTA - interface.md` | `About the code/The original AnyLogic app/REMAKE_DELTA - interface.md` |
| `Plans/Archive/REMAKE_DELTA - results.md` | `About the code/The original AnyLogic app/REMAKE_DELTA - results.md` |
| `Plans/Archive/REMAKE_SPEC - UI_EnergyHub + UI_company + UI_Tabs + tabArea.md` | `About the code/The original AnyLogic app/REMAKE_SPEC - UI_EnergyHub + UI_company + UI_Tabs + tabArea.md` |
| `Plans/Archive/REMAKE_SPEC - UI_Results header + charts.md` | `About the code/The original AnyLogic app/REMAKE_SPEC - UI_Results header + charts.md` |
| `Plans/Archive/REMAKE_SPEC - Zero_Interface shell.md` | `About the code/The original AnyLogic app/REMAKE_SPEC - Zero_Interface shell.md` |
| `Plans/Archive/REMAKE_SPEC - tabElectricity + tabHeating.md` | `About the code/The original AnyLogic app/REMAKE_SPEC - tabElectricity + tabHeating.md` |
| `Plans/Archive/REMAKE_SPEC - tabMobility + tabEHub.md` | `About the code/The original AnyLogic app/REMAKE_SPEC - tabMobility + tabEHub.md` |
| `Plans/Archive/Readable Java template - Track C.md` | `About the code/Readable Java template - Track C.md` |

### Into `Working now\` — 20 notes

| Old path | New path |
|---|---|
| `Analysis - where the results menu deviates from AnyLogic.md` | `Working now/Analysis - where the results menu deviates from AnyLogic.md` |
| `Delivered.md` | `Working now/Delivered.md` |
| `Log.md` | `Working now/Log.md` |
| `Monday update - the weekend in numbers.md` | `Working now/Monday update - the weekend in numbers.md` |
| `Plans.md` | `Working now/Plans.md` |
| `Task board.md` | `Working now/Task board.md` |
| `Translations - all NL-EN pairs (best guess).md` | `Working now/Worksheets/Translations - all NL-EN pairs (best guess).md` |
| `Plans/Architecture review - LUX v2 forward plan.md` | `Working now/Plans/Architecture review - LUX v2 forward plan.md` |
| `Plans/GitHub workflow - for Monday discussion.md` | `Working now/GitHub workflow - for Monday discussion.md` |
| `Plans/Plan - AnyLogic cleanup wave 2.md` | `Working now/Plans/Plan - AnyLogic cleanup wave 2.md` |
| `Plans/Plan - UI remainder after the transposition.md` | `Working now/Plans/Plan - UI remainder after the transposition.md` |
| `Plans/Plan - the simulation clock and the run button.md` | `Working now/Plans/Plan - the simulation clock and the run button.md` |
| `Plans/Plan - visual redesign of the five screens.md` | `Working now/Plans/Plan - visual redesign of the five screens.md` |
| `Plans/Worksheet - UI terms NL-EN.md` | `Working now/Worksheets/Worksheet - UI terms NL-EN.md` |
| `Plans/Archive/Dossier - Verbruik KPI scope-mix.md` | `Working now/Worksheets/Dossier - Verbruik KPI scope-mix.md` |
| `Plans/Archive/Dossier - getTotalProduction_kWh guard + inert asset-flow categories.md` | `Working now/Worksheets/Dossier - getTotalProduction_kWh guard + inert asset-flow categories.md` |
| `Plans/Archive/Dossier - post-load RNG stream sharing.md` | `Working now/Worksheets/Dossier - post-load RNG stream sharing.md` |
| `Plans/Archive/Dossier - setCapacities_kW writes before validate.md` | `Working now/Worksheets/Dossier - setCapacities_kW writes before validate.md` |
| `Plans/Archive/_Plan template.md` | `Working now/Plans/_Plan template.md` |
| `Log-sessions/wave2/CORRECTIONS.md` | `Working now/Corrected wording for the wave-2 numbers.md` |

### Into `How we work\` — 11 notes

| Old path | New path |
|---|---|
| `Decision archive.md` | `How we work/Decision archive.md` |
| `How to Git.md` | `How we work/How to Git.md` |
| `Money meeting - what the rebuild proves.md` | `How we work/Money meeting - what the rebuild proves.md` |
| `Watching the work - a director's guide.md` | `How we work/Watching the work - a director's guide.md` |
| `Plans/Research - Knowledge bases for humans and AI.md` | `How we work/Research - Knowledge bases for humans and AI.md` |
| `Plans/Research - Lessons from knowledge management research.md` | `How we work/Research - Lessons from knowledge management research.md` |
| `Plans/Research - Measured evidence on AI memory and AI-maintained notes.md` | `How we work/Research - Measured evidence on AI memory and AI-maintained notes.md` |
| `Plans/Research - Obsidian and the markdown tool landscape.md` | `How we work/Research - Obsidian and the markdown tool landscape.md` |
| `Plans/Strategy - LUX v2.md` | `How we work/Strategy - LUX v2.md` |
| `Plans/Archive/Proposal - gate the commit, not the desk.md` | `How we work/Proposal - gate the commit, not the desk.md` |
| `Log-sessions/wave2/INCIDENT-rebase-trap.md` | `How we work/The rebase trap - how a pull request grew behind our back.md` |

### Stayed in `Personal (Auke)\` — 1 note

| Old path | New path |
|---|---|
| `Personal (Auke)/Auke's board.md` | `Personal (Auke)/Auke's board.md` |

### Into `Archive\` — 58 notes

| Old path | New path |
|---|---|
| `Demo - Svelte in the AnyLogic order.md` | `Archive/Reports and answers/Demo - Svelte in the AnyLogic order.md` |
| `Proposal - colouring the buildings in 3D+.md` | `Archive/Reports and answers/Proposal - colouring the buildings in 3D+.md` |
| `git-state.md` | `Archive/Reports and answers/Git state snapshot - 26 July.md` |
| `Plans/Audit - visual state of the five screens.md` | `Archive/Reports and answers/Audit - visual state of the five screens.md` |
| `Plans/Auke's review checklist.md` | `Archive/Reports and answers/Auke's review checklist.md` |
| `Plans/Fable session brief - conduct the rest of the weekend.md` | `Archive/Closed plans/Fable session brief - conduct the rest of the weekend.md` |
| `Plans/LIVE - marathon progress board.md` | `Archive/Reports and answers/Marathon progress board - the 25-26 July run.md` |
| `Plans/Marathon 25-26 July and week plan.md` | `Archive/Closed plans/Marathon 25-26 July and week plan.md` |
| `Plans/POC - corner shapes.md` | `Archive/Reports and answers/POC - corner shapes.md` |
| `Plans/Phase 2 handoff - Sunday + Monday.md` | `Archive/Closed plans/Phase 2 handoff - Sunday + Monday.md` |
| `Plans/Plan - GUI proven complete (dummy data declared).md` | `Archive/Closed plans/Plan - GUI proven complete (dummy data declared).md` |
| `Plans/Plan - Svelte UI in the AnyLogic order.md` | `Archive/Closed plans/Plan - Svelte UI in the AnyLogic order.md` |
| `Plans/Proof - GUI tour 25 July.md` | `Archive/Reports and answers/Proof - GUI tour 25 July.md` |
| `Plans/Run plan - wave 2 unattended overnight.md` | `Archive/Closed plans/Run plan - wave 2 unattended overnight.md` |
| `Plans/Archive/Monday debrief - input for Fable.md` | `Archive/Reports and answers/Monday debrief - input for Fable.md` |
| `Plans/Archive/Prompt 1 - plan the GUI proven complete (dummy data declared).md` | `Archive/Closed plans/Prompt 1 - plan the GUI proven complete (dummy data declared).md` |
| `Plans/Archive/Prompt 2 - plan AnyLogic cleanup wave 2.md` | `Archive/Closed plans/Prompt 2 - plan AnyLogic cleanup wave 2.md` |
| `Plans/Archive/Prompt 3 - plan the visual redesign.md` | `Archive/Closed plans/Prompt 3 - plan the visual redesign.md` |
| `Plans/Archive/Prompt 4 - plan the seven-day master list.md` | `Archive/Closed plans/Prompt 4 - plan the seven-day master list.md` |
| `Plans/Archive/Verbruik definition dossier.md` | `Archive/Reports and answers/Verbruik definition dossier.md` |
| `Log-sessions/G1-demo.md` | `Archive/Session logs/G1-demo.md` |
| `Log-sessions/G1-interface-remake.md` | `Archive/Session logs/G1-interface-remake.md` |
| `Log-sessions/G1-results.md` | `Archive/Session logs/G1-results.md` |
| `Log-sessions/ORCH-claims.md` | `Archive/Session logs/ORCH-claims.md` |
| `Log-sessions/ci-svelte-check.md` | `Archive/Session logs/ci-svelte-check.md` |
| `Log-sessions/g0.md` | `Archive/Session logs/g0.md` |
| `Log-sessions/g3.md` | `Archive/Session logs/g3.md` |
| `Log-sessions/g4-1-shell.md` | `Archive/Session logs/g4-1-shell.md` |
| `Log-sessions/g4-2-map.md` | `Archive/Session logs/g4-2-map.md` |
| `Log-sessions/g4-3-filter.md` | `Archive/Session logs/g4-3-filter.md` |
| `Log-sessions/g4-4-company.md` | `Archive/Session logs/g4-4-company.md` |
| `Log-sessions/g4-5-ehub.md` | `Archive/Session logs/g4-5-ehub.md` |
| `Log-sessions/group-order.md` | `Archive/Session logs/group-order.md` |
| `Log-sessions/issue6-run.md` | `Archive/Session logs/issue6-run.md` |
| `Log-sessions/phase0.md` | `Archive/Session logs/phase0.md` |
| `Log-sessions/shared-prod-dist.md` | `Archive/Session logs/shared-prod-dist.md` |
| `Log-sessions/track-a.md` | `Archive/Session logs/track-a.md` |
| `Log-sessions/track-a2.md` | `Archive/Session logs/track-a2.md` |
| `Log-sessions/track-a3.md` | `Archive/Session logs/track-a3.md` |
| `Log-sessions/track-c.md` | `Archive/Session logs/track-c.md` |
| `Log-sessions/trackK.md` | `Archive/Session logs/trackK.md` |
| `Log-sessions/wave2/CHECK-frozen-floor.md` | `Archive/Session logs/AnyLogic cleanup wave 2/CHECK-frozen-floor.md` |
| `Log-sessions/wave2/CLOSING.md` | `Archive/Session logs/AnyLogic cleanup wave 2/CLOSING.md` |
| `Log-sessions/wave2/CORRECTIONS-orchestrator.md` | `Archive/Session logs/AnyLogic cleanup wave 2/CORRECTIONS-orchestrator.md` |
| `Log-sessions/wave2/FINDINGS-round2.md` | `Archive/Session logs/AnyLogic cleanup wave 2/FINDINGS-round2.md` |
| `Log-sessions/wave2/INCIDENT-ci-outage-and-my-sixth-error.md` | `Archive/Session logs/AnyLogic cleanup wave 2/INCIDENT-ci-outage-and-my-sixth-error.md` |
| `Log-sessions/wave2/U0.md` | `Archive/Session logs/AnyLogic cleanup wave 2/U0.md` |
| `Log-sessions/wave2/U1.md` | `Archive/Session logs/AnyLogic cleanup wave 2/U1.md` |
| `Log-sessions/wave2/U10.md` | `Archive/Session logs/AnyLogic cleanup wave 2/U10.md` |
| `Log-sessions/wave2/U2.md` | `Archive/Session logs/AnyLogic cleanup wave 2/U2.md` |
| `Log-sessions/wave2/U3.md` | `Archive/Session logs/AnyLogic cleanup wave 2/U3.md` |
| `Log-sessions/wave2/U4.md` | `Archive/Session logs/AnyLogic cleanup wave 2/U4.md` |
| `Log-sessions/wave2/U6.md` | `Archive/Session logs/AnyLogic cleanup wave 2/U6.md` |
| `Log-sessions/wave2/U7.md` | `Archive/Session logs/AnyLogic cleanup wave 2/U7.md` |
| `Log-sessions/wave2/U8.md` | `Archive/Session logs/AnyLogic cleanup wave 2/U8.md` |
| `Log-sessions/wave2/U9.md` | `Archive/Session logs/AnyLogic cleanup wave 2/U9.md` |
| `Log-sessions/wave2/VERIFY-round2.md` | `Archive/Session logs/AnyLogic cleanup wave 2/VERIFY-round2.md` |
| `Log-sessions/wave2/VERIFY.md` | `Archive/Session logs/AnyLogic cleanup wave 2/VERIFY.md` |

## The five renames, and why each one

| Old name | New name | Links rewritten | Why |
|---|---|---|---|
| `LIVE - marathon progress board` | [[Marathon progress board - the 25-26 July run]] | 14 | The run is over, so the word LIVE in the title was false. A label that lies is exactly what reads as mess. |
| `Screen prints Anylogic applicatie voor namaken in Svelte omgeving` | [[Screenshot list — the 88 captures of the original app]] | 3 | The whole title was Dutch, against the project's own English rule, and it did not say what the note is. |
| `CORRECTIONS` | [[Corrected wording for the wave-2 numbers]] | 3 | It is the only note that left the session-log folder for `Working now\`, and a file called CORRECTIONS.md sitting beside the boards means nothing. |
| `INCIDENT-rebase-trap` | [[The rebase trap - how a pull request grew behind our back]] | 1 | It becomes a standing lesson in `How we work\`, and the shouty prompt-shaped name is the shape the working agreement bans. |
| `git-state` | [[Git state snapshot - 26 July]] | 0 | A machine-written snapshot of one day, and the only lowercase-hyphen filename in the vault. Nothing linked to it, so nothing could break. |

14 + 3 + 3 + 1 + 0 = **21 links rewritten**.

**Renaming is the only dangerous step, which is why it was done separately.** A folder move rewrites nothing and breaks nothing. A rename breaks every link pointing at the old name — and a rename done with git, in a shell, or in any editor other than Obsidian breaks them *silently*: the link keeps sitting there in the text and only fails when somebody clicks it, possibly weeks later. All five renames were therefore done inside the Obsidian app, which rewrites the callers, in commits that contain nothing but the renames. The moves went first, in their own commit, with explicit paths.

## The nine notes that were cut down

Each of these kept its name and its place. Only text left it, verbatim, and the source keeps a pointer line to where that text now lives. Two of the nine appear twice in the table below, because text left them in two directions.

| Note | What came out of it | Where it went |
|---|---|---|
| [[Log]] — 700 lines / 168,972 bytes, now 249 lines / 51,974 bytes | The 63 entries of 25 and 26 July: 459 lines, cut with a tool, never retyped. Re-joining the two halves reproduces the original byte for byte (md5 `eb7774f9c5f6a2dc168ee71ae7930763`). | [[Log 2026-07-25 to 26 - the marathon weekend]] |
| [[Log]] (same note) | The tooling lessons that sat scattered one per entry, distilled into 18 lessons in five groups. New prose; every commit id in it comes from the diary, none invented. | [[What the tooling taught us - lessons from the build]] |
| [[Worksheet - UI terms NL-EN]] — 1,184 → 1,141 lines, prose head 50 → 7 lines | Its half of the hand-written instructions. All 1,087 table rows are untouched: the table region hashes the same before and after (`715fafd12d653502`). | [[How to change a word in the interface]] |
| [[Translations — all NL-EN pairs (best guess)]] — 1,344 → 1,287 lines, prose head 65 → 8 lines | Its half of the instructions, plus the measurement of the English sweep (33 lines, `diff` reports identical). All 1,079 table rows are untouched (`ed7a2d8c89c37df7`). | [[How to change a word in the interface]] and [[The English sweep — what 818 moved strings measured]] |
| [[Auke's board]] — 36,817 → 20,366 bytes | 25 closed cards from the Done lane, byte-verbatim in Auke's own wording; the three most recent closes stay on the board. One card found unticked among the closed ones — A-22, two laptop steps only Auke can do — is still open and went back to the board's Do lane. Decide and Waiting on others are otherwise untouched. | [[Board archive - cards Auke has closed]] |
| [[Auke's board]] (same note) | The standing accessibility to-do, now a full note: the rule, the 10 places that already comply, and the 11 measured places where the five screens still break it. On the board it is one line pointing there. | [[Colour never carries meaning alone]] |
| [[Task board]] — now 54 lines / 13,698 bytes | All three Done sections: 4,895 bytes, 15 bullets, verbatim. To do, In progress and the pointer to Auke's board are unchanged. | [[Task board archive - finished items]] |
| [[Contract inventory — the 9 API endpoints]] — 875 → 840 lines | The eleven observations at the end, 35 lines verbatim. The nine endpoint trees were not touched. | [[What the API inventory revealed]] |
| [[Monday debrief — input for Fable]] — 124 → 126 lines | The six bullets of its section 9, verbatim. The debrief keeps section 9 in full and gained a pointer line. | [[What must never be claimed about this port]] |
| [[POC - corner shapes]] — unchanged, plus one pointer line | The standing square-corner rule and the check that enforces it, written up as its own note. | [[The square corner rule and how it is checked]] |
| [[U8]] — 235 → 236 lines | The rule about private fields on classes the JSON writer can see, from its section 2c. | [[Never delete a private field from a Jackson-visible class]] |

## What this pass deliberately did not do

- **It did not rename the 17 session-log files** named `U0`, `U1`, `VERIFY`, `CLOSING`, `FINDINGS-round2` and so on. They are opaque to anyone who was not in that session, but they are cold archive material, and renaming 17 files to tidy a folder nobody should open is not worth the link risk. The folder around them says what they are instead — `Archive\Session logs\AnyLogic cleanup wave 2\` — and folder names carry no link risk at all.
- **It did not choose between the two word lists.** [[Worksheet - UI terms NL-EN]] and [[Translations — all NL-EN pairs (best guess)]] are two editable copies of the same generated data whose row counts already differ, 1,087 against 1,079, so a correction typed into the wrong one is silently lost. That choice is Auke's, and it is now card **A-48** on [[Auke's board]]. This pass only lifted the hand-written prose out of both into [[How to change a word in the interface]], which states in its first line which of the two the importer actually reads.
- **It did not prune [[Workflow]].** Anything taken out of that file stops being loaded into every AI session, so pruning it is its own job with its own risk. This pass only added pointer lines and corrected two folder paths inside it.
- **It did not cut the endpoint inventory into nine notes.** The nine endpoints in [[Contract inventory — the 9 API endpoints]] cross-reference six shared shapes, so splitting them would turn one lookup into nine hops. Only the eleven findings at the end came out, because those have a different reader and a different lifetime.
- **It did not add anything to the codebase** — no script, no CI check, no metadata block, no second hook. The vault can still be lifted out of this repository with nothing in the code depending on it, apart from the single line in `C:\dev\lux2\CLAUDE.md` that loads [[Workflow]].
- **It did not restructure the personal area.** `Personal (Auke)\` gained one companion note for Auke's own closed cards and nothing else, and it has no index note on purpose.

## Honest caveats

**The commits are not purely this reorganisation.** Other sessions were working in the same repository while the moves were made, so their in-flight edits — to the frontend code and to a handful of vault notes — rode along in `e2d644d`, `88c8f06` and `0fe3b79`. Anyone auditing those commits will see changes that belong to other work.

**One note is missing from this vault, and this pass is not the reason.** `Lay-out to do items.md` was deleted by an earlier session, before the reorganisation began; it shows up as a deletion in the same working tree, which is why it is worth saying out loud. The reorganisation deleted no note. All 119 notes that existed when the moves started still exist.

**What is not measured.** Every count and byte size on this page was measured on the working tree on 27 July 2026. Nothing has been measured about whether the new structure actually makes anyone faster to find things — that can only be checked by asking Erik after he has used it.

**The check-round found four things; all four were fixed after this note was first written.** The word-list importer (`C:\dev\lux2\tools\i18n\labels-lib.mjs`) still pointed at the sheet's old path, so an import was a silent no-op while its CI job stayed green — the path is corrected and the dry run measured green again. Two folder-prefixed links to [[phase0]] in a live worksheet resolved to nothing and were repointed. Card A-22 sat unticked among the closed cards although it is still open, and went back to the board's Do lane. And the four area indexes were missing eleven of the seventeen new notes, which are now listed. A handful of code comments elsewhere in the repo still cite old vault paths — comments only, nothing resolves them; the table above translates any of them.
