# Task board

*What still needs doing, what's in progress, what waits on Auke, what's done. Move a card and I process it at the start of the next turn.*

## To do

- **Decide what `:shared` is for** — it is still the generated Kotlin-Multiplatform template (`Greeting.kt`), while the root `package.json` already wires its JS output into the frontend workspace. Either fill it with the real shared dataclasses or drop the bridge. *Feeds into the marathon plan (issues #1, #8).*
- **`Run containerized` in the README says `(todo)`** — issue #6 ("Easy way to run the program") covers this; belongs to the week plan, not to us alone.
- **Two UI/engine discrepancies observed 25 Jul** (see [[Log]]): Zelfvoorziening shows 0% vs engine 54.94%; Verbruik 17,087 vs engine 26,857 MWh (possibly different definitions — unverified). Diagnose during the marathon.

## In progress

- **Review round 2 (Fable adversarial)** — queued: runs immediately after Auke's checklist answers arrive.
- **Review round 3 (Opus executability)** — queued after round 2: fresh Opus session attacks the plan as its executor; objections fold into the plan and become the session prompts.

## Waiting on Auke

- **[[Auke's review checklist]]** — round 1 of 3: the 10 marathon decisions. **This gates everything.**
- **Sign off on [[Workflow]]** — now including the commit-and-merge mandate added 25 Jul. Read once, say yes or adjust.

## Done

- **Strategy + marathon plan delivered** (25 July) — 13-agent swarm over all 56 lux-refactor docs (coverage-verified) + 14 issues; synthesis in [[Strategy - LUX v2]] and [[Marathon 25-26 July and week plan]]; remake branches verified reachable (3/3). See [[Log]].

- **Build verified end to end** (25 July) — backend 8080 (10.6 s load, 223 GCs, balance 1.5e-11 MWh), frontend 5175 (KPIs match engine log, zero console errors). See [[Log]].
- **Question A processed** (25 July) — vault stays in repo; [[About this vault]], `Personal (Auke)\`, README pointer, commit-and-merge mandate in [[Workflow]]. See [[Log]].
- **Vault set up** (25 July) — `lux-vault\` with the fixed places, the `CLAUDE.md` loading hook, the Obsidian config and the `.gitignore` lines. See [[Log]] and [[Delivered]].
- **[[Repo map]] written** — the code tree measured and described: 243 Java files, 7 API endpoints, 16 Svelte components, and the two loose ends (`:shared` still a template, UI strings still Dutch).
