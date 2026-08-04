# Zenmo development conventions

Zenmo's written rules for how software is built here, and what they change for LUX2. They are the subject of issue [#67](https://github.com/Zenmo/lux2/issues/67), which Erik keeps open to track compliance and to collect additions.

**Source**: the Nextcloud collective *Development*, which needs a login this machine does not have. Auke exported it as a zip on 2 August 2026 and the six pages sit verbatim in `How we work\Zenmo conventions\`. Download link for a fresh copy is in the collective itself: `https://nextcloud.zenmo.com/apps/files/files/5484?dir=/Collectieven`.

The exported folder has both a `Readme.md` and a `Common.md` under *Code style* saying almost the same thing. `Common.md` is the fuller of the two — it also allows loop counters and generic type letters — and is the one followed here. That difference is raised in [#67](https://github.com/Zenmo/lux2/issues/67#issuecomment-5157023784).

## What the rules say

| Page | The rule |
|---|---|
| [[Zenmo — code review]] | **Four eyes.** No code reaches the `main` branch without a second person's approval. Exempt: repositories for one project or one client, and changes that are mostly content. |
| [[Zenmo — pull requests]] | One coherent change per request; different kinds of change (feature, refactor, style, bugfix) go in separate ones. **Soft limit 1000 lines.** The author finds reviewers, needs at least one approval, and folds the work in themselves, rebasing for a straight history. Flattening is optional but recommended. |
| [[Zenmo — commit format]] | Conventional Commits: `<type>(<scope>): <description>`, **title soft-capped at 50 characters**, free-form body with no line limit. Points on a branch that will be flattened at fold-in are exempt; the flattened result is not. |
| [[Zenmo — code style, common]] | Lines at most **120 characters**, indentation not counted. No abbreviations in class, method or variable names unless the short form is the commoner word. No single-letter names. English comments, close to the code they describe, explaining background rather than what the name already says. |
| [[Zenmo — code style, Java]] | The default format of **Prince of Space**. |
| [[Zenmo — code style, frontend]] | **200 lines** per component, 150 if Tailwind is used. Customised buttons, SVGs, form elements beyond the simplest, and panels each become their own component. **Avoid Tailwind.** |

The naming rule has an exhaustive exemption list worth knowing, because it decides how much renaming work there is: one-line lambda parameters, loop counters, generic type letters, an `I` prefix on interfaces, and exactly two domain abbreviations — **`gc` = gridconnection** and **`gn` = gridnode**, for variables with a limited scope only. `HTTP`, `JSON`, `ESDL`, `CAPEX`, `OPEX`, `kWh` and `kW` are named as good abbreviations.

## What this changes for LUX2

**Adopted already:**

- The commit format wins over the older house rule of numbers-first titles. [[Workflow]] carries the new wording; the numbers move from the title into the body, where they stay auditable.
- Prince of Space is on `main`. Erik ran it over 210 Java files in `797ca05` and wired Spotless 8.9.0 into `backend/merged/build.gradle.kts`.

**Smaller than it first looked:**

The renaming job. A raw count found about 641 places with single-letter names in the frontend, but the exemptions take out most of them: loop counters, one-line lambda parameters, and the two domain abbreviations. `gc` alone was 33 sites and `capex` another 14, and both are explicitly allowed.

**New work nobody had measured:**

"Avoid Tailwind". The frontend still carries roughly **1,145 Tailwind utility-class uses**, with Tailwind active in `frontend/src/app.css` and `frontend/vite.config.js`. Auke introduced Svelte and Tailwind and has asked Erik to set out the reasoning before it stands as policy — not because he opposes it, but because a change of that size deserves an exchange first. That request is [comment 5157023784](https://github.com/Zenmo/lux2/issues/67#issuecomment-5157023784) on #67 and is unanswered.

**Open against our own agreement:**

Four eyes applies to what reaches `main`, not to what a session commits on its own branch. The part of [[Workflow]] it touches is the standing mandate that a session folds its own work into `main`; 45 pull requests went in that way over the weekend of 25–26 July. Whether LUX2 falls under the "one project or one client" exemption is undecided, and [[Workflow]] has not been changed pending that.

## Measured against the rules today

| Rule | Where LUX2 stands |
|---|---|
| 200 lines per component | 39 `.svelte` files, 13,030 lines, **15 over the cap**, 7,824 lines of excess. Four are over 1,500. |
| Standalone components | 67 inline `<svg>` blocks totalling 137 lines; 92 `<button>` elements |
| English comments | **620 Dutch comment lines in 29 frontend files**, 80 in 6 backend files |
| Comments near the code | 48 frontend files and 60 backend files carry a top block of 8 lines or more |
| 1000-line pull requests | the branch stands at 458 files and about 68,000 lines against `main` |
| 120-character lines | not measured |

---

*Related: [[State of play — everything open on LUX2]] · [[Workflow]] · [[How we build software here]] · [[Index - how we work]]*
