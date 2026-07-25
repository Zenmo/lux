# Track F — loader split (issue #10), open PR for Ate

*Session log. Branch `trackf/loader-split-for-ate`, isolated worktree. **This PR is never self-merged** — it is the one deliberate exception in the marathon plan (v4 §Track F): #10 is Ate-authored, loader-splitting is naming and naming is Ate's turf per #9, and Ate announced his own work inside `loader\` (#4 comment).*

## Numbers

| | |
|---|---|
| Classes extracted | **7** |
| Functions/fields moved | **78** |
| `HeadlessLoader.java` | **3721 → 876 lines** (−2845, −76 %) |
| New files | 7, total 3189 lines (incl. package/import header + class javadoc each) |
| Commits | 7, one per extracted class |
| Gates green | **7/7** — `backend\gradlew.bat :merged:test` 12/12 PASSED, 0 failures, 0 errors, measured **at each commit's own tree** |
| Re-gated after rebase on main (14 commits ahead) | **20/20 PASSED**, 0 failures, 0 errors — main had gained 8 catalog tests; no loader-package change on main, so the byte-proof against `b028bc0` still holds |
| Pure-move proof | **139/139 members byte-identical** to their text at `b028bc0`, every commit |
| Anchors | bit-exact throughout: BP `47786.55129723124` / `37983.879497671085`, WW `16923.768896245` / `4797.0246915259695` |

## Where each block went

| New class | Members | AnyLogic-era source of the name |
|---|---|---|
| `SetAVGCData` | 16 | `f_setAVGC_data` (`_alp\Agents\AVGC_data\Code\Functions.java`); canvas group "Overwrite specific database values:" |
| `CreateChargingStations` | 5 | `f_createChargingStations`; canvas group "Create Actor functions" |
| `CreateCompanies` | 2 | `f_createCompanies` / `f_createGenericCompanies`; canvas group "Create Companies" |
| `CreateSurveyCompanies` | 23 | `f_createSurveyCompanies_Zorm` / `f_iEASurveyCompanies`; canvas group "Create GIS objects" for the building helpers |
| `HeatingSurveyCompany` | 16 | `f_heatingSurveyCompany` |
| `CreateHouses` | 7 | `f_createHouses`; canvas group "Create Houses" |
| `AddHeatAssets` | 9 | `f_addHeatAssetsToHouses` / `f_addHeatAsset`; canvas group "Add EA functions" |

Canvas group labels come from `C:\dev\lux-refactor\zero_Interface-Loader-main\zero_Interface-Loader-main\_alp\Agents\Zero_Loader\Levels\Level.level.xml`; function names from the sibling `Code\Functions.xml`. The seams follow the banner comments the file already carried (`// ---------- houses (f_createHouses)` and friends) — the split boundary is literally the banner line, so nothing was regrouped by taste.

## How "pure move" was proven

Not by reading the diff. A script re-derives every member's text from the baseline commit and compares byte for byte:

1. Extraction is mechanical (`split.py`): the region is cut verbatim; the only edit is a qualifier (`loader.`, `HeadlessLoader.`, `<collaborator>.`) in front of identifiers that now live in another object. String literals and comments are masked out during that rewrite, so **comments move byte-identical with their code**.
2. `proof.py` reads `HeadlessLoader.java` from `b028bc0` via `git show`, strips those inserted qualifiers again (in code positions only) plus the documented `private ` widenings, and requires **exact string equality** per member. 139/139 on every commit — 78 moved, 61 left behind.

That is stronger than a `javap` compare would have been: bytecode for an instance method necessarily gains an `aload_0; getfield loader`, so a bytecode diff could only ever be argued about, while byte-identical source after removing exactly the qualifiers that were inserted is a reversible transformation.

## What changed beyond position

Nothing but visibility. 39 members went `private` → package-private (same package `energy.lux.loader`), each listed in its commit message. No renames, no signature changes, no reordering, no reformatting.

Two deliberate non-moves, both stated in the PR:

- `HeadlessLoader.f_createGISObjectTokens` stays put: it is `public static` and `energy.lux.server.CatalogServer:306` calls it as `HeadlessLoader.f_createGISObjectTokens`. Moving it would mean editing a file outside this package.
- **Nothing was created that resembles the Lombok input-data records folder Ate announced in his #4 comment.** `loader\` has no new subdirectory; all 7 classes are flat files next to `HeadlessLoader.java`.

## One mistake, caught and corrected before hand-over

The first pass through commits 4–7 was **wrong in git, right on disk**: a `git add` in commit 4/7 missed `CreateCompanies.java`, whose three call sites had to move to `loader.surveyCompanies.*`. Every gate had been run against the working tree, which held the fix — so the gate was green but it was not measuring the commit. As recorded, commits 4, 5, 6 and 7 would not have compiled.

Found by a `git status` at hand-over time (one modified file that should not have been there). Corrected properly rather than papered over with a fixup commit: commit 4/7 amended to include the file, commits 5–7 cherry-picked on top, and then **the full gate re-run at each of the four rebuilt commits separately** — 12/12 PASSED, 0 failures, 0 errors, four times, anchors bit-exact. Only then was the branch force-pushed.

The lesson is the surgical-add rule biting: `git add path/name` per file is right, but it needs a `git status` check before the commit, not after the push.

The LIVE-board session independently caught the same red at 15:30 ("PR 39 fails compileJava with 4 cannot-find-symbol in CreateCompanies") — so the gate chain works: nothing red reached `main`, and the flag arrived while the fix was already in progress.

## For other tracks

`energy.lux.loader` is **released** by Track F. The package now holds 8 files where it held 1 big one: `HeadlessLoader.java` (876 lines) plus the 7 thematic classes. Anything queued against the loader package — notably Track C's formatter full run, which deliberately held back the 3 loader files — should be re-pointed at the new file list, and should wait for Ate's merge of PR #39 so it does not conflict with a PR nobody may rebase but him.

## Delivery

**[PR #39](https://github.com/Zenmo/lux2/pull/39)** — "#10: Loader split into thematic classes — for Ate to review, rename and merge". State: **OPEN**, mergeable, not a draft (so Ate can merge with one click when he is happy). Branch `trackf/loader-split-for-ate`, 8 commits (7 code + this log).

**Not merged, and not to be merged by any Claude session** — it is Ate's to review, rename and merge. The PR body says so in its first line.
