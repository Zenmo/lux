# The mechanism contract

You are writing **one** of ten mechanisms (`k` … `t`) for the choosing lab. This
file is the whole agreement between your two files and the page around them.
Read it once, in full, before you write a line: everything the lab gives you and
everything it forbids is here.

The premise being tested: **the way you pick changes, and words become icons.**
Round 1 drew this column ten different looks and left the picking identical; the
owner rejected that. So a new look is not a mechanism. A new *way of getting to a
selection* is.

---

## The two files you own

```
mechanisms/<letter>-<name>.js     e.g. mechanisms/k-palette.js
mechanisms/<letter>-<name>.css    e.g. mechanisms/k-palette.css
```

The `<link>` and `<script>` tags already exist in `index.html`. **Do not edit
`index.html`, `lab.css`, `model.js`, `tooltip.js`, `serve.mjs`, `CONTRACT.md`, or
anyone else's mechanism.** Do not write anywhere outside
`C:/dev/lux2/design-lab-choosing/mechanisms/`.

Until your two files exist the lab draws an empty slot for you and keeps working.

---

## The JavaScript shape

```js
window.LAB_MECH['k'] = {
  mount(root, ctx) { ... return { destroy(){} } }   // root: an empty div[data-mech="k"]
}
// ctx.state -> read the current selection   ctx.set({chart:'storage'}) -> update + re-render
// ctx.on(fn) -> called after every state change
window.LAB_META['k'] = { letter, name, tagline, drive, cost:{clicks,keys}, why:[], changed:[], source, link:{title,url} }
```

### `mount(root, ctx)`

- `root` is an **empty** `div[data-mech="k"]` inside `.chooser`. It is yours.
  Fill it however you like; the lab never touches its innards.
- Return an object with `destroy()`. The lab calls it on every re-render (theme
  switch, view switch, numbers on/off). `destroy()` must remove every listener
  you put on `document`, `window` or `root`, cancel every timer, and remove
  every node you appended outside `root` (a popover on `document.body`, say).
  A leak here shows up as ghost behaviour in *another* mechanism.
- Mounting must not throw. If it does, the lab catches it and prints the message
  in your slot instead of your mechanism — which is a public failure.

### `ctx`

| Member | What it does |
|---|---|
| `ctx.state` | getter, returns a **copy** of this card's selection: `{mode, chart, period, carrier, resolution}`. Read it as often as you like; writing to the copy does nothing. |
| `ctx.set(patch)` | merge a patch, reconcile it, repaint the shared result surface and the sentence, then notify every `on` listener. |
| `ctx.on(fn)` | subscribe. `fn(state)` runs after **every** change, including your own `set`. Returns an unsubscribe function — call it in `destroy()`. |
| `ctx.id` | your letter. |
| `ctx.LAB` | the same object as `window.LAB`. |

**Each card owns its own state.** Playing with K does not move T. Do not read or
write `window` state of your own; everything goes through `ctx`.

**Mode and chart always agree.** `LAB.reconcile` enforces it: `set({chart:'x'})`
moves the mode to that chart's mode, and `set({mode:'money'})` moves the chart to
the first chart of that mode. Your mechanism can ignore modes entirely if it
wants to — the state stays valid either way.

### `LAB_META['k']`

| Field | Type | Notes |
|---|---|---|
| `letter` | `'K'` | shown in the picker and on the card |
| `name` | `'Palette'` | two words at most |
| `tagline` | one sentence | what it *is*, on the card under the name |
| `drive` | one sentence | **how to operate it**, in words, shown as the "Drive" strip above your chooser. This is the reader's only instruction; write it for someone who has never seen the page. |
| `cost` | `{clicks, keys}` | your own count for one fixed errand — see below |
| `why` | `string[]` | 2–4 paragraphs in the popup: what this mechanism bets on, and what it costs |
| `changed` | `string[]` | what is different from the baseline, concretely |
| `source` | string | where the idea comes from |
| `link` | `{title, url}` | one real place in the world that does something like it |

**The errand `cost` measures, for every mechanism, is the same:** from the
default (`Energy / Profiles / Year / Electricity / Hour`) reach **Storage,
winter week, heat**. Count the clicks, and separately the keystrokes from a cold
keyboard (Tab, arrows, typing, Enter — all of it). Do the errand yourself in the
browser and write down what it actually took. The numbers panel prints these as
*declared*, not measured, and the footer says so; a wrong number here is caught
by the first reader who tries it.

---

## The rules that fail the task if broken

1. **Icons, not words, on every control that picks something.** No visible text
   label on a control that selects a mode, a chart, or a parameter value. Words
   are allowed in: the fast tooltip, a breadcrumb or status line, headings, the
   shared result panel, and the lab chrome. (Mechanism `0`, the baseline, is
   words-only on purpose — it is the control group, not an example.)
2. **The fast tooltip is mandatory on every icon control:**
   `LAB.tip.attach(el, 'Profiles')`. Never the native `title` attribute — beating
   its delay is the point of the whole round. The one place `title` is allowed on
   the page is the `C` compare strip, which is not yours.
3. **Keyboard reachable.** Every control is focusable and operable from the
   keyboard (Enter/Space at minimum, arrows where a row or grid implies them),
   and carries an `aria-label` with the real word. Use roving `tabindex` for
   rows/grids so Tab does not walk through twenty-one stops. Never remove the
   focus outline.
4. **Both themes.** Legible under `data-theme="light"` and `"dark"`. Use the
   app's tokens (`var(--lux-…)`) only — no hard-coded hex, ever, except
   `currentColor` inside an SVG icon.
5. **440 px.** The column is `var(--lux-rail-right-w, 440px)`. Nothing may
   overflow it sideways: no horizontal scrollbar, no element wider than its box.
   A popover may be *taller* than the card and may overlay it, but not spill left
   or right off the column.
6. **No network, at build time or run time.** No CDN, no external font, no remote
   image, no `fetch`. Everything inline or in your two files.
7. **`node --check mechanisms/<yourfile>.js` must pass.** Run it and fix until
   clean.
8. **Do not restyle the shared surface.** `.res__*`, `.lab-*` and `.chooser` are
   not yours. If your CSS touches them the comparison stops being about choosing
   and turns back into a beauty contest.

---

## CSS scoping

**Every selector in your stylesheet starts with `[data-mech="k"]`.** No
exceptions, including `@keyframes` (name them `k-…` so two mechanisms cannot
collide) and CSS custom properties (declare them on `[data-mech="k"]`, not on
`:root`).

```css
[data-mech="k"] { ... }
[data-mech="k"] .k__grid { ... }
@keyframes k-pop { ... }
```

A selector without the prefix leaks into the other ten cards in the `A` (all
eleven side by side) view, and that view is how the owner compares.

---

## What `window.LAB` gives you

| Member | What it is |
|---|---|
| `LAB.MODES` | `[{id,label,icon}]` — `energy`, `money`, `green` |
| `LAB.CHARTS` | `[{id,label,icon,mode,blurb}]` — the nine, each tagged with a mode |
| `LAB.PARAMS` | `[{id,label,icon,options:[{id,label,icon}]}]` — `period`, `carrier`, `resolution` |
| `LAB.DEFAULT` | the starting selection |
| `LAB.icon(name, size)` | inline `<svg>` string, 24×24 viewBox, `currentColor`, default 20 px |
| `LAB.ICON_NAMES` | every icon name there is |
| `LAB.chartsOf(modeId)` | the charts under one mode |
| `LAB.chart(id)`, `LAB.mode(id)`, `LAB.param(id)`, `LAB.option(paramId, optId)` | lookups |
| `LAB.label(state)` | the plain-English sentence (the lab already prints it under your chooser) |
| `LAB.esc(s)` | HTML-escape, for when you build markup as a string |
| `LAB.num(v, dec)` | the page's one number format — English: `3,287` and `12.4`. Use it for any number you print, or your card disagrees with the panel under it |
| `LAB.tip` | `attach(el, text)`, `detach(el)`, `hide()`, `setDelay(ms)`, `getDelay()` |

`LAB.paintResult(el, state)`, `LAB.resultHtml(state)` and `LAB.chartSvg(state)`
exist, but **the lab already draws the result under your chooser** — do not draw
it a second time. The lab calls `paintResult`, which writes the markup *and*
wires the chart's axis mouse-over (guide line, a dot per series, a floating box
with the reading and every value at that x — the same behaviour as the app's
`trigger: 'axis'`). `resultHtml` still returns the plain string, without the
hover.

Repaint as often as you like: a reading that is open when your `ctx.set()` lands
is carried over to the redrawn chart, at the same index, clamped to the new
series length. That is what makes "change one thing and watch the same moment"
possible from the keyboard.

The icon names, if you need one directly:
`bolt euro leaf` · `profiles totals grid flows storage balance devices
simultaneity duration` · `cal-year sun snow sun-arc` · `bolt-circle flame merge`
· `clock-quarter clock-hour clock-full` · `search close back chevron
chevron-right play grid4 keyboard dial info check`

Prefer `LAB.icon(chart.icon)` over naming an icon by hand: then a renamed icon
cannot break your file.

---

## A minimal, complete example

```js
(function () {
  'use strict';
  const LAB = window.LAB;

  window.LAB_MECH['k'] = {
    mount: function (root, ctx) {
      root.innerHTML = '<div class="k__row" role="tablist" aria-label="Chart"></div>';
      const row = root.firstChild;

      LAB.CHARTS.forEach(function (c, i) {
        const b = document.createElement('button');
        b.type = 'button';
        b.className = 'k__btn';
        b.setAttribute('role', 'tab');
        b.setAttribute('aria-label', c.label);      // the real word, for the keyboard
        b.dataset.chart = c.id;
        b.tabIndex = -1;
        b.innerHTML = LAB.icon(c.icon, 20);         // icon only, no text node
        LAB.tip.attach(b, c.label);                 // never `title`
        row.appendChild(b);
      });

      function onClick(e) {
        const b = e.target.closest('button[data-chart]');
        if (b) ctx.set({ chart: b.dataset.chart });
      }
      function paint(state) {
        [].forEach.call(row.children, function (b) {
          const on = b.dataset.chart === state.chart;
          b.classList.toggle('is-on', on);
          b.setAttribute('aria-selected', String(on));
          b.tabIndex = on ? 0 : -1;                 // roving tabindex: one Tab stop
        });
      }

      root.addEventListener('click', onClick);
      const off = ctx.on(paint);
      paint(ctx.state);

      return {
        destroy: function () {
          root.removeEventListener('click', onClick);
          off();
          root.innerHTML = '';
        },
      };
    },
  };

  window.LAB_META['k'] = {
    letter: 'K', name: 'Palette', tagline: 'One flat row, no second row.',
    drive: 'Click an icon; hover it first if you want the word.',
    cost: { clicks: 3, keys: 9 },
    why: ['…'], changed: ['…'], source: '…',
    link: { title: '…', url: 'https://…' },
  };
})();
```

`mechanisms/now.js` and `mechanisms/now.css` are the working reference for the
file shape — read them, then do something the baseline does not.

---

## Before you say you are done

- `node --check mechanisms/<yourfile>.js` — clean.
- Open `http://localhost:5181/`, pick your letter, and do the errand: **Storage,
  winter week, heat**. Write the real counts into `cost`.
- Press `T` (dark) and look again. Press `A` and check nothing of yours has
  leaked into the other ten. Press `N` and read your own row: smallest control
  ≥ 24 px, icon contrast ≥ 3:1, height ≤ 240 px, controls at rest ≤ 12.
- Tab through your mechanism with the mouse untouched, and reach every control.
- Resize the window narrow: nothing sticks out sideways past 440 px.
