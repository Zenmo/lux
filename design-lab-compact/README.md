# design-lab-compact — the whole column, ten new ways (round 3)

**Double-click `start.bat`.** A black window opens, your browser opens on
`http://localhost:5182/`, and you see the right-hand results column of the app
drawn eleven times: as it is today, plus ten alternatives that were designed
free — free layout, free corners, free choosing, and a rethought period.

It needs nothing else running — no engine, no app, no internet.

## Why a round 3

Round 1 (`design-lab`, port 5180) changed only the paint. Round 2
(`design-lab-choosing`, 5181) changed only the picking. The owner's brief of
5 August reopened everything at once, with only four hard rules — the four
brand colours, the three house typefaces, the logo on the page, both themes —
plus one contest: **compactness**. Today's column measures 841 px in this lab
(about 910 px in the shipped app) and its chart starts 384 px down; the brief
wants the column under 720 px with the chart top within 240 px, because the
chart is what the column is *for*.

And one reframing: the four period buttons (Year, Summer week, Winter week,
Day) were never really choices you make in advance — they are four windows on
one model year. This lab's model makes that literal: a variant can zoom, brush
and slide across the year, and the old presets are simply four bookmarks
(winter is day 20–27, summer is day 190–197). See `CONTRACT.md`.

## What you are looking at

- **Pick a variant** with the buttons at the top: `0 Now`, then `1` to `10`.
- **`why`** on any card opens a popup: what the variant bets on, how its
  period works, what changed, and one real place in the world doing something
  similar.
- **Dark theme** (or press `T`) — every variant has to work in both.
- **All eleven side by side** (or press `A`) — the tableau, for comparing
  rather than browsing.
- **Numbers** (or press `N`) — the half of the judgement a machine can do,
  measured off the live page: the column's full height, how far down its main
  chart starts, the smallest control and the smallest text, icon contrast,
  how many controls stand open, sideways overflow. Only the two errand rows
  (clicks/keys) are the author's own count, and they say so.

## What it is not

- **It is not the app.** Nothing here is imported by the app, reaches the
  build, or ships. The whole folder sits outside `frontend/`.
- **The chart is a stand-in**, drawn by hand in `model.js` — deterministic,
  and since round 3 windowable to any slice of the model year.
- **It is meant to be deleted.** Once a direction is chosen and written down,
  this folder goes.

## What is real

The colours, spacing, corner radii, type sizes and both house fonts are read
**live** out of `frontend/src/lux/` while the page runs — they are not copies.
Change a token in the app and this page changes with it.

## The files

| File | What it is |
|---|---|
| `index.html` | the page: the picker, the why popups, the numbers panel |
| `CONTRACT.md` | the whole agreement a variant is built against |
| `model.js` | data, icons, chart, metrics — round 2's model plus the window |
| `tooltip.js` | the fast tooltip (focus instant, hover tunable) |
| `lab.css` | the lab chrome and the default result surface |
| `assets/lux-logo.svg` | the mark every variant must place somewhere |
| `variants/0-now.*` | the column as it is today — the baseline every height is measured against |
| `variants/v1.css … v10.js` | the ten, one thesis each, two files each |
| `serve.mjs`, `start.bat` | a 40-line file server on port 5182, and the double-click |
