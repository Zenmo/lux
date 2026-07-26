# POC - corner shapes

*Two live try-outs of the Zenmo corner language on the LUX2 interface, 26 Jul 2026 evening. Throwaway branches; nothing touches `main`. The decision is card **A-35** on [[Auke's board]].*

## Look at them

Both run on this machine, against the live engine (backend on 8080):

- **`http://localhost:5197`** — **trademark**: every rounded rectangle becomes a square box whose only rounded corner is the bottom-left, like the Zenmo/LUX logo.
- **`http://localhost:5198`** — **soft opposite**: every rounded rectangle keeps three rounded corners; only the top-right corner is square.

Both apply to panels, cards, pop-ups, buttons, inputs — and to the outline around the buttons of the multi-choice lists (keuzelijsten), which was asked for explicitly. Circles, pill shapes, tiny legend swatches and the scrollbar thumb deliberately keep their current shapes on both.

If a link refuses to connect, its preview server has stopped (reboot, or the sweep — the sweep kills dev servers but leaves these branches alone, they are unmerged). Any Claude session restarts them on the words *"start the two corner-POC previews"* (configs `poc-bottomleft` / `poc-topright` in `.claude\launch.json`).

## What was measured (26 Jul, live pages + committed trees)

| | trademark — 5197 | top-right square — 5198 |
|---|---|---|
| Branch (never merges without A-35's answer) | `poc/corner-bottomleft` | `poc/corner-topright-square` |
| Commit (both branched from `main` at `e00e4cc`) | `423ed7a` | `8fda996` |
| Files changed | 13 | 7 |
| Elements measuring the exact shape, main screen | **59** at `0 0 0 R` | **58** at `R 0 R R` |
| Choice-list group outline (computed, live) | `0 0 0 18px`; buttons `0 0 0 8px` | `6px 0 6px 6px`; buttons `4px 0 4px 4px` |
| Pill/circle shapes preserved | 21 | 21 |
| Console errors on load | 0 | 0 |
| svelte-check on the committed tree | 167 files, 0 errors, 0 warnings | 167 files, 0 errors, 0 warnings |
| Build | green, 10 s | green, 11 s |
| Still four-rounded | 1 map vendor control (MapLibre's own CSS, out of scope) | the same 1 |

No screenshots in this note: this session's browser pane cannot capture images (known machine quirk, same as the GUI-tour session). The numbers are computed straight off the live pages; the links are the real thing anyway.

## How it works (for whoever adopts a winner)

All radii flow through four design tokens in `frontend\src\lux\lux-tokens.css` (`--lux-radius-sm/md/lg/brand`); each branch redefines those as four-corner values and sweeps the literal `border-radius` sites that bypass the tokens. Both agents independently hit the same trap: Tailwind's bare `rounded` class hardcodes its own 4px radius and never reads our tokens, so 14–20 elements would silently have kept four rounded corners — each branch closes that gap its own way. Adopting a winner later means redoing this small diff on top of the then-current `main` (the token redefinition carries most of it), not merging these branches.

One judgment call to know when looking at 5197: the tab bands above the results/company cards went fully square — under "only bottom-left rounds" both their top corners are square anyway and their bottom edge is glued to the card below — so the trademark corner sits on the card hanging under the band, and band + card read as one box with one rounded corner.

## The question (mirrors card A-35)

**Which corner style should the screens use?**

- **A** — trademark: only bottom-left rounded (what 5197 shows). *(recommended on brand grounds: that corner is the Zenmo mark, and the design tokens already carried it as `--lux-radius-brand` for callouts — whether it is too hard on the eyes over a whole screen is exactly what only your look can judge)*
- **B** — soft: three corners rounded, top-right square (what 5198 shows).
- **C** — neither: today's all-rounded look stays; both branches get deleted (recipe below).
- **D** — park both until the Monday demo; decide later. Costs nothing; the branches just sit.

Answer nothing → nothing changes: `main` untouched, branches parked.

## Cleanup recipe (option C, or after a winner is re-implemented on main)

```bash
git worktree remove C:/dev/lux2/.claude/worktrees/poc-bottomleft
git worktree remove C:/dev/lux2/.claude/worktrees/poc-topright
git branch -D poc/corner-bottomleft poc/corner-topright-square
git push origin --delete poc/corner-bottomleft poc/corner-topright-square
```

*AT ≈ 16 min agent wall-clock (two Opus agents in parallel, 6.9 + 8.6 min) plus orchestration; HT = the look itself. Lead time: one evening.*
