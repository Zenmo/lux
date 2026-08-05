# The variant contract — round 3

You are writing **one** of ten variants (`v1` … `v10`) for the compact lab, or
the baseline port (`0-now`). This file is the whole agreement between your two
files and the page around them. Read it once, in full, before you write a line.

The premise of this round, from the owner's brief of 5 August: **rounds 1 and 2
were too narrow.** Round 1 changed only paint, round 2 only picking. This round
frees the whole column at once — layout, corners, choosing, and above all the
period. The only HARD rules are:

1. **The four brand colours** — black, white, teal, yellow (plus their token
   tints). Everything through `var(--lux-*)` and `var(--dv-*)` tokens; never a
   hex except `currentColor` inside an SVG.
2. **The three house typefaces** — `--lux-font-display` (HolonBLOCK2CAPS, big
   titles only), `--lux-font-heading` (HOLONline2, headings),
   `--lux-font-body` (Source Sans 3, everything else).
3. **The logo somewhere on the column** — `<img src="assets/lux-logo.svg">` or
   the file inlined. Visible in both themes (the mark is teal; give it room or
   a quiet chip, never a recolour).
4. **Both themes** — legible under `data-theme="light"` and `"dark"`.
5. **440 px** — the column is `var(--lux-rail-right-w, 440px)`. Nothing may
   poke out sideways.

**Everything else that round 1 froze is explicitly free in this round** — and
the corner language most of all: uniformly rounded, ONE pointed corner, ONE
wide rounded corner (`6px 6px 6px 20px`, the Zenmo mark), a cut corner,
square — the owner reopened that choice on 5 August. Custom `border-radius`
and `clip-path` values are allowed for shape (colours stay tokens).

**Compactness is the contest.** Today's column (variant 0) measures 841 px in
this lab with the chart starting 384 px down (the shipped app runs ~910 px).
The numbers panel measures every variant against the brief: **full column
≤ 720 px, main chart top ≤ 240 px from the column top.** Beat them both, or
know exactly why not.

---

## The two files you own

```
variants/<file>.js      e.g. variants/v3.js
variants/<file>.css     e.g. variants/v3.css
```

The `<link>` and `<script>` tags already exist in `index.html`. **Do not edit
`index.html`, `lab.css`, `model.js`, `tooltip.js`, `serve.mjs`, `CONTRACT.md`,
or anyone else's variant.** Do not write anywhere outside
`C:/dev/lux2/design-lab-compact/variants/`.

Until your two files exist the lab draws an empty slot for you and keeps working.

## The JavaScript shape

```js
window.LAB_VAR['v3'] = {
  mount(root, ctx) { ... return { destroy(){} } }   // root: an empty div[data-var="v3"]
}
window.LAB_META['v3'] = {
  num: '3', name: 'Loupe',            // two words at most
  tagline: '…',                        // what it IS, one sentence, on the card
  drive: '…',                          // how to operate it, for a first-time reader
  period: '…',                         // one sentence: how the period works HERE
  cost: { clicks: 3, keys: 9 },        // your own count for the fixed errand
  why: ['…'], changed: ['…'], source: '…',
  link: { title: '…', url: 'https://…' },
}
```

- `root` is yours, entirely. **In this round the variant draws the whole
  column**: its own header, its own controls, its own result surface, its own
  words, its own banner, its own logo. The lab paints nothing inside it.
- `ctx` is the same contract as round 2: `ctx.state` (a copy), `ctx.set(patch)`
  (reconcile + notify), `ctx.on(fn)` (unsubscribe in `destroy`), `ctx.id`,
  `ctx.LAB`. **The lab no longer repaints anything for you** — on every state
  change YOU repaint whatever of your column shows state, usually by calling
  `LAB.paintResult(el, state)` on your chart container and rewriting your own
  status words.
- Return `{destroy()}`; remove every listener on `document`/`window`/`root`,
  cancel every timer, remove every node parked outside `root`. Mounting must
  not throw.

## The window — how the period works in round 3

The four period presets were always windows on one continuous model year
(winter = day 20–27, summer = day 190–197, the single day = day 46). Round 3
makes that window a first-class value:

- `ctx.set({ win: {d0: 100, d1: 130} })` — show days 100–130. The state then
  carries `win`; a window that lands on a preset (±0.75 day) BECOMES that
  preset (`period` set, `win` dropped), and `ctx.set({period: 'winter'})`
  always clears any free window. So `state.period` keeps meaning what it
  always meant, and every existing preset control keeps working unchanged.
- `LAB.paintResult`, `chartSvg`, `metrics`, `label`, `reading` are all
  window-aware through the state — a zoomed chart, its axis labels, its
  legend MWh and its hover readings all follow the window with no extra work.
- `LAB.PRESET_WINDOWS` — the four bookmark windows.
- `LAB.winOf(state)` → the effective `{d0, d1}` (preset or free).
- `LAB.windowLabel({d0,d1})` → the phrase for your own chrome
  ("from 11 April to 11 May").
- `LAB.navSvg(state, {h: 34, ticks: true})` → the overview strip: the whole
  model year small, the current window as a band, month letters underneath.
  It only draws; you wire the interaction.
- `LAB.navDayAt(svgEl, clientX)` → pointer x to day-of-year, for your brush.
- `state.chartH` — a presentation field you may set once at mount
  (`ctx.set({chartH: 260})`): the chart's viewBox height, default 150,
  clamped 120–320. The drawing and the axis hover follow it together. Pair it
  with a scoped CSS rule so the box matches:
  `[data-var="v3"] .res__svg { aspect-ratio: 400 / 260; }`.

You are not obliged to zoom. A variant may keep the four presets as buttons, a
native `<select>`, chips on a strip, snap-points on a brush — that is exactly
the design space this round explores. But whatever you do: **the four named
views stay reachable in one obvious interaction**, because the errand below
includes "winter week".

**Resolution may become an automatism** (bucket follows the window, Grafana's
rule) — but then show the active step in words ("per hour") and keep a manual
override reachable. Choices never disappear; they may move.

## Mandatory cargo — nothing falls off the truck

Information is never deleted, it is at most better opened up. Every variant
carries, somewhere, in some form:

- the three modes; a way to reach **all nine charts**; the four period views;
  the three carriers; the three resolutions (manual or auto-with-override);
- the run semantics: nothing computes by itself — a visible "compute" act
  (today: the grey banner as button; a yellow button is a fine idea — yellow
  is scarce in this house, one yellow surface per column at most);
- the key figures (a toggle or drawer is fine — reachable, not deleted);
- the legend values (MWh and %) — build your own from `LAB.metrics(state)` if
  the default layout does not fit your design;
- the current selection **in words** somewhere (the "Showing" idea — sentence,
  status line, chip row: your choice of form);
- an ⓘ affordance at the chart title (a stub popover is fine);
- the logo.

## Accessibility floor (measured or checked by hand)

- Text: nothing under **12 px** in HTML (the numbers panel measures the
  smallest text node it can find).
- Hit targets ≥ **24 px** short side. Icon contrast ≥ 3:1.
- Icon-only controls: `LAB.tip.attach(el, 'Word')` — never the native
  `title` — plus an `aria-label`. Any row/grid gets roving tabindex; every
  control is keyboard-operable (Enter/Space, arrows where a row implies them).
  Never remove the focus outline.
- Everything reachable by keyboard alone, including your period mechanism —
  a brush needs an ARIA slider layer (arrows = 1 day, PgUp/PgDn = 7,
  Home/End = year edges) or a keyboard-equivalent path (the presets).
- Hover is an enhancement, never the only path (touch exists).

## CSS scoping

**Every selector starts with `[data-var="v3"]`** (your id). Keyframes named
`v3-…`; custom properties declared on `[data-var="v3"]`, not `:root`. You MAY
restyle the shared result-surface classes (`.res__*`) — this round is allowed
to redesign the chart's frame — but only under your own prefix:
`[data-var="v3"] .res__title { … }`. Unprefixed selectors leak into the other
ten cards in the side-by-side view, and that view is how the owner compares.

Mark your main chart container `data-main-chart` so the numbers panel measures
YOUR chart top, not a mini-navigator's.

## The declared errand

`cost` is your own count for the same errand as round 2: from the default
(Energy / Profiles / Year / Electricity / Hour) reach **Storage, winter week,
heat**. Do the errand yourself in the browser and write down what it actually
took — clicks, and separately keystrokes from a cold keyboard. The numbers
panel prints these as *declared*, and a wrong number is caught by the first
reader who tries it.

## The rules that fail the task if broken

1. No network: no CDN, no external font, no remote image, no `fetch`.
2. `node --check variants/<yourfile>.js` passes.
3. No text under 12 px, no control under 24 px, focus always visible.
4. Nothing overflows 440 px sideways.
5. Tokens only for colour; `title` attribute never; both themes.
6. Mounting never throws; `destroy()` leaves no trace.

## Before you say you are done

- `node --check` — clean.
- Open `http://localhost:5182/`, pick your number, do the errand, write the
  real counts into `cost`.
- Press `T` (dark) and look again. Press `A` and check nothing of yours leaks
  into the other cards. Press `N` and read your own row: height ≤ 720, chart
  top ≤ 240, control ≥ 24 px, text ≥ 12 px, contrast ≥ 3:1, open controls
  ≤ 18, overflow 0.
- Tab through the whole column with the mouse untouched; reach everything,
  including a winter week.
- `variants/0-now.js` and `variants/0-now.css` are the baseline reference for
  the file shape — read them, then do what the baseline does not dare.
