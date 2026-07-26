# POC - corner shapes

*Four live try-outs of the Zenmo corner language on the LUX2 interface, 26 Jul 2026 evening. Throwaway branches; nothing touches `main`. The decision is card **A-35** on [[Auke's board]].*

## Look at them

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

```bash
git worktree remove C:/dev/lux2/.claude/worktrees/poc-bottomleft
git worktree remove C:/dev/lux2/.claude/worktrees/poc-topright
git worktree remove C:/dev/lux2/.claude/worktrees/poc-tlsquare
git worktree remove C:/dev/lux2/.claude/worktrees/poc-blsquare
git branch -D poc/corner-bottomleft poc/corner-topright-square poc/corner-topleft-square poc/corner-bottomleft-square
git push origin --delete poc/corner-bottomleft poc/corner-topright-square poc/corner-topleft-square poc/corner-bottomleft-square
```

*AT ≈ 24 min agent wall-clock over the four variants (6.9 + 8.6 min first pair, 3.8 + 5.1 min second pair, pairs run in parallel) plus orchestration; HT = the look itself. Lead time: one evening.*
