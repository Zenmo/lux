# Project dossier — the team, and how work reaches them

*Read before opening a pull request, writing an issue comment, or preparing anything a teammate will read. Roles and routes only — this vault is readable by everyone in it. State as of 4 August 2026.*

## Who is who

- **Erik van Velzen** — the other developer on this repository and the author of its first seven commits, from before the vault existed. The git rules of this project are his: nothing lands on `main` by pushing, a pull request is approved and merged by a second person, and the commit template at the top of [[How to Git]] is his text. He also wrote the API design document that [[Evaluation - how much of Erik's API design is built]] scores against the code, and he prefers changes small enough to read — the size question is card **A-49** on [[Auke's board]].
- **Ate** — the modeller who knows the physics of the simulation. He wrote issue #10, the loader split; he reviews rather than commits. He looked at the migration parity and concurred; his deeper review starts from the new code and is its own issue.
- **Naud, Bas and Peter** — the readers of the new screens: the 24 remarks in issue #14 are theirs, sorted by what acting on them costs in [[Feedback on the new interface - sorted into three piles]].

## How work reaches them

**GitHub issues are the team's system of record.** Anything that matters to the team graduates from this vault into an issue or into project output, and the vault note links to it. A note that never graduates is a note only this project reads.

A pull request is the one surface a teammate is asked to read, so it is finished before it is opened: one finished piece of meaning, squashed, titled in Erik's format, and green on the pushed head. The rest of that etiquette is in [[How to Git]].

Everything in this vault is readable by the whole team, `Personal (Auke)\` included. Nothing confidential goes in it — no customer data, no keys, and no judgement about a named colleague. Those belong outside this repo.

## The reason the checks exist

A pull request built for Ate's issue #10 was once opened **red**: four call sites still pointed at methods that had moved, the commit was missing a file the working tree had, and every number in the pull-request body was true of a state that was never pushed. Continuous integration caught it, `main` was never touched, and it was said out loud to him rather than left in a commit log. That is what `tools\gate-commit.sh`, `tools\wait-for-ci.sh` and `.githooks\post-commit` are for, and why "green" always means green on the pushed head. The reasoning is in [[Proposal — gate the commit, not the desk]].

## Where this came from

Distilled on 4 August 2026 from the session memory that used to sit outside this repo in `C:\Users\auke\.claude\projects\C--dev-lux2\memory\` (the files `tell-ate-about-pr39.md`, `no-unattended-pushes.md` and `project-language-english.md`), from [[Start here]] and from [[How to Git]] as it read before that date. The originals are in `C:\quarantaine\claude-reset-2026-08-04\`.
