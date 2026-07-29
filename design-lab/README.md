# design-lab — the right column, ten ways

**Double-click `start.bat`.** A black window opens, your browser opens on
`http://localhost:5180/`, and you see the right-hand results column of the app
drawn eleven times: as it is today, plus ten alternatives. Close the black
window when you are done.

It needs nothing else running — no engine, no app, no internet.

## What you are looking at

The same block, the same words, the same numbers, eleven different looks. Only
the design differs, so anything you notice is a design decision and never a
different page.

- **Pick a look** with the buttons at the top: `0 Now`, then `A` to `J`.
- **`why`** on any card opens a popup: why that look was made that way, what
  actually changed, and a link to a real place in the world that does something
  similar.
- **Dark theme** (or press `T`) — every look has to work in both.
- **All eleven side by side** (or press `A`) — for comparing rather than
  browsing. Cover the headers with your hand if you want to judge blind.
- **Numbers** (or press `N`) — the half of the judgement a machine can do:
  contrast ratios, button sizes, how many different type sizes and weights each
  look uses. Green is a pass, red is a fail. Nothing in there is an opinion.
  *One honest limit: the table is measured off the page as it stands, so if you
  switch theme and read it in the same second it can catch the page mid-change
  and show a nonsense ratio near 1:1. Press `N` twice and it is right.*

## What it is not

- **It is not the app.** Nothing here is imported by the app, reaches the build,
  or ships. The whole folder sits outside `frontend/`, which is the only place
  the build, the type check and the styling scanner ever look.
- **The chart is a stand-in**, drawn by hand in this page. The real column uses
  a chart library, which this page deliberately does not load. Judge the frame
  around the chart here; judge the chart itself in the app.
- **It is meant to be deleted.** Once a look is chosen and the choice is written
  down, this folder goes. A page that is deleted cannot quietly drift out of
  date.

## What is real

The colours, spacing, corner radii, type sizes and both house fonts are read
**live** out of `frontend/src/lux/` while the page runs — they are not copied.
Change a token in the app and this page changes with it.

## The files

| File | What it is |
|---|---|
| `index.html` | the page: the mock column, the picker, the ⓘ popups, the numbers panel |
| `variants.js` | one entry per look — the text the ⓘ popup shows |
| `styles/skeleton.css` | the bones every look restyles, and the class contract |
| `styles/now.css` | look 0: the app as it is today |
| `variants/*.css` | looks A–J, one file each, each scoped to its own `data-variant` |
| `serve.mjs` | a 40-line file server, so the real fonts can load |
| `start.bat` | the double-click |

To add an eleventh look: copy any file in `variants/`, change the
`[data-variant="x"]` prefix throughout, add a `<link>` in `index.html` and an
entry in `variants.js`.

The reasoning behind this whole way of working — what other teams do, and the
round-by-round loop for using it — is the vault note
*Proposal - a try-out page for one part of the screen*.
