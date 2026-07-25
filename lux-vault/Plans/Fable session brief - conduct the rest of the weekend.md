# Fable session brief — conduct the rest of the weekend

*The brief for a **Fable-led session that finishes the open work**. Fable is the conductor: it decides what gets built next and in what order, hires Opus sessions to build it, and checks that what we say matches what we measured. Written 25 Jul ~17:00 by the phase-2 Opus thread. Index: [[Plans]] · Cockpit: [[Start here]] · Auke's items: [[Auke's board]]*

---

## 0. Who does what (read this first, it is the whole point)

| Who | Does | Does **not** do |
|---|---|---|
| **Auke** | Decides. Picks between options that are put in front of him, says yes or no, checks translations and looks at screens. | Read code. Read diffs. Manage sessions. |
| **Fable** (this session) | **Conducts.** Decides what to work on next and in what order. Writes the things that need judgement — the Monday summary, plans, anything with an audience. Checks that no claim in the vault is bigger than the evidence. Hires Opus sessions and helper agents. | Type production code. Merge other people's work. |
| **Opus sessions** | **Build.** Take one clear job, write the code in an isolated copy of the repo, run the tests, merge it when the automatic checks are green, write down the numbers. | Decide scope. Decide priorities. Touch a colleague's work. |
| **Helper agents** | Extra hands a session hires for one job: read this, measure that, write that note. | Anything git-related, if they are doc agents. Anything outside their named files. |

**The one rule that costs money if forgotten**: *helper agents live inside the session that hired them and die when that session closes.* On day 1 a process restart killed six of them at once. So before closing a window, check nothing is still running inside it.

## 1. What is already finished and verified (do not redo any of this)

- **All five remake screens** — PRs [#17](https://github.com/Zenmo/lux2/pull/17) · [#25](https://github.com/Zenmo/lux2/pull/25) · [#37](https://github.com/Zenmo/lux2/pull/37) · [#38](https://github.com/Zenmo/lux2/pull/38) · [#40](https://github.com/Zenmo/lux2/pull/40).
- **The formatter run** — [PR #41](https://github.com/Zenmo/lux2/pull/41), 138 files. Verified from outside its own session: `order_check` **210 compared / 210 passed / 0 failed**, automatic checks green on `main` after the merge (3 m 16 s + 5 m 40 s), and the 15 deliberately-skipped files still untouched so Ate's PR stays clean.
- **The four deviation dossiers** — see [[Auke's board]] card **A-04**. Each ends in an `Answer:` field. All four conclude that **no engine number moves under any option**.
- **The #3/#7 design note** — [[Design note - recreating the project file (issues 3 + 7)]].
- **The Monday summary's raw material** — [[Monday debrief - input for Fable]]. Every number with its link; the framing decisions listed but deliberately not made.
- **Commit gates (A-18)** — Auke said "implement them all"; done, each proved red and green.

## 2. Where things actually stand — settled 25 Jul ~17:10, nothing is running

The phase-2 Opus thread launched nine helpers. **Six finished and merged. Three were stopped by Auke before they produced a file.** Nothing is in flight; the table below is the true state.

| Job | State | What is left |
|---|---|---|
| Four deviation dossiers | **merged** | Auke types one letter per dossier (card A-04) |
| #3/#7 design note | **merged** | nothing |
| Track C verification | **merged** | nothing |
| `svelte-check` as a third CI job — [PR #43](https://github.com/Zenmo/lux2/pull/43) | **merged** | nothing |
| Shared-code bundle 1,450,551 → 53,727 bytes — [PR #44](https://github.com/Zenmo/lux2/pull/44) | **merged** | nothing |
| `GROUP_ORDER` reversal — [PR #45](https://github.com/Zenmo/lux2/pull/45) | **merged**, proved display-only first | nothing |
| **[[Port completeness register]]** | **cancelled** — still the 16-line stub | rebuild it (§3 item 1), ~15 min with one doc agent |
| **Issue #14 coverage census** | **cancelled** — `Plans\Issue 14 coverage census.md` does not exist | rebuild it (§3 item 1), ~10 min with one doc agent |
| **A-16 bilingual — [PR #42](https://github.com/Zenmo/lux2/pull/42)** | **open, green on both Java jobs, mergeable, not merged** — its agent was stopped | see the paragraph below |

**PR #42 is the one live decision.** 238 of 238 label rows translated, all 238 Dutch strings byte-identical, NL/EN switch in the header. It was pushed **before** the `svelte-check` job existed, so CI has never type-checked it, and `main` has since moved three merges ahead — one of which ([#45](https://github.com/Zenmo/lux2/pull/45)) touches `ControlPanel.svelte`, so expect a small rebase conflict. The phase-2 thread deliberately did **not** merge it: Auke stopped that work, and merging cancelled work would be overriding him. To finish it: rebase on `origin/main`, run `npm run check` in `frontend\` (baseline 0 errors / 1 warning at `ControlPanel.svelte:21`), push, merge on green. Auke's translation check is a review step afterwards, not a merge gate.

**Left behind in the repo by the stopped work**, harmless but worth knowing: the branch `a16/bilingual` and its worktree under `.claude\worktrees\` still exist. Nothing else is stranded.

## 3. The list Fable conducts, in the order I would do it

Each line: **what it is · who owns it · what "done" looks like.**

1. **Finish the two measurement notes** ([[Port completeness register]] and the #14 coverage census) — *Fable hires one doc agent each* · done = every line carries `done` / `partial` / `missing` plus a link to the evidence, and the coverage line states a range rather than a false point estimate if the evidence only supports a range. **These two gate the Monday summary**, because the summary quotes them.
2. **Decide and finish [PR #42](https://github.com/Zenmo/lux2/pull/42)** (the bilingual interface) — *one Opus session, in an isolated copy* · done = rebased on current `main`, all three CI jobs green, merged — or an explicit decision from Auke to park it. It is the only unfinished piece of code from the weekend. The other three small jobs (#43, #44, #45) are all merged.
3. **Write the Monday summary** — *Fable writes it personally* · done = it says the four delicate things (§6 of [[Monday debrief - input for Fable]]) and claims nothing bigger than the evidence. This is judgement work; do not delegate it to a builder.
4. **Implement whatever Auke picks on A-04** — *Opus sessions* · done = the chosen option built and merged, or explicitly logged as "chosen but deferred". Two of the four choices are real code work: the thread-local random stream, and extending the validate-first guard to the slider endpoint.
5. **File the two upstream issues** on `zero_engine` (dossier iv's recommendation, if Auke picks 1B/2B) — *Fable writes the text, Auke or Fable files them* · done = two issue links in the vault. **Note: that is someone else's repository.** Filing an issue there is outward-facing, so ask Auke before posting.
6. **Hand over the two colleague-owned items** — [PR #39](https://github.com/Zenmo/lux2/pull/39) to Ate, [[Kotlin middleware - Track K research]] to Erik · done = mentioned in the Monday summary with the exact wording ready. **Never merge #39 ourselves.**
7. **A-17, the visual redesign** — *blocked on Auke*: it needs his answer on font rights, and reference screenshots of the AnyLogic remake that nobody has taken yet. Done = unblocked or explicitly parked.
8. **More controls toward issue #14** — the big optional one. 162 of the old model's 213 controls are still unported. *Opus sessions, one screen area each* · done = each batch merged with its coverage stated honestly. **This is where spare hours go if there are any**, and it is the only item on this list that can absorb unlimited time.

## 4. The rules that are not negotiable

- **Builders work in isolated copies of the repo.** Never switch the shared checkout's branch. Never `git add -A`. Never `git stash drop`.
- **Nothing merges red.** If the automatic checks fail, the branch stays a branch.
- **Bug-compatible engine behaviour** until the team rules otherwise. Ordering can be physics: enum order, creation order, and the order floating-point numbers are added up are all load-bearing.
- **Hands off colleague-owned work**: #39 is Ate's, #13 is Ate's, #1 and #2 are Erik's.
- **Auke's board is his only cockpit.** Anything he must do is a card there, plus one sentence in chat — nowhere else.
- **Colour never carries meaning alone** — Auke is colourblind. Shape or label too, in notes and in the interface.
- **Commit and merge without asking**, promptly. A hanging merge blocks other sessions.
- **Say what was measured.** "The code looks right" is not a result.

## 5. What must not be claimed

Listed in full in §9 of [[Monday debrief - input for Fable]]. The short version: the port is not finished, we do not have parity with AnyLogic (we are self-consistent, which is a different thing), the random-number problem is half-solved, and no claim may contradict a merged pull request.
