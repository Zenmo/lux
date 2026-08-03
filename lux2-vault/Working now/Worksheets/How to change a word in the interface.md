# How to change a word in the interface

**There is one sheet now: [[Worksheet - UI terms NL-EN]].** Find your row on it and type over the English cell — that is the whole procedure.

*Changed on 3 August 2026 (A-41's neighbour A-48, Auke's option A).* Until that day there were two sheets, and the split was a trap: the one that carried the **Screen** column — which screen a row appears on — was a reading sheet the import tool could not read, and the one you had to type in did not say where a row lived. Auke asked to keep the screen column and drop the other sheet; it turned out the sheet he wanted dropped was the one the tool and CI open by name. So the column moved instead. The worksheet is now five columns wide, `| # | Key | Screen | Nederlands | English |`, and `Translations — all NL-EN pairs (best guess)` no longer exists (it is in the git history if you ever want it back).

*The editing sheet for every user-visible text in the lux2 interface: type over a cell, and a Claude session carries it into production. The note itself changes nothing — deliberately.*

**The table at the bottom is machine-generated** by `tools/i18n/generate-i18n-docs.mjs` (everything above the table is prose it never touches). Type over its cells freely — that is what the sheet is for — but the rows, their order and their section headers come from the code table, and the next regeneration restores them. Since A-19-B the loop is checked by machine, not by care: see *How a change becomes production* below.

## How to use it

1. **Type over any cell you want changed.** No marking needed — the ingest step diffs your sheet against the stamped original, so only cells you touched move. (English edits land directly; Dutch edits are guarded — see the freeze rule below.)
2. Anything that is not a plain cell edit (a consistency wish — "use *offtake* everywhere", a doubt, a question) goes under **Notes to the ingest session** at the bottom.
3. Tell a session: **"ingest the term sheet"**.

That session copies your English into `frontend/src/lib/i18n/labels.ts` at the same key, regenerates the two
mirrors, and commits. Nothing else changes — the Dutch column is frozen and machine-checked, so an English
edit can never move a Dutch word by accident.

## How a change becomes production

The master is the code table `frontend/src/lib/i18n/labels.ts` — this sheet is its editing surface, and `frontend/src/lib/i18n/TRANSLATIONS.md` is its in-repo mirror for the team. An Obsidian edit reaches the running app only through this workflow, performed by a session on "ingest the term sheet":

1. **Read the sheet and check every edit**: `node tools/i18n/import-worksheet.mjs` — a dry run that lists which English cells you changed and refuses the whole import if any row fails a check (placeholders, `␣` edge spaces, line breaks, ellipsis, double spaces, invisible non-breaking spaces, edited Dutch). All-or-nothing on purpose: a half-applied sheet is worse than none.
2. **Apply** it with the same command plus `--write`.
3. **Build and look**: `npm run check` + `npm run build` green, then the switched UI inspected on the affected screens.
4. **Regenerate** the mirrors: `node tools/i18n/generate-i18n-docs.mjs` rewrites `TRANSLATIONS.md` and the table below from the code table, so the three copies cannot drift. Give the stamp above a fresh commit by hand.
5. **Commit** as its own unit (numbers first: *n* rows changed, checks green).

Nothing here is on trust any more: CI regenerates the mirrors on every push and goes red on the smallest drift, checks the Dutch column against a list of fingerprints (`tools/i18n/nl-freeze.json`), and checks that every text the code asks for exists and every row in the table is actually used somewhere.

**The freeze rule — Dutch edits are never applied silently.** In sections marked *remake*, the Dutch is verbatim AnyLogic source text; changing it would silently break the parity claim. A Dutch edit there becomes a question-card on [[Auke's board]], not a change — and now it is the importer that refuses it, not a session's memory. Dutch in sections marked *lux2* (wording this frontend invented) may be changed, but it takes a deliberate second step (`node tools/i18n/freeze-nl.mjs --write`) in its own commit.

## Reading the table

- **Key** is the row name in the string table. Put the language switch in the header on **key** and the running
  app shows these names instead of words — so you can point at a button and read its key straight off the screen.
- **`␣`** marks a leading or trailing SPACE the string really has — those rows are glued to a value at runtime (`Pagina ␣` + `3/7`), so the space must survive any edit.
- `{n}`, `{id}`, `{start}` … are placeholders the code fills in; they must stay present in both columns.
- **` ⏎ `** is a line break inside the text.
- Units (kW, kWh, MWh, kWp), engine function names (`f_setMapOverlay`) and endpoints (`/results`) stay untranslated on purpose.
- **12 rows have English = Dutch on purpose** (already-English words, acronyms, punctuation) — the list with reasons is in [PR #42](https://github.com/Zenmo/lux2/pull/42).
- **Tonight** marks a row written by this sweep; blank means it came from PR #42 on 26 July.

## Which button is this row?

Three instruments, weakest to strongest:

- **The key names the screen and the widget**: `ehub.nfato.cancel` is the Cancel button on the energy-hub capacity-sharing modal; `results.chart.balans` is the Balans chart button in the results header. The **section headers** group the rows per screen, in the order you meet them in the app.
- **The same text on two widgets is two rows, never one**: *Nog niet beschikbaar* appears three times (`filter.panel.blockedHeader`, `company.blockedHeading`, `ehub.blocked.header`) — so you can give the filter panel a different English than the company screen, and editing one never touches the others.

## Notes to the ingest session

*(free text — anything that is not a plain cell edit)*

—
