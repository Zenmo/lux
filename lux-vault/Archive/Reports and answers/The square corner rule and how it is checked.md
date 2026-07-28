# The square corner rule and how it is checked

> **This rule is off.** On 28 July 2026 the team asked for round corners back, and the shape was undone the same night: the four radius tokens are single values again, the twelve hand-written per-corner declarations are round, and `tools/corner-audit.mjs` is deleted. Nothing in the running app carries a square top-right corner. What follows is the record of the shape while it existed — including the one real bug it caught, which is the part still worth reading.

*The shape every box on the LUX2 screens followed, the trap that silently broke it, and the audit that found the breakage. How the shape was chosen is the record in [[POC - corner shapes]].*

## The rule

Every rounded rectangle is rounded on three corners and **square on the top right**. It applies to panels, cards, pop-ups, buttons, inputs — and to the outline around the buttons of the multi-choice lists (keuzelijsten). Circles, pill shapes, legend swatches and the scrollbar thumb keep their own shapes; those are the sanctioned exceptions below.

## Where the radii live

All radii flow through four design tokens in `frontend\src\lux\lux-tokens.css` (`--lux-radius-sm/md/lg/brand`). Each of the four is a **four-value shorthand** (top-left, top-right, bottom-right, bottom-left) with the top-right value at `0`, so a box that reads a token gets the shape without knowing about it.

Tailwind's bare `rounded` class hardcodes its own 4px radius and never reads our tokens; that is closed with a `--radius` bridge / class swap, so a Tailwind-rounded box does not quietly opt out.

## The trap: a token inside a shorthand

**Because the tokens are four-value shorthands, a token used inside a `border-radius` shorthand expands to more values than CSS allows, and the browser drops the whole declaration.** The box then renders with *no* radius at all — square on all four corners.

That is not a hypothetical. `EHubCard.svelte`, the tab of the scenario save/load slots, read `border-radius: var(--lux-radius-sm) var(--lux-radius-sm) 0 0`. With the tokens now 4-value shorthands that expands to **ten** values, so the browser dropped the declaration and the tab rendered square on all four corners. Invisible to `svelte-check`, invisible to `vite build`, invisible in review — visible only on screen. Fixed by writing the numbers out (`6px 0 0 0`); measured live afterwards at `6px/0px/0px/0px`.

**So: never put a radius token inside a multi-value `border-radius`.** Either use the token alone, or write the four numbers out literally.

## Attachment is not a miss

Elements glued to a neighbour keep their joined edge square and only their free corners follow the rule, which makes their measured shape look wrong until you know why. `.tabbar`, `.tabbar__tab`, `.rt` and `.eh__slot-tab` sit on top of the surface below them, so only their top corners were ever round and the shape shows as `R 0 0 0`; `.ctrlcard` and `.portal__body-card` hang *under* a tab band and have no free top-right corner at all, so they are unchanged at `0 0 R R`. The tab look survives intact. The `.tabbar` has `padding: 3px 3px 0`, so the last tab's square corner sits 3 px inside the band and stays visible.

## The sanctioned exceptions

Marked at each site with a `corner-audit: exempt — <reason>` comment rather than in a table, so the reason sits where the CSS is read:

| Exception | Why |
|---|---|
| Circles and pills (radio dots, zoom pill, round icon buttons, toggle knobs, sliders) — matched by value, 36 of them | A square corner on a circle is damage, not style. The zoom pill is ours (`--lux-radius-full` on `.maplibregl-ctrl-group`), measured 34×66 at 999px. |
| Legend swatches: `.ovl-sw`, `.ovl-w`, `.lg-sw`, `.mlg__sw--square`, `.mlg__sw--line`, `.hm__swatch`, `.totlegend__dot`, `.dv-key::before` | 9–16 px marks. A 1–3 px notch reads as a rendering fault, and swatch shape is a meaning cue (Auke is colourblind), so it must not differ from swatch to swatch. |
| Scrollbar thumb | A browser part, not a panel. |

## How to run the corner audit

```
node tools/corner-audit.mjs
```

`tools/corner-audit.mjs` resolves every `border-radius` in `frontend/src` through the tokens and fails on the trap, on a uniform radius that is not a sanctioned exception, on a rounded top-right, on per-corner longhands and on per-corner Tailwind utilities. Green run: **113 declarations — 68 carry the square top-right, 36 circles/pills exempt by value, 9 sanctioned exceptions, 0 findings.** Proven able to fail: a throwaway file with all four fault kinds produced 4 findings and exit 1. Not wired into CI — that is a separate decision, so today it is a tool you run.
