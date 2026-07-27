# Watching the work — a director's guide

*Written 25 July 2026, during the marathon, in answer to: "is the board the only way to see what's happening, and how do you measure progress?" Short answer: no — there are six independent windows, and three of them do not depend on me at all. This note explains what each one shows, how fresh it is, and — the part that matters — **what it cannot tell you**.*

## The six windows

| # | Window | Where you open it | How fresh | What it proves | What it cannot tell you |
|---|---|---|---|---|---|
| 1 | **[[Marathon progress board - the 25-26 July run]]** — my curated summary | Obsidian, `Plans\` | as fresh as my last refresh (**every ~20 min** from now on) | the interpretation: what each session is doing and why it matters | nothing independently — it is *my* account of the work. Everything in it is traceable to windows 2–4, which is the point |
| 2 | **The commit ledger** — every unit of work, timestamped, in order | `https://github.com/Zenmo/lux2/commits/main` (or `git log --oneline` locally) | instant, permanent | that work exists, when, by which session, in what order. **This cannot be spun** — a commit either is there or is not | whether the work is *good*. A commit is a fact, not a verdict |
| 3 | **The pull-request queue** — each unit arrives as a proposal written for a human | `https://github.com/Zenmo/lux2/pulls` | instant | the *reasoning* per unit: what changed, which numbers were measured, which deviations were declared. This is where a session has to justify itself in prose | whether the prose is honest — that is what window 4 is for |
| 4 | **The referee** — the automatic checks, run by GitHub, not by me | `https://github.com/Zenmo/lux2/actions` | instant, per push | green or red, per unit, with timing. **The one window no session can flatter**: it recomputes both demo neighbourhoods and compares four headline totals to the last digit | *why* something is red, and whether a green check was checking the right thing |
| 5 | **The session diaries** — each worker session's own raw log | Obsidian, `Log-sessions\` | when that session writes | what a session actually tried, including the dead ends it abandoned | a comparable view across sessions; they are diaries, not reports |
| 6 | **The running app** — the actual thing | `localhost:5175` (frontend) with `localhost:8080` (engine) behind it | live | whether it *works and feels right* — the only window that can answer that | whether the numbers behind the screen are correct; a screen can look perfect and lie |

**One trap, learned the hard way (25 Jul, 13:22).** GitHub's list pages are paginated by URL. Click "Older" once and the address gains a `?before=<commit-sha>` (or `?page=`) parameter, which **pins that tab to a slice of history forever** — refreshing re-fetches the same slice, so the newest entry just keeps getting older and the work looks stopped. It cost half an hour of "why has nothing been pushed?" before the URL was read. Bookmark the bare addresses, with no query string:

- `https://github.com/Zenmo/lux2/commits/main` — the ledger
- `https://github.com/Zenmo/lux2/pulls` — the queue (an **empty** list is good news: nothing waiting)
- `https://github.com/Zenmo/lux2/actions` — the referee

**On authorship**: every commit reads "AukeHoekstra authored" or "AukeHoekstra and claude committed", because the sessions commit under Auke's git identity with Claude as co-author. The `Verified` badge is the signature on the machine's commits — neither is a claim about who typed what. What the AI's hand actually did is visible in the PR diffs, and in Track C's case deliberately isolated into its own commit.

**The over-the-shoulder view.** There is a seventh, less structured one: you can open any worker session in Claude Code and read its live transcript — literally watch it think, run a command, get a number, decide. It is the most direct and the least summarised; useful when you distrust something specific, exhausting as a habit.

## Why the work happens in this order

The code has three layers, and they fail differently:

1. **The engine** (Java, ported from AnyLogic) — the physics. If this moves, every number downstream is wrong and nobody notices for weeks. Changes here are *irreversible in trust*: once you cannot say your model reproduces the old one, you cannot get that claim back cheaply.
2. **The middle** (the catalog + the JSON endpoints) — the layer that hands numbers to the screen. This is where a screen can be given the wrong number with perfect confidence (today's self-sufficiency bug: the screen said 1,19 %, the engine said 30,40 % — the engine was right all along).
3. **The screens** (Svelte) — what people see. Cheap to change, safe to get wrong, and the only layer with an audience.

So the day was ordered by irreversibility, not by visibility: **first build the alarm** (finished 12:08), **then check nobody moved the engine under us** (12:35 — the modelers were 16 commits ahead; one of those we genuinely need, one is a flagged hazard), **then write down what the new screens must do**, and only then build screens and the middle layer in parallel. Every later step is guarded by the earlier one. That is why the first hour produced nothing you can look at, and why the hours after it can be fast.

## How progress is measured

**The honest metrics** (all countable, all with a denominator):

- **Merged units per hour.** Today: **5 merges between 12:08 and 12:35** — the first at GO+38 min against a predicted GO+40. A merged unit means: written, gated, reviewed by prose, green in the cloud, on `main`.
- **Bit-exactness against the old model.** Four headline totals, checked in 55 seconds on every code merge, to the last decimal (e.g. `47786.55129723124`). Not "close" — identical. **And the alarm was itself sabotaged on purpose to prove it rings**: one last-digit change → red; a one-in-a-hundred-million energy imbalance → red.
- **Coverage with the denominator shown.** 51 of 213 controls ported before this weekend · 29 of 38 sliders · 13 of 16 chart types wired · 39 of 39 labels in the new screen going through the word list. The denominator is what makes it a measurement instead of a claim.
- **Escape rate of the checks.** The specs were written by one session and checked by another: the checkers found **14 counting errors**. That number is a *feature* — it tells you the check is doing work. A verification step that never finds anything is not a verification step.
- **Wall-clock split**: **AT** (machine build time) · **HT** (your hands) · **lead time** (calendar, driven by meetings and waiting). Today so far: ~1 h AT across 4 parallel sessions, ~0 h HT. Never quoted as "this would take a team X months" — that comparison is unmeasurable and always flattering.

**The vanity metrics, and why they are excluded**: lines of code (putting the modelers' comments back adds thousands of lines and zero behaviour), number of files touched (a rename touches hundreds), commit count (I can commit every sentence), "tests written" without a red-proof (a test that has never failed proves nothing).

**The leading indicators of trouble** — what I watch so you don't have to: a PR open with no CI result for more than ~10 min · red on `main` (rule: revert immediately, discuss later — reverts so far: 0) · a session silent for over 45 min · any unit passing 2× its estimate (rule: descope and log it, not push through) · two sessions touching the same files (prevented by an ownership map that makes each package exclusive to one track).

## What none of this can measure

- **Taste.** Whether the screen feels like the model the modelers know. Only you can say that — which is why your look is *post-merge* and produces fix tickets rather than blocking anything.
- **Acceptance by Erik and Ate.** Whether the naming, the structure and the middle-layer design are theirs to recognise. That is why their ground is prepared as proposals and open PRs, never self-merged.
- **Whether the right thing is being built at all.** The checks prove the code does what the spec says; they cannot prove the spec was worth writing. That question lives in [[Strategy - LUX v2]] and in Monday's conversation.

**The one failure mode to keep in mind about AI work**: it is not sloppiness, it is *confident plausible wrongness* — a clean, well-argued, entirely wrong claim. Nearly everything in the process above exists for that single reason: independent checkers, sabotage-proofed alarms, denominators, and "the number, or it didn't happen".

*Refresh rhythm of window 1 and its measured cost: see the last section of [[Marathon progress board - the 25-26 July run]].*
