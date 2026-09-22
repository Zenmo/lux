# The Calculate-year module

The one control that runs the engine, as a module of its own: top centre of the screen, directly
under the menu bar.

Issue #160 asked for it to be taken out of the results column and offered as several designs to
compare. PR #164 built all four and the lab to flip between them; **the Pill is the one that was
chosen**, and this folder is the result of `tools/calcbar-pick.mjs v2` — one design, no lab, no
`?calcbar=` parameter, no dead code. The three faces that were not chosen, the picker and the
registry are gone; PR #164 is where they are if the choice is ever reopened.

## What moved

It used to be the first row of the results column — `.rc-calc` in
[`../output/ResultsPanel.svelte`](../output/ResultsPanel.svelte), welded into that panel's slab.

**Behaviour did not change.** Four states (`rest` / `stale` / `busy` / `flash`), the same
`rc.calc.*` words for each, the same 1.6 s "done" flash after a run ends, the same `disabled` while
the engine is busy, and the same `data-testid="rc-calc"` on the button. The flash bookkeeping in
`CalculateBar.svelte` is the block that stood in `ResultsPanel`, moved across unedited. No labels
were added, changed or removed, so `tools/i18n/freeze-nl.mjs --check` and the key-parity check are
untouched by this work.

**Which screens it appears on did not change either.** `showCalcBar` in `App.svelte` spells out the
same set the button always had: the engine answers, the first read has landed, and the right rail is
showing the results column — not the trafo detail panel and not the company portal, neither of which
ever carried it. That is the point of writing the condition out rather than reusing `live`: the move
was about WHERE the control sits, and the button appears exactly when it appeared before. Widening
it to every screen is a reasonable next step and a separate decision, deliberately not taken here.

## The files

| file                  | what it is                                                                          |
| --------------------- | ----------------------------------------------------------------------------------- |
| `CalculateBar.svelte` | the module: the four states, the words, the dock that puts it under the header      |
| `types.ts`            | the contract the face implements — the six props and the callback, and nothing else |
| `CalcBarPill.svelte`  | the face: the chosen design, and the argument for it in its own header              |

The split between the module and its face survives the choice on purpose. A face is handed
`state`, `label`, `note`, `staged`, `busy`, `ariaLabel`, `onrun` and nothing more: it decides how to
_draw_ the state, never what the state means or which words describe it. That is resolved once, in
`CalculateBar.svelte`, which is what stops a redesign from quietly forking the four states or the
Dutch that names them.

## What the Pill gives up

Worth knowing, because it is a real trade and it is not visible from a screenshot at rest: the Pill
does not draw the resting sentence ("Toont het laatst doorgerekende resultaat"). It compresses the
state to the count of staged edits — the one number that decides whether you should press it — and
keeps the sentence in `title` and in an off-screen `aria-live` region, so a hover and a screen
reader both still get it. Three of the four states say the picture on screen is NOT the current
inputs, so that sentence may never be dropped outright, only moved.

## Seeing all four states

The engine has to be running — without it the app falls back to the static snapshot and there is no
button at all, exactly as before this change. Then:

- **press it** and watch `busy` → `flash` → `rest`. A run takes some tens of seconds, so there is
  plenty of time to look at `busy`, and `flash` holds for 1.6 s;
- **hold a slider mid-drag** for `stale`, where the count appears. It is genuinely brief in this app
  and that is not this module's doing: `onSliderCommit` in `App.svelte` applies a released slider to
  the engine and unstages it again, and `onScenarioPick` runs the year outright. What keeps `stale`
  on screen is a drag in progress, or a slider moved while the engine is already busy (its commit
  returns early and the edit stays staged).
