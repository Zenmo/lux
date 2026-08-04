# POC - corner shapes

> [!success] ANSWERED — **B won, and it is on `main`.** Auke chose *top-right square, the rest rounded* in chat on 26 Jul (card **A-35**): *"make all rectangles have round corners except of the top right corner that would be truly rectangular."* Landed 27 Jul 2026 — see **[[#What landed]]** at the bottom. The four try-out branches and their preview ports are deleted; everything below is kept as the record of how the choice was made.

*The rule as it stands, the trap that breaks it and the audit that checks it: [[The square corner rule and how it is checked]].*

*Four live try-outs of the Zenmo corner language on the LUX2 interface, 26 Jul 2026 evening. Throwaway branches; nothing touches `main`. The decision is card **A-35** on [[Auke's board]].*

## Look at them

*(Historic — these servers and branches no longer exist. Kept because the numbers below are measured against them.)*

All four run on this machine, against the live engine (backend on 8080):

- **`http://localhost:5197`** — **trademark**: every rounded rectangle becomes a square box whose ONLY rounded corner is the bottom-left, like the Zenmo/LUX logo.
- **`http://localhost:5198`** — **top-right square**: three corners rounded, top-right square.
- **`http://localhost:5200`** — **top-left square**: three corners rounded, top-left square.
- **`http://localhost:5201`** — **bottom-left square**: three corners rounded, bottom-left square — the exact inverse of the trademark corner, so the brand-callout shape (big bottom-left, used by info-popovers) disappears on this one. That is the thing to look at first there.

*(Port 5199 is skipped on purpose: an unrelated program on this machine holds it.)*

All four apply to panels, cards, pop-ups, buttons, inputs — and to the outline around the buttons of the multi-choice lists (keuzelijsten), asked for explicitly. Circles, pill shapes, tiny legend swatches and the scrollbar thumb keep their current shapes everywhere (for the legend swatches that is deliberate: their shape carries meaning).

If a link refuses to connect, its preview server has stopped (reboot, or the sweep — the sweep kills dev servers but leaves the branches alone, they are unmerged). Any Claude session restarts them on the words *"start the corner-POC previews"* (configs `poc-bottomleft` / `poc-topright` / `poc-tlsquare` / `poc-blsquare` in `.claude\launch.json`).

## What was measured (26 Jul, live pages + committed trees)

| | trademark — 5197 | top-right sq — 5198 | top-left sq — 5200 | bottom-left sq — 5201 |
|---|---|---|---|---|
| Branch (`poc/…`, never merges without A-35) | `corner-bottomleft` | `corner-topright-square` | `corner-topleft-square` | `corner-bottomleft-square` |
| Commit | `423ed7a` | `8fda996` | `d5438bb` | `53b2bfd` |
| Based on | `main` `e00e4cc` | `main` `e00e4cc` | `8fda996` | `8fda996` |
| Files changed | 13 | 7 | 7 | 7 |
| Elements measuring the exact shape, main screen | **59** `0 0 0 R` | **58** `R 0 R R` | **58** `0 R R R` | **58** `R R R 0` |
| Choice-list outline (computed, live) | `0 0 0 18px` | `6px 0 6px 6px` | `0 6px 6px 6px` | `6px 6px 6px 0` |
| Pill/circle shapes preserved | 21 | 21 | 21 | 21 |
| Console errors on load | 0 | 0 | 0 | 0 |
| svelte-check on the committed tree | 167 / 0 / 0 | 167 / 0 / 0 | 167 / 0 / 0 | 167 / 0 / 0 |
| Build | green, 10 s | green, 11 s | green, 11 s | green, 11 s |
| Still four-rounded | 1 map vendor control | same 1 | same 1 | same 1 |

No screenshots in this note: this session's browser pane cannot capture images (known machine quirk). The numbers are computed straight off the live DOM; the links are the real thing anyway.

## How it works (for whoever adopts a winner)

All radii flow through four design tokens in `frontend\src\lux\lux-tokens.css` (`--lux-radius-sm/md/lg/brand`); the first two branches redefine those as four-corner values and sweep the literal `border-radius` sites that bypass the tokens. Both first agents independently hit the same trap: Tailwind's bare `rounded` class hardcodes its own 4px radius and never reads our tokens — closed with a `--radius` bridge / class swap. The top-left and bottom-left variants are pure corner swaps derived from the top-right machinery (`8fda996`), so B, C and D are apples-to-apples: same magnitudes, only the square corner moves. Adopting a winner later means redoing that small diff on top of the then-current `main` (the token redefinition carries most of it), not merging these branches.

Attachment judgment to know when comparing: elements glued to a neighbour (the tab bands above the results/company cards) keep their joined edge square and only their free corners follow the variant. Under bottom-left-square (5201) that makes the tab bands land back on stock-LUX looks — their squared corner was already square by attachment; the variant shows only on free-standing boxes there.

## The question (mirrors card A-35)

**Which corner style should the screens use?**

- **A** — trademark: only bottom-left rounded (5197). *(recommended on brand grounds: that corner is the Zenmo mark, and the design tokens already carried it as `--lux-radius-brand` for callouts — whether it is too hard on the eyes over a whole screen is exactly what only your look can judge)*
- **B** — top-right square, rest rounded (5198).
- **C** — top-left square, rest rounded (5200).
- **D** — bottom-left square, rest rounded (5201). *Worth knowing: it squares exactly the corner the logo rounds; the brand-callout accent disappears.*
- **E** — none of them: today's all-rounded look stays; all four branches get deleted (recipe below).
- **F** — park everything until the Monday demo; decide later. Costs nothing; the branches just sit.

Answer nothing → nothing changes: `main` untouched, branches parked.

## Cleanup recipe (option E, or after a winner is re-implemented on main)

*Executed 27 Jul, after B landed — see below. Two measured corrections to what this recipe assumed: the four preview servers **were already stopped** (`netstat` shows nothing listening on 5197, 5198, 5200 or 5201; 5199 is still the unrelated program named above), so no process had to be touched; and `git worktree remove` deregistered all four worktrees but left a `node_modules` folder behind in each directory — that is the only debris left for the sweep. The four now-dead `poc-*` entries in `.claude\launch.json` were removed as well, since they pointed at trees that no longer exist.*

```bash
git worktree remove C:/dev/lux2/.claude/worktrees/poc-bottomleft
git worktree remove C:/dev/lux2/.claude/worktrees/poc-topright
git worktree remove C:/dev/lux2/.claude/worktrees/poc-tlsquare
git worktree remove C:/dev/lux2/.claude/worktrees/poc-blsquare
git branch -D poc/corner-bottomleft poc/corner-topright-square poc/corner-topleft-square poc/corner-bottomleft-square
git push origin --delete poc/corner-bottomleft poc/corner-topright-square poc/corner-topleft-square poc/corner-bottomleft-square
```

*AT ≈ 24 min agent wall-clock over the four variants (6.9 + 8.6 min first pair, 3.8 + 5.1 min second pair, pairs run in parallel) plus orchestration; HT = the look itself. Lead time: one evening.*

## What landed

**B, on `main`, 27 Jul 2026.** Route: **merge, not re-implement.** The note above predicted the branches would be unmergeable after `main` moved, and that turned out to be wrong — `git merge-tree` reported a clean merge, so the winning commit `8fda996` was **cherry-picked** onto `main` (its base `e00e4cc` is an ancestor of `main`, one commit, zero conflicts across 48 intervening commits). The POC's own machinery therefore shipped verbatim; what had to be added on top was *coverage* for the UI built since the try-outs were cut, plus rewriting every `POC`/`THROWAWAY` comment into house-shape wording.

Three real gaps existed beyond the cherry-pick, all in code written after the try-outs:

1. **`EHubCard.svelte`, the tab of the scenario save/load slots — the trap fired for real.** It read `border-radius: var(--lux-radius-sm) var(--lux-radius-sm) 0 0`. With the tokens now 4-value shorthands that expands to **ten** values, so the browser dropped the declaration and the tab rendered square on all four corners. Invisible to `svelte-check`, invisible to `vite build`, invisible in review — visible only on screen. Fixed by writing the numbers out (`6px 0 0 0`); measured live afterwards at `6px/0px/0px/0px`.
2. **`NetloadHeatmap.svelte`** — the dashed "geschat" chip and the dashed "blocked" panel were still uniformly rounded; both now carry the corner.
3. **`tools/corner-audit.mjs`** (new) — resolves every `border-radius` in `frontend/src` through the tokens and fails on the trap, on a uniform radius that is not a sanctioned exception, on a rounded top-right, on per-corner longhands and on per-corner Tailwind utilities. Green run: **113 declarations — 68 carry the square top-right, 36 circles/pills exempt by value, 9 sanctioned exceptions, 0 findings.** Proven able to fail: a throwaway file with all four fault kinds produced 4 findings and exit 1. Not wired into CI — that is a separate decision, so today it is a tool you run: `node tools/corner-audit.mjs`.

**The sanctioned exceptions**, marked at each site with a `corner-audit: exempt — <reason>` comment rather than in a table, so the reason sits where the CSS is read:

| Exception | Why |
|---|---|
| Circles and pills (radio dots, zoom pill, round icon buttons, toggle knobs, sliders) — matched by value, 36 of them | A square corner on a circle is damage, not style. The zoom pill is ours (`--lux-radius-full` on `.maplibregl-ctrl-group`), measured 34×66 at 999px. |
| Legend swatches: `.ovl-sw`, `.ovl-w`, `.lg-sw`, `.mlg__sw--square`, `.mlg__sw--line`, `.hm__swatch`, `.totlegend__dot`, `.dv-key::before` | 9–16 px marks. A 1–3 px notch reads as a rendering fault, and swatch shape is a meaning cue (Auke is colourblind), so it must not differ from swatch to swatch. |
| Scrollbar thumb | A browser part, not a panel. |

**Attachment, not a miss**: `.tabbar`, `.tabbar__tab`, `.rt` and `.eh__slot-tab` sit on top of the surface below them, so only their top corners were ever round and the shape shows as `R 0 0 0`; `.ctrlcard` and `.portal__body-card` hang *under* a tab band and have no free top-right corner at all, so they are unchanged at `0 0 R R`. The tab look survives intact. The `.tabbar` has `padding: 3px 3px 0`, so the last tab's square corner sits 3 px inside the band and stays visible.

**Measured live on `http://localhost:5175`** (both themes, 0 console errors throughout):

| Screen | Carry the shape | Circles kept | Still round top-right |
|---|---|---|---|
| Main, light | 67 | 21 | **0** |
| Main, dark | 68 | 20 | **0** |
| Company portal, light | 15 | 6 | **0** |
| Company portal, dark (whole page) | 46 | 24 | **0** |
| E-hub card | 6 | 1 | **0** |

Gates, all on the committed tree: `svelte-check` **179 files, 0 errors, 0 warnings** (same as the pre-change baseline); `npm run build` green, 791 modules, 2.62 s; `tools/gate-commit.sh` **GREEN in 4 s on `bb5ab13`**; the UI-strings loop **5/5 green re-run on the pushed tree `b781c37` with 0 modified files** (1079 rows, `git diff --exit-code` clean so no mirror drift, Dutch digest `1a1b340c…` unchanged) — the CSS change moved no text, and that is now measured rather than assumed. *Note for whoever reads CI: the `ui-strings` workflow did **not** fire on this push, because the head commit of the push carried `[skip ci]`; hence the local re-run above on the exact pushed tree.*

**Referee: run [30226084864](https://github.com/Zenmo/lux2/actions/runs/30226084864) on `da16824` — GREEN, all 4 jobs.** frontend types (svelte-check) 24 s · formatter fixed point 28 s · compile + fast tests 182 s · anchors (BUSINESSPARK + WOONWIJK, bit-exact + balance) 391 s. So the four reference totals are still bit-exact on both datasets and the balance still closes with the new corner shape in the tree.
