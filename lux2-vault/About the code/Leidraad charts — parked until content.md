# Leidraad charts — parked until content

**What happened (27 Jul 2026, Auke's instruction in chat):** the two chart-menu buttons **"Leidraad"** and **"Leidraad bedrijven"** (English: "Guide" / "Guide companies") are removed from the results screen, and every reference to them with it. Auke's words: *"We will add them later when we have content for them. Make a note so we don't forget them."* This is that note.

## Why they were removed

They were the only two chart rows without engine data — the original AnyLogic source (`ChartGespreksLeidraad`) was never ported and its content never established, so since the G5-F1 unit they rendered as visibly *blocked* cards. Two permanently dead buttons in the menu cost more than they said; they come back when there is something to show.

## What was removed, exactly (so it can be rebuilt without archaeology)

- `frontend/src/lib/results.ts` — the two `CHARTS` rows with ids `gespreksleidraad` and `gespreksleidraadBedrijven` (chart types `GESPREKSLEIDRAAD` and `GESPREKSLEIDRAAD_BEDRIJVEN`, source `ChartGespreksLeidraad`, both `available: false`), plus their two entries at the end of `CHART_SELECTION.energy`.
- `frontend/src/lib/i18n/labels.ts` — six rows. Their reviewed wording, kept here so nobody reinvents it:

| key | NL | EN |
| --- | --- | --- |
| `results.chart.gespreksleidraad` | Leidraad | Guide |
| `results.chart.gespreksleidraadBedrijven` | Leidraad bedrijven | Guide companies |
| `results.chartTitle.gespreksleidraad` | Gespreksleidraad | Conversation guide |
| `results.chartTitle.gespreksleidraadBedrijven` | Gespreksleidraad — bedrijven | Conversation guide — companies |
| `results.chartNote.gespreksleidraad` | (the "bron niet geport, inhoud niet vastgesteld, dus zichtbaar geblokkeerd" explanation) | (its English twin) |
| `results.chartNote.gespreksleidraadBedrijven` | (the companies variant of the same explanation) | (its English twin) |

The full removed note texts survive in git history and in the pre-27-Jul revisions of `frontend/src/lib/i18n/TRANSLATIONS.md` (rows 17, 243, 667, 668, 684, 685 of the 26 Jul sheet).

## To bring them back

1. Establish the content: what a *gespreksleidraad* (conversation guide) screen should actually show — that is a content decision with the team, not a port; the AnyLogic remake's `ChartGespreksLeidraad` is the reference to read first.
2. Re-add the two rows to `CHARTS` and `CHART_SELECTION.energy` in `results.ts`, with `available: true` and a real chart type.
3. Re-add the six label rows (wording above), regenerate the sheet (`node tools/i18n/generate-i18n-docs.mjs`), re-freeze the Dutch column (`node tools/i18n/freeze-nl.mjs --write`).

A row on the [[Task board]] (To do) points here, so this does not depend on anyone remembering the note exists.
