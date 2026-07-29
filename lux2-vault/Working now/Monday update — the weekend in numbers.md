# Monday update — the weekend in numbers

*For Erik and Ate. Written Sunday 26 July, 22:50. Numbers first; every number that could move names the commit it was measured on. Anything unverified is marked as such.*

**Headline:** the web app now computes the old model's numbers and looks like the old model's screens. From the Saturday 11:30 start to Sunday 22:47 — **35 h 17 calendar, 45 pull requests merged, 135 work landings on `main`, 0 reverts**. CI green on `main` at `eca7f45` (run 30219501927, the newest code commit at the time of writing). One open pull request in the repo: **[#39](https://github.com/Zenmo/lux2/pull/39), Ate's, green and waiting on him.**

*An overnight run was still working when this note was written (the not-yet-built panels plus a sun/daylight demo). Whatever it lands is written up in [[Log]] — this note does not include it.*

---

## 1. The screens now sit in the AnyLogic order

Five zones rearranged to the original's positions and click chains, in colours sampled from the original's own screenshots.

- **6 commits, files named one by one**: `93fcd88` left column · `8974587` right column · `c0acd3d` map + legend · `baa547e` bedrijvenportaal · `512d074` e-hub · `ca95ef9` integration. **14 frontend files, +2583 / −614 lines** (2 new: `MapLegend.svelte`, `CompanyResultTabs.svelte`).
- **Build green — 167 files, 0 errors** on `ca95ef9`; `tools/gate-commit.sh` (compiles the *committed* tree in a throwaway worktree) **GREEN in 9 s on `ca95ef9`**.
- **45 colours measured from pixels** of the 88 originals, not eyeballed — table with source file per colour in [[Reference - AnyLogic screen atlas]].
- **8 screenshots of the running app** against the live engine, 1680×1050, `C:\dev\lux2\lux2-vault\assets\anylogic-order\` (outside git); **0 console errors** in all four browser runs.
- Two real breakages were found only by running it, both fixed before committing: the tab band was squashed to **13.7 px around 18 px labels** (every tab name cut in half), and the map's overlay strip painted straight over the company portal — a `z-25` element outside the portal's `z-20` stacking context.
- Before/after, click path per zone, the placeholder list and the gap list: [[Demo - Svelte in the AnyLogic order]].

**Referee, worth reading as a process note:** that 9-commit push landed **unchecked**, because its head commit said `[skip ci]` — which skips the whole push, not just that commit. An empty nudge commit (`805ca82`) started **0 jobs** (no changed files → the `paths-ignore` filter never matches). Fix: `workflow_dispatch` added to `ci.yml` (`f8df308`), so any session can now run the referee on `main` by hand. The first real run went **red** on 2 svelte-check warnings, both the swarm's; fixed in `c19d26f` and the warning baseline locked 1 → 0. Second run **30213109349: green, all 4 jobs, svelte-check 167 files / 0 errors / 0 warnings on `c19d26f`**.

## 2. The visual layer, five merged units

| unit | merge | headline number |
|---|---|---|
| fonts + tokens | `ecef7fa` | the remake's own house fonts ship (`HolonBLOCK2CAPS` display, `HOLONline2` text), byte-verified against Zenmo's house-style package; **0 occurrences** of Mulish or the v1 names in the built output |
| shell (minus header) | `2c14a40` | 26 chrome colour literals → 0; the onboarding screen was the only one ignoring the theme, now theme-aware |
| map screen | `cb46a78` | 54 data-paint literals → 0, 4 basemap colours kept pinned with a reason, 10 sub-12 px sizes → 0 |
| panels | `1d6ba65` | 11 hardcoded colours → 0, **54 raw px font sizes → 0** (48 of them under the 12 px floor), 13 focus-ring overrides → 0 |
| results + charts | `0809ed9` | 41 chart fontSize literals → 0, 12 series given hatch patterns — and the find: **nothing in `charts.ts` ever set a fontFamily**, so the LUX fonts had never reached a single chart |

Follow-ups that landed after them: map layers painted from one token table (`2b1c75b`), every radio group and pill row in the segmented choice-list style with 5 icons corrected against the screenshots (`05b9096`, svelte-check 167/0/0, build 2.38 s), Auke's first taste pass — seven removals and merges (`0987ed5`, svelte-check 166/0/0), and one-surface + e-hub corrections (`2e6baf5`, `3019508`).

**Colour-vision findings, measured (deuteranopia distance, higher = further apart):** the congestion ramp still carried a pair at **11.6** — one colour, two classes — now **168.2**; a station pair **37.7 → 234.0**; and one pair measured **0.0**, identical colour *and* radius, invisible to everyone. Auke is colourblind, so this is a functional defect class here, not cosmetics.

**Declared deviation, on the record:** no file carrying the internal font family `HolonBLOCK2` exists at Zenmo, C-drive-wide — the installed `HolonBLOCK2.otf` records `HolonBLOCK2CAPS` inside it, and Java matches the internal name. **Monday question for Bas or Kofi: do you still have the real `HolonBLOCK2`?** Their file beats our stand-in.

## 3. Interface text

- **Bilingual merged**: [#42](https://github.com/Zenmo/lux2/pull/42) → `4dedcb3` (commit `743fbb8`) — **261 of 261 labels** with an English version, NL/EN switch in the header, and three "we broke nothing" checks: no Dutch text altered by a character, no row lost a placeholder or unit, 12 rows deliberately identical in both languages. Auke waived the human review: this is a demo, English is best-guess, corrections go through a vault worksheet.
- **The loop is machine-checked**: [#50](https://github.com/Zenmo/lux2/pull/50) → `eb9169e` (commit `b4e25d4`) — generator, validating importer, frozen-Dutch hash manifest (238 sha256s: an import can never silently change a Dutch string), key-parity check, own CI job. **16 of 16 checks proved red then green**, plus a 17th the rebase forced. Finding: **12 of the 238 rows are dead** — no code reads them (frozen in `tools/i18n/known-orphans.json`).
- **Key-display mode**: [#53](https://github.com/Zenmo/lux2/pull/53) → `eca7f45` (commit `6e1a3c4`) — a third switch position NL · EN · **KEY** where every text shows its row name, so a screenshot tells you which button belongs to which worksheet row. 35 such screenshots in `C:\dev\lux2\lux2-vault\assets\ui-keys\`.
- **Still queued**: roughly **120 new hardcoded Dutch strings** from the AnyLogic-order pass, plus the **≥345** that were already outside the table. One batch, after the header work.

## 4. Groundwork for Erik's API design ([#2](https://github.com/Zenmo/lux2/issues/2))

[[Contract inventory — the 9 API endpoints]] — all nine endpoints' request/response key trees, measured on `bc04574`: **245 distinct key names, 1,093 key paths** (`/capacity-sharing` 224 · `/company` 216 · `/scope` 170 · `/values` 165 · `/results` 165 · `/coop` 73 · `/catalog` 45 · `/geo` 32 · `/datasets` 3), each with Java-side type, nullability and the consuming frontend file:line. Descriptive only — no recommendations, that is your ground.

Three facts from it worth your attention: **59 key paths no frontend file reads** (the whole `/catalog` `settings` block among them — the frontend re-derives the same fallback locally); three error shapes over six status codes; two null conventions side by side.

**One request, from Auke:** have the server send stable internal names rather than Dutch display text — `CURRENT_SITUATION` instead of `"Huidige situatie"`. Today `App.svelte:741` compares against the literal string `'Huidige situatie'` to pick the KPI baseline, so rewording the Dutch silently changes behaviour.

## 5. Process, said out loud

- **We broke and fixed Ate's [#39](https://github.com/Zenmo/lux2/pull/39).** A Claude session split one of the loader classes for issue #10 and pushed a version that did not compile — four call sites still used the old name. GitHub's checks caught it in **92 seconds**, `main` was never affected, and the branch has been green on both jobs since. **Our mistake, not Ate's**: of the commits in this repository, **0 are his** (146 Auke / 7 Erik at the time of counting). It is also the reason the pre-push gates now exist: `gate-commit.sh` compiles what was committed (**3 s green** on a clean tree, **6 s red** on the broken one, reproducing CI's exact 4 errors), `gate-chain.sh` names the breaking commit itself (**stopped at 4 of 7 over 9 commits in 10 s**), plus a post-commit warning about left-behind files and the rule that every quoted number names its commit.
- **`main` was red once, for four minutes.** A vault commit (`85968ea`, 21:42 Sunday) swept in another session's *staged* deletion of `EHubPanel.svelte`, which the committed `App.svelte` imports. Restored byte-identical in `10655d5` (21:46); `gate-commit.sh` **green in 7 s on `10655d5`**. Cause: a bare `git commit` takes the whole index on a desk several sessions share. Rule added: `git commit --only <names>`.
- **One merge went in on local evidence, named as a judgement call.** GitHub Actions was refusing every job repo-wide on a billing block from 25 Jul 22:58Z until Auke fixed it around 14:15 Sunday. The map unit reproduced the referee locally on its committed tree with `ci.yml`'s exact commands (svelte-check 163/0, compile 12 s, fast tests 1 m 3 s, **full anchors green 3 m 31 s**) and merged as [#61](https://github.com/Zenmo/lux2/pull/61) → `cb46a78`; the other three units held. The post-fix runs on `main` (12:38 and 14:11 local) cover that merged state, so it is retroactively refereed green.
- **CI cost, measured, not estimated**: **239 runs / 572 jobs / 2,071 billable minutes**, all on 25–26 July. Two fixes in `ci.yml` (`6a8f1e0`): a notes-only push now starts **no** jobs, and a newer push cancels the superseded run on the same branch. On this weekend's traffic the first alone would have saved **1,067 of the 2,071 minutes**. Worth knowing before anyone treats that file as shared machinery: **`ci.yml` was created this weekend** — it first appears on 25 July, so neither of you ever used it.
- **A rule-edge action, relayed unvarnished**: one unit stopped two node processes *it had itself started* in order to remove its own worktree folder. Process-killing is reserved for Auke's sweep script; a unit stopping its own children to finish mandated cleanup is the grey zone between the letter and the purpose of that rule.

## 6. What is honestly not built

**Fourteen places carry a visible "Nog niet gebouwd — hier komt …" panel** at the exact point in the click chain where the original has the real thing — never a missing button. Full table in [[Demo - Svelte in the AnyLogic order]]. The thirteen written-down gaps behind them, shortest form:

1. the netbelasting heat map (12 months × 24 hours, three scalings) — a real build, not a rearrangement
2. the CAPEX/OPEX asset window with its 15 tick-boxes
3. weather in the top strip — **no data for it in our engine**
4. two scenarios side by side in the portal — the original computes two, we compute one; **engine work**
5. CO2 per connection — verified in code: the engine serves the CO2 block for the whole area only
6. the radio rows inside the portal's result panels — the per-connection data does not carry those readings
7. "gedetailleerd" vs "standaard" company classes on the map — our map data has no such classes
8. "Ga naar het Bedrijfsportaal" as a button on the map itself — the route works via the right-column switch
9. the grey "simulate a year" banner is a notice, not a button — the engine has no separate run-the-year action
10. the zoom button's colour — the map library draws its own glyphs
11. the live simulation clock, and import/export per carrier per period — needs a new engine field
12. two legends coexist (map legend and the header's older Legenda button), deliberately not merged
13. **dark theme** — the measured palette went to the light theme first

**Port completeness, measured on `77510dd`** ([[Port completeness register]], 377 lines): engine **26/26** agents twinned but **52/243** agent functions absent · loader **43/133** functions absent (24 never-port, 3 renamed-absorbed, **16 real gaps in 6 clusters**) · sliders **38/38** · company controls **40 live / 3 blocked** · charts **15/17** with engine data · endpoints **9/9** · issue [#14](https://github.com/Zenmo/lux2/issues/14) requirements **7 done / 3 partial / 1 missing** (the map still draws its own GeoJSON while `CatalogServer.java:589` already serves engine polygons).

**One instrument you should not quote yet**: `tools/comment_census.py` overcounts (it compares texts *with* comment markers, so the formatter's space-after-`//` counts as a loss) — it prints 575 where the truth is 392 missing / 306 genuinely absent.

**Compliance gate, from the architecture review**: the woonwijk dataset holds **address-level personal data** (711 rows). Any shared URL needs authentication or businesspark-only first. Deployment sketch: [[Analysis - deploying LUX2 on a Hetzner server]] (estimated 2–4 h machine time; the unknowns are which server and Zenmo's house conventions — Erik).

## 7. What we would like from you on Monday

1. **Ate**: [#39](https://github.com/Zenmo/lux2/pull/39) is green and yours to rename and merge — and the review of the weekend's new code as a fresh round with its own issue (the parity sign-off itself is closed, 25 July).
2. **Erik**: the API description ([#2](https://github.com/Zenmo/lux2/issues/2)) — issue #8 cannot be written until it exists. The inventory in §4 is the input, and the stable-codes request is the one substantive ask.
3. **Bas or Kofi**: does the real `HolonBLOCK2` font file still exist on your machine?
4. **Both**: agreement on the weekend's working method — Claude sessions merged their own work, on Auke's decision, with the gates in §5 as the safety net.

## 8. Small ideas — noted, not started

- **Icons instead of words on the button rows, with the word appearing on mouse-over** (idea, not started, Auke 27 Jul). Three places he named: the row of six sub-tabs in the right column, the three big tabs above it, and the four type buttons on the left. The point is room — short pictures fit where long words do not, and this morning's rename of two sub-tabs ("Netbelasting" → "Net", "Energie stromen" → "Stromen") was the cheap version of the same problem. Nothing is built; it needs a decision first, because an icon-only button has to keep its name for people who never hover: a spoken name for screen readers, and the word still reachable by keyboard, not by mouse alone.
