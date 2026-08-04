# The branch and main — why the 208 conflicts are false

*Measured 2 August 2026. `origin/main` = `797ca05`, `origin/ui-remake-part2` = `c795626`. Git terms are explained where they appear.*

Our line of work (**branch** = a line of saved points running alongside another) looks catastrophically far from the team's shared line. It is not. The distance is an illusion created by how Erik folded our work in, and it is repaired by two commands.

## The finding

```
ff328df^{tree}  ==  065277a^{tree}  ==  6930c8b1e2d979c47bfbf74b977989e7849e3888
```

A **tree** is the content of every file and folder at one moment. `ff328df` is the single saved point Erik put on `main` on 29 July, titled "Add more UI". `065277a` is the tip of our earlier branch `ui-remake`, which is an ancestor of the branch we work on now. **Their trees are byte-identical.** Erik's fold-in dropped nothing; it is our own tree, verbatim.

What it did destroy is the **ancestry** — the chain that says "this point came out of that point". Erik **squashed** (flattened many saved points into one) and wrote his own message, so git can no longer see that his one point *is* our hundreds.

## Why that produces 208 false conflicts

To join two lines, git looks for the last saved point they **share** — the **merge base** — and compares both sides against it. Anything only one side changed is taken automatically. Only where both sides rewrote the same lines does it stop and ask a human. That stop is a **conflict**.

With the ancestry cut, git cannot find the real shared point and falls back to `8da4a83` ("Improve readme"), from before all of our work. From there every file we ever touched looks like a disagreement.

| Merge simulated with `git merge-tree` (which changes nothing) | Conflicts |
|---|---|
| Base git picks by itself, `8da4a83` | **208** |
| True base `ff328df`, against the pushed tip | **6** |
| True base `ff328df`, against the local tip | **0** |

Of the six, five are "Erik deleted this file, we still edited it", where the answer is simply to accept the deletion: `tools/format-targets.txt`, `-agents-stage1.txt`, `-agents-stage2.txt`, `-fullrun.txt` and `tools/reorder_members.py`. The sixth is a real one: `.github/workflows/ci.yml`, where Erik removed a job and we rewrote four `lux-vault/` paths to `lux2-vault/`, two of them inside `paths-ignore`, which is what keeps note-only uploads from waking the check machines.

## What `main` actually has that we do not

Three saved points, all Erik's.

- **`ff328df` "Add more UI"** — our own tree, flattened. Nothing to take.
- **`46c9b49` "ci: remove java style check"** — removes one check job (`fixed-point`) from `.github/workflows/ci.yml`, taking it from 314 lines to 162, and deletes `tools/format_pipeline.py` (255 lines), `tools/reorder_members.py` (598) and six `format-targets*.txt` files. **1,405 deletions over 10 files.** His stated reason: *"This was breaking my PR build. This check does not match the chosen code style."* Three of our four check jobs survive on `main`: `build`, `anchors` and `svelte-check`, plus `ui-strings.yml`.
- **`797ca05` "style: format engine code"** — **210 Java files** reformatted with Spotless 8.9.0 and the `princeOfSpace()` style, wired into `backend/merged/build.gradle.kts`. Two-space indent becomes four. +23,307 / −23,662, but ignoring whitespace only +5,004 / −5,359, so about 78% is pure re-indentation. The `anchors` check — which demands the model produce bit-for-bit identical numbers — passed on it in 7 minutes 7 seconds, which is direct evidence the reformat changed no calculation.

**Our branch has changed no file under `backend/merged` since the fold-in point.** Taking Erik's reformat therefore costs nothing; there is no content to reconcile.

## The repair

```
git cherry-pick 46c9b49 797ca05
git merge -s ours origin/main
```

**cherry-pick** takes one saved point from another line without the rest. It works exactly here because the point just before `46c9b49` has the same tree as our own ancestor, so git's three-way comparison is correct by construction.

**`merge -s ours`** takes **no content at all**. It exists only to record that `main`'s tip is now behind us, tying the cut chain back together. Skip it and the 208 come back on every future join in either direction — including the eventual pull request from this branch into `main`, which is Erik's problem, not ours.

## Two things to do first

1. The local copy is **ahead of the GitHub copy by its own saved points and behind by five**. The zero-conflict figure is for the local tree only; on the pushed tree it is six. Reconcile that first.
2. Pulling those five renames the vault folder on the laptop from `lux-vault\` to `lux2-vault\`. That already happened on the desktop. Obsidian must then be reopened at the new path.

## Ate's PR #74 and the ordering

PR #74 renames 202 files under `backend/merged/src`. It overlaps our branch on **exactly two paths** — `.gitignore` and `tools/list_targets.py` — and on none of its renames or deletions.

- **Repair the ancestry first**, and after #74 lands the next join sees a correct shared point, our Java files are identical to `main`'s, and git's rename detection carries them to the new folders by itself. Expected conflicts: about two.
- **Leave it broken**, and joining after #74 means comparing 202 renamed and 10 deleted files against a base from before any of them existed. That is the 208 again, plus a storm of "changed here, deleted there".

That is the whole cost of postponing, and it is the reason the sync belongs before Monday rather than after.

---

*Related: [[State of play — everything open on LUX2]] · [[How to Git]] · [[Repo map]] · [[Index - the code notes]]*
