# The variant contract

Every design in `variants/` obeys this. It is short on purpose: the point of the study is that the
four variants disagree, so the rules cover only the things that must be true of all of them for the
comparison to mean anything.

## The two files you own

```
variants/<file>.js      e.g. variants/v3-lade.js
variants/<file>.css     e.g. variants/v3-lade.css
```

Plus one row in `variants/index.mjs` (id, file, port, name, tagline). Nothing else in the lab is
yours to edit. `lab/`, `lab.css`, `serve.mjs`, `hub.html`, `variant.html` and every other variant are
shared property.

## The JavaScript shape

```js
window.LAB_VAR['v3'] = {
  mount(root) { …build…; return { paint() { …rebuild… } } },
}
window.LAB_META['v3'] = {
  num: '3', name: 'Lade',
  tagline: '…',        // what it IS, one sentence
  drive: '…',          // how to operate it, for a first-time reader
  why: ['…'],          // the design arguments — the part worth keeping
  carries: ['…'],      // what it takes with it from the original
}
```

`root` is an empty `div[data-var="v3"]`, and it is yours entirely: the shell paints nothing inside
it. `paint()` is called after every state change and on resize; rebuilding the whole subtree is fine
and is what all four do.

## Hard rules

1. **No state of your own.** Read `lab/state.js`'s `S`, write through its functions. The hub shows
   two variants side by side and they must be driving the same model, or "which is nicer" is not a
   question anyone can answer.
2. **No string of the DESIGN outside `lab/i18n.js`.** Both columns, NL and EN. A word the table does
   not have is a row you add, not a literal you inline.
   *One stated exception:* `LAB_META` — `tagline`, `drive`, `why[]`, `carries[]` — is the design
   record, written as Dutch prose in the variant file and shown in the lab's own notes drawer. It
   describes the design to the team; it is not part of the design, and it does not translate. The
   language switch therefore does not change it, on purpose. Everything the *portal* says does.
3. **Colour is tokens only** — `var(--lux-*)` and `var(--dv-*)`. No hex anywhere except
   `currentColor` inside SVG. Both `data-theme="light"` and `"dark"` must be legible; if a surface
   flips between themes (the petrol band does), declare a local `--ink` rather than guessing.
4. **Colour is never the only carrier.** Every state must change at least two things — fill *and*
   weight, or fill *and* a word, or fill *and* a shape. Auke is colourblind; this is a standing rule
   of the codebase, not a nicety.
5. **CSS is scoped.** Every selector starts with `[data-var="v3"]`. You MAY restyle the shared `.w-*`
   atoms, but only under your own scope. An unprefixed rule leaks into the hub's side-by-side view,
   which is the view the study is judged in.
6. **Everything the original had, somewhere.** `INVENTORY.md` is the checklist. A variant may present
   the 43 controls in any order, in any container, at any depth — but not one may be missing, and a
   blocked one is rendered disabled WITH its reason, never hidden.
7. **Nothing computes by itself.** A visible compute act, and results that say when they are older
   than the settings above them.
8. **Accessibility floor.** Text ≥ 12 px, hit targets ≥ 24 px (or WCAG 2.2's spacing exception, and
   then say so in `NUMBERS.md`), focus outline never removed, everything reachable by keyboard
   alone, icon-only controls carry an `aria-label` and a real tooltip — never the native `title`.
9. **No network.** No CDN, no remote font, no remote image, no `fetch`. `node --check` passes on your
   JS. The lab must run from a folder on a stick.
10. **Nothing overflows sideways.** `document.documentElement.scrollWidth` may not exceed
    `clientWidth` at 1280 px, 1024 px and 768 px wide. Wide content scrolls inside its own box.

## Free — and this is where the variants are supposed to fight

Layout. Whether the portal takes the window, floats over the map, docks beside it, or is a matrix.
How many charts you can see at once and how you add one. Whether the settings are stacked, tabbed,
collapsed or ranked. Corner language, density, what is one click deep and what is three. Which of the
43 controls get prominence — as long as none of them disappears.

## Before you say a variant is done

- `node --check variants/<file>.js`
- open its port, drive it, then press the theme switch and look again
- switch the language to EN and back; Dutch compounds are the longer of the two and they must fit
- tab through the whole design with the mouse untouched, and reach every chart and every control
- open the hub and check nothing of yours leaked into the other three
- run the measurement snippet in `NUMBERS.md` and put your numbers in that file
