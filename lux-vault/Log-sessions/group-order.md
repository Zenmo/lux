# Session log — `GROUP_ORDER` reversal (25 Jul)

Spawned from the finding in [[g3]] line 99. Branch `fix/group-order-reversal`, worktree `C:\dev\lux2\.claude\worktrees\group-order`, [PR #45](https://github.com/Zenmo/lux2/pull/45) — **merged**, squash `0f142ac`, branch and worktree gone.

## Verdict: display-only. Safe to flip, and flipped.

The task's first job was to decide whether `GROUP_ORDER` is the kind of order that can move a number (the 1.296 MWh agent-creation-order precedent). It is not.

**The evidence that settles it:**

1. `GROUP_ORDER` is declared at `backend\merged\src\main\java\energy\lux\catalog\SliderCatalog.java:70` and **read in exactly one place**: `SliderCatalog.toMap` line 501, which builds the `GET /catalog` JSON. A full-repo grep (`GROUP_ORDER`, and the group ids `el_collective` / `el_companies` / `el_households`) finds **no other reader anywhere** — not in the backend, not in the frontend, not in tests.
2. `applyValues` (line 524) and `applyScenario` (line 542) — the two paths that actually touch the engine — iterate the **`sliders` list in insertion order** and look each id up by name (`values.get(d.id())`). The group order never reaches an effect, an accumulation, an array index or an `.ordinal()`.
3. The frontend consumes the order generically: `ControlPanel.svelte:36` turns `groups` into pages, `App.svelte:760` walks tabs→groups→sliders to seed `sliderValues`. That seeded object's **key order** changes; the server ignores incoming map order, so no value moves. (Visible side effect: the `s=` parameter in the URL hash serialises its keys in a different sequence. Same values, different text.)
4. No test, golden or anchor reads the catalog document. `toMap` is called from one line, `CatalogServer.java:138`.

## Full consumer list of `GROUP_ORDER`

| Consumer | What it does with the order | Kind |
|---|---|---|
| `SliderCatalog.toMap:501` | emits the group sequence inside each tab of `GET /catalog` | display |
| → `CatalogServer.java:138` | serves that document | display |
| → `ControlPanel.svelte:36` | `pages = current.groups` — group *n* is page *n* | display |
| → `App.svelte:760` | key insertion order of the `sliderValues` object (and hence of the `s=` hash param) | cosmetic, not read back as order |

Nothing else. `applyValues`, `applyScenario`, `ParityHarness`, `RunWoonwijkScenarios`, `BusinessparkScenario` all go through the `sliders` list, never through `GROUP_ORDER`.

## The target order, verified against the source

`C:\dev\lux-refactor\zero_Interface-Loader-main\zero_Interface-Loader-main\_alp\Agents\tabElectricity\Code\Functions.java`, `f_initializeElectricityPages` (`ALCODESTART::1777985169528`, r. 691-720):

```java
c_loadedPageGroups = new ArrayList<>();
if (hasHouses)    { c_loadedPageGroups.add(gr_electricitySliders_households); }
if (hasCompanies) { c_loadedPageGroups.add(gr_electricitySliders_companies); }
c_loadedPageGroups.add(gr_electricitySliders_collective);
```

Households first when the project has houses, companies next when it has companies, collective **unconditionally last**. Exactly the new order — and `toMap`'s existing "skip empty groups" rule already reproduces the two `if`s, so the presence-gating comes for free.

**One correction to the g3 note.** It reads "both the old UI and the remake add them households → companies → collective". The **remake** does, verbatim. The **old UI** does not have that construct at all: `C:\dev\anylogic festival model\zero_Interface-Loader\_alp\Agents\tabElectricity\` has one flat page per project variant (`gr_electricitySliders_default` / `_businesspark` / `_residential`), no households/companies/collective split. Its on-screen top-to-bottom slider order does put the household/company sliders above the collective ones in both variants (residential: `sl_householdPVResidentialArea_pct` … then `sl_largeScalePV_ha_Residential`, `sl_largeScaleWind_MW_Residential`; businesspark: company demand + rooftop PV, then large-scale PV/wind and the collective battery), so it points the same way — but it is a different construct and cannot be the deciding source. The remake is. **Sources win over the note, and here they agree on the outcome while disagreeing on the reasoning.**

## The change

Two files, 11 insertions / 3 deletions.

- `backend\merged\src\main\java\energy\lux\catalog\SliderCatalog.java` — the three electricity `GroupDef`s reversed, plus an 8-line comment recording the source line, the old order, and the "read only in `toMap`" argument so the next reader does not have to re-derive it.
- `frontend\src\lib\components\ControlPanel.svelte` — **line 3 only**, a comment that named the groups in the old order. Deliberately a same-line-count edit so the accepted baseline warning stays at line 21.

No label text involved: the group labels come from the backend catalog, so `frontend\src\lib\i18n\labels.ts` is untouched.

## Proof that no number moved

Same running server, both datasets, before and after rebuilding with the change:

| | bytes | md5 before | md5 after | |
|---|---|---|---|---|
| `GET /results?dataset=businesspark` | 1 011 494 | `83dffce53a25ee092a87b63672c9accd` | same | **identical** |
| `GET /results?dataset=woonwijk` | 1 098 896 | `d57cd80851c876c2c58a9f1c4379b3fc` | same | **identical** |

`GET /catalog`, structural diff: same 9 (BP) / 28 (WW) slider ids; every id keeps the same tab, the same group and a byte-identical payload; `settings`, `infoTexts`, `scenario`, `scenarios` unchanged; tab order unchanged (`electricity, warmte, mobility` — reversing three groups of the same tab cannot move the tab, which appears in first-seen order). The **only** difference in the entire document is the group sequence inside the electricity tab.

## Ran the app and looked at it

vite 5175 (from the worktree) against the engine on 8080:

| dataset | before | after |
|---|---|---|
| Woonwijk | Pagina 1/3 → Collectief | **1/3 → Huizen · 2/3 → Bedrijven · 3/3 → Collectief** |
| Bedrijventerrein | Pagina 1/2 → Collectief | **1/2 → Bedrijven · 2/2 → Collectief** |

Read out of the live DOM (`#subj-panel` title + the "Pagina i/n" indicator) while clicking the next-page arrow. The Warmte and Mobiliteit tabs were already households-first and are unchanged, so all three tabs now agree.

## Colour-blind check

**Nothing to break.** Groups carry no colour anywhere in the UI. A group renders as a `Panel` with a text `<h3 class="lux-panel-title">` title (`Panel.svelte`), and the only other group affordance is the text indicator "Pagina i/n" between two arrow buttons. There is no swatch, dot, or colour-keyed legend tied to group identity, so no marker/label pairing exists that reordering could disturb.

## Gate — measured on `2a0a06a`

- Backend local: **BUILD SUCCESSFUL in 3 m 20 s**, **24 tests / 0 failures / 0 skipped**, both anchors bit-exact (`BusinessparkAnchorTest` 12,9 s, `WoonwijkAnchorTest` 42,8 s).
- `tools\gate-commit.sh` on the **committed** tree: **GREEN in 12 s**.
- Frontend: `svelte-check` 161 files, **0 errors, 1 warning** — the accepted baseline `state_referenced_locally` at `ControlPanel.svelte:21`, still at line 21. `npm run build` exit 0, built in **1,95 s**.
- CI on the pushed head: **compile + fast tests 3 m 9 s pass**, **anchors 5 m 29 s pass**. `wait-for-ci.sh 45` → GREEN on `2a0a06a` after 201 s. No `svelte-check` CI job existed on this run (that branch had not merged yet).

## Housekeeping

`npm install` in the worktree produced an untracked `package-lock.json`; **not committed** (the root `package.json` belongs to another agent this session). Removed with the worktree.
